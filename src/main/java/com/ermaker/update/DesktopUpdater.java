package com.ermaker.update;

import com.ermaker.service.AppLog;
import com.ermaker.service.AppPaths;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/**
 * Aggiornamento automatico dell'app desktop (zip portabile creato da jpackage).
 *
 * <pre>
 *  1. prepare()         scarica lo zip della Release, ne controlla l'impronta SHA-256 e lo estrae in una cartella
 *                       "ER-Maker.update" accanto a quella dell'app (stesso disco: la sostituzione e' un semplice rename)
 *  2. applyAndRestart() avvia uno script di appoggio indipendente dall'app; poi l'app si chiude.
 *                       Lo script aspetta che l'app sia terminata (su Windows i file in uso non si possono spostare),
 *                       sposta la cartella vecchia in "ER-Maker.old", mette al suo posto la nuova, cancella la vecchia
 *                       e riapre ER-Maker. Se qualcosa non va rimette a posto la versione precedente.
 * </pre>
 * I dati dell'utente (impostazioni, salvataggi automatici, progetti) stanno fuori dalla cartella dell'app, quindi
 * l'aggiornamento non li tocca.
 */
public final class DesktopUpdater {
    private DesktopUpdater() {}

    public enum Support {
        /** L'app si puo' aggiornare da sola. */
        OK,
        /** Avviata da IDE / Gradle (non e' un'app jpackage): niente aggiornamento automatico. */
        DEV_RUN,
        /** Nessuno zip per questo sistema/processore. */
        UNSUPPORTED_PLATFORM,
        /** La cartella dell'app non e' scrivibile (es. Programmi, /opt, disco in sola lettura). */
        NOT_WRITABLE,
        /** macOS ha avviato l'app da una copia temporanea di sola lettura (App Translocation): va prima spostata. */
        TRANSLOCATED
    }

    /** Dove e' installata l'app: cartella (Windows, Linux) oppure pacchetto ER-Maker.app (macOS). */
    public record Install(PlatformInfo.Os os, Path appRoot, Path launcher) {
        public Path parent() { return appRoot.getParent(); }
        /** Cartella dove si estrae l'aggiornamento (accanto all'app, stesso disco). */
        public Path stageDir() { return parent().resolve(appRoot.getFileName() + ".update"); }
        /** Dove finisce la versione precedente prima di essere cancellata. */
        public Path oldDir() { return parent().resolve(appRoot.getFileName() + ".old"); }
        /** Percorso del programma partendo dalla cartella dell'app (uguale prima e dopo l'aggiornamento). */
        public Path launcherRelative() { return appRoot.relativize(launcher); }
    }

    /** Aggiornamento scaricato ed estratto, pronto da applicare. */
    public record Prepared(Install install, ReleaseInfo release, Path newApp) {}

    public static Path updatesDir() { return AppPaths.dataDir().resolve("updates"); }

    // ================================================================ dove siamo installati
    /** @return l'installazione in uso, oppure null se l'app non gira da un'immagine jpackage */
    public static Install locate() {
        PlatformInfo.Os os = PlatformInfo.os();
        String prop = System.getProperty("jpackage.app-path");   // impostata dal programma di avvio creato da jpackage
        if (prop == null || prop.isBlank()) return null;
        try {
            Path launcher = realPath(Path.of(prop));
            Path root;
            switch (os) {
                case WINDOWS: root = launcher.getParent(); break;                                   // ER-Maker\ER-Maker.exe
                case LINUX:   root = launcher.getParent() == null ? null : launcher.getParent().getParent(); break;   // ER-Maker/bin/ER-Maker
                case MAC:     root = up(launcher, 3); break;                                        // ER-Maker.app/Contents/MacOS/ER-Maker
                default:      return null;
            }
            if (root == null || root.getParent() == null || !looksLikeApp(os, root)) return null;
            return new Install(os, root, launcher);
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    private static Path realPath(Path p) throws IOException {
        try {
            return p.toRealPath();
        } catch (IOException ex) {
            return p.toAbsolutePath().normalize();
        }
    }

    private static Path up(Path p, int n) {
        Path r = p;
        for (int i = 0; i < n && r != null; i++) r = r.getParent();
        return r;
    }

    /** Controlla che la cartella sia davvero un'app ER-Maker (si usa per l'app installata e per quella scaricata). */
    static boolean looksLikeApp(PlatformInfo.Os os, Path root) {
        switch (os) {
            case WINDOWS:
                return Files.isRegularFile(root.resolve("ER-Maker.exe")) && Files.isRegularFile(root.resolve("app").resolve("ER-Maker.cfg"))
                        && Files.isRegularFile(root.resolve("runtime").resolve("release"));
            case LINUX:
                return Files.isRegularFile(root.resolve("bin").resolve("ER-Maker")) && Files.isDirectory(root.resolve("lib").resolve("app"))
                        && Files.isDirectory(root.resolve("lib").resolve("runtime"));
            case MAC:
                return root.getFileName() != null && root.getFileName().toString().endsWith(".app")
                        && Files.isRegularFile(root.resolve("Contents").resolve("MacOS").resolve("ER-Maker"))
                        && Files.isRegularFile(root.resolve("Contents").resolve("Info.plist"));
            default:
                return false;
        }
    }

    public static Support support(Install inst) {
        if (inst == null) return Support.DEV_RUN;
        if (PlatformInfo.desktopAssetName() == null) return Support.UNSUPPORTED_PLATFORM;
        if (inst.os() == PlatformInfo.Os.MAC && inst.appRoot().toString().contains("/AppTranslocation/")) return Support.TRANSLOCATED;
        // per sostituire la cartella basta poter scrivere in quella che la contiene (rename); l'app stessa si controlla senza creare file
        if (!canWrite(inst.parent()) || !Files.isWritable(inst.appRoot())) return Support.NOT_WRITABLE;
        return Support.OK;
    }

    private static boolean canWrite(Path dir) {
        try {
            Path t = Files.createTempFile(dir, ".erm-write-test", ".tmp");
            Files.deleteIfExists(t);
            return true;
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    // ================================================================ 1) scarica e prepara
    public static Prepared prepare(UpdateChecker checker, ReleaseInfo rel, Install inst, Downloader.Progress progress,
                                   BooleanSupplier cancelled) throws IOException, InterruptedException {
        String assetName = PlatformInfo.desktopAssetName();
        ReleaseInfo.Asset asset = rel.find(assetName);
        if (asset == null) throw new IOException("La release " + rel.tag() + " non contiene " + assetName);

        // impronta attesa: dall'API di GitHub oppure dal file SHA256SUMS.txt della release
        String expected = asset.sha256();
        if (expected == null) {
            ReleaseInfo.Asset sums = rel.find(PlatformInfo.ASSET_CHECKSUMS);
            if (sums != null) {
                try {
                    expected = Downloader.findHash(Downloader.downloadText(checker, URI.create(sums.url())), assetName);
                } catch (IOException ex) {
                    AppLog.error("SHA256SUMS.txt non scaricabile: l'aggiornamento prosegue senza questo controllo", ex);
                }
            }
        }

        Path dir = updatesDir();
        Files.createDirectories(dir);
        long need = asset.size() > 0 ? asset.size() * 3 : 300L * 1024 * 1024;     // zip + cartella estratta + margine
        try {
            if (Files.getFileStore(inst.parent()).getUsableSpace() < need || Files.getFileStore(dir).getUsableSpace() < need / 3)
                throw new IOException("Spazio su disco insufficiente per l'aggiornamento");
        } catch (UnsupportedOperationException ignored) {
            // controllo non disponibile su questo file system
        }

        Path zip = dir.resolve(assetName);
        String actual = Downloader.download(checker, URI.create(asset.url()), zip, asset.size(), progress, cancelled);
        if (expected != null && !expected.equalsIgnoreCase(actual)) {
            Files.deleteIfExists(zip);
            throw new IOException("Impronta SHA-256 diversa da quella pubblicata: file danneggiato o alterato");
        }
        if (expected == null) AppLog.error("Aggiornamento " + rel.tag() + ": impronta SHA-256 non disponibile, file non verificato", null);

        Path stage = inst.stageDir();
        if (Files.exists(stage) && !isOurStage(stage))
            throw new IOException("La cartella " + stage + " esiste gia' e non e' un aggiornamento di ER-Maker: spostala o rinominala");
        deleteTree(stage);
        try {
            Files.createDirectories(stage);
            Files.writeString(stage.resolve(STAGE_MARKER), "ER-Maker update " + rel.tag() + "\n", StandardCharsets.UTF_8);
            ZipExtractor.extract(zip, stage);
        } catch (IOException ex) {
            deleteTree(stage);
            throw ex;
        } finally {
            Files.deleteIfExists(zip);
        }
        Path newApp = findNewApp(inst.os(), stage);
        if (newApp == null) {
            deleteTree(stage);
            throw new IOException("Lo zip scaricato non contiene un'app ER-Maker valida");
        }
        return new Prepared(inst, rel, newApp);
    }

    /** Lo zip contiene una cartella ER-Maker (con dentro l'app): la si cerca per il contenuto, non per il nome. */
    private static Path findNewApp(PlatformInfo.Os os, Path stage) throws IOException {
        try (Stream<Path> top = Files.list(stage)) {
            for (Path c : (Iterable<Path>) top::iterator) {
                if (!Files.isDirectory(c)) continue;
                if (os == PlatformInfo.Os.MAC) {
                    try (Stream<Path> inner = Files.list(c)) {
                        for (Path a : (Iterable<Path>) inner::iterator) if (looksLikeApp(os, a)) return a;
                    }
                    if (looksLikeApp(os, c)) return c;
                } else if (looksLikeApp(os, c)) {
                    return c;
                }
            }
        }
        return null;
    }

    // ================================================================ 2) sostituisce e riavvia
    /**
     * Avvia lo script che sostituisce l'app. Dopo questa chiamata l'app DEVE chiudersi subito (Platform.exit()).
     *
     * @param reopen progetto da riaprire dopo il riavvio (null = nessuno)
     */
    public static void applyAndRestart(Prepared prep, Path reopen) throws IOException {
        Install in = prep.install();
        Path dir = updatesDir();
        Files.createDirectories(dir);
        boolean win = in.os() == PlatformInfo.Os.WINDOWS;
        Path script = dir.resolve(win ? "apply-update.bat" : "apply-update.sh");
        Files.writeString(script, win ? windowsScript() : unixScript(), StandardCharsets.US_ASCII);
        if (!win) script.toFile().setExecutable(true);
        Path log = dir.resolve("update.log");

        Map<String, String> env = environment(prep, reopen, log, script);
        ProcessBuilder pb;
        if (win) {
            // "start" apre una finestra a parte (ridotta a icona) che sopravvive alla chiusura dell'app.
            // Il nome del file e' relativo alla cartella di lavoro: cosi' non servono virgolette (percorsi con spazi/accenti).
            pb = new ProcessBuilder("cmd.exe", "/c", "start", "ER-Maker aggiornamento", "/min", script.getFileName().toString());
            pb.directory(dir.toFile());
        } else {
            pb = new ProcessBuilder("/bin/sh", "-c", "nohup /bin/sh \"$ERM_SCRIPT\" > \"$ERM_LOG\" 2>&1 &");
            pb.directory(dir.toFile());
        }
        pb.environment().putAll(env);
        pb.start();
    }

    /** Parametri dello script: passano come variabili d'ambiente (nessun problema di virgolette o caratteri speciali). */
    static Map<String, String> environment(Prepared prep, Path reopen, Path log, Path script) {
        Install in = prep.install();
        Map<String, String> env = new HashMap<>();
        env.put("ERM_PID", Long.toString(ProcessHandle.current().pid()));
        env.put("ERM_OS", in.os().name().toLowerCase(Locale.ROOT));
        env.put("ERM_APP", in.appRoot().toString());
        env.put("ERM_NEW", prep.newApp().toString());
        env.put("ERM_OLD", in.oldDir().toString());
        env.put("ERM_STAGE", in.stageDir().toString());
        env.put("ERM_LAUNCH", in.appRoot().resolve(in.launcherRelative()).toString());
        env.put("ERM_LOG", log.toString());
        env.put("ERM_SCRIPT", script.toString());
        // una variabile vuota su Windows e' come non definita: si imposta solo se c'e' un progetto da riaprire
        if (reopen != null) env.put("ERM_OPEN", reopen.toAbsolutePath().toString());
        return env;
    }

    /** File che identifica la cartella di appoggio come creata da ER-Maker (per non cancellare mai cartelle dell'utente). */
    private static final String STAGE_MARKER = ".er-maker-update";

    private static boolean isOurStage(Path dir) {
        try (Stream<Path> l = Files.list(dir)) {
            return Files.isRegularFile(dir.resolve(STAGE_MARKER)) || l.findAny().isEmpty();
        } catch (IOException ex) {
            return false;
        }
    }

    /** Toglie le cartelle lasciate da un aggiornamento precedente (da chiamare in background all'avvio). */
    public static void cleanupLeftovers(Install inst) {
        if (inst == null) return;
        if (Files.isDirectory(inst.oldDir()) && looksLikeApp(inst.os(), inst.oldDir())) deleteTree(inst.oldDir());
        if (Files.isDirectory(inst.stageDir()) && isOurStage(inst.stageDir())) deleteTree(inst.stageDir());
        String asset = PlatformInfo.desktopAssetName();
        if (asset == null) return;
        try {
            Files.deleteIfExists(updatesDir().resolve(asset));
            Files.deleteIfExists(updatesDir().resolve(asset + ".part"));
        } catch (IOException ignored) {
            // niente da pulire
        }
    }

    static void deleteTree(Path p) {
        if (p == null || !Files.exists(p, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return;
        try (Stream<Path> w = Files.walk(p)) {
            w.sorted(Comparator.reverseOrder()).forEach(x -> {
                try {
                    Files.deleteIfExists(x);
                } catch (IOException ignored) {
                    // file in uso: si riprova al prossimo avvio
                }
            });
        } catch (IOException | RuntimeException ignored) {
            // cartella sparita nel frattempo
        }
    }

    // ================================================================ script (solo caratteri ASCII)
    /**
     * Sostituzione su Windows. Le variabili con i percorsi arrivano dall'ambiente (possono avere spazi e accenti).
     * Niente blocchi tra parentesi: un percorso come "C:\Program Files (x86)" li romperebbe.
     */
    static String windowsScript() {
        String s = String.join("\n",
                "@echo off",
                "setlocal EnableExtensions",
                "title ER-Maker - aggiornamento",
                "echo [%date% %time%] inizio >> \"%ERM_LOG%\"",
                "echo.",
                "echo   ER-Maker: installo l'aggiornamento. Attendi qualche secondo,",
                "echo   il programma si riapre da solo.",
                "echo.",
                "",
                "rem 1) aspetta che ER-Maker si chiuda (massimo 90 secondi)",
                "set /a N=0",
                ":wait",
                "tasklist /FI \"PID eq %ERM_PID%\" /NH 2>nul | find \" %ERM_PID% \" >nul",
                "if errorlevel 1 goto closed",
                "set /a N+=1",
                "if %N% GEQ 90 goto notclosed",
                "ping -n 2 127.0.0.1 >nul",
                "goto wait",
                "",
                ":closed",
                "ping -n 3 127.0.0.1 >nul",
                "if exist \"%ERM_OLD%\" rmdir /s /q \"%ERM_OLD%\" >nul 2>nul",
                "",
                "rem 2) mette da parte la versione vecchia (alcuni tentativi: l'antivirus puo' tenerla occupata)",
                "set /a N=0",
                ":mv1",
                "move \"%ERM_APP%\" \"%ERM_OLD%\" >nul 2>nul",
                "if not exist \"%ERM_APP%\" goto mv2",
                "set /a N+=1",
                "if %N% GEQ 20 goto failed",
                "ping -n 3 127.0.0.1 >nul",
                "goto mv1",
                "",
                "rem 3) mette al suo posto la nuova",
                ":mv2",
                "move \"%ERM_NEW%\" \"%ERM_APP%\" >nul 2>nul",
                "if exist \"%ERM_LAUNCH%\" goto done",
                "echo [%time%] ERRORE: la nuova versione non e' andata a posto, rimetto la precedente >> \"%ERM_LOG%\"",
                "move \"%ERM_OLD%\" \"%ERM_APP%\" >nul 2>nul",
                "goto failed",
                "",
                ":done",
                "echo [%time%] aggiornamento installato >> \"%ERM_LOG%\"",
                "rmdir /s /q \"%ERM_OLD%\" >nul 2>nul",
                "rmdir /s /q \"%ERM_STAGE%\" >nul 2>nul",
                "if defined ERM_OPEN goto openfile",
                "start \"\" \"%ERM_LAUNCH%\"",
                "exit /b 0",
                ":openfile",
                "start \"\" \"%ERM_LAUNCH%\" \"%ERM_OPEN%\"",
                "exit /b 0",
                "",
                ":notclosed",
                "echo [%time%] ER-Maker non si e' chiuso: aggiornamento annullato >> \"%ERM_LOG%\"",
                "echo.",
                "echo   ER-Maker e' ancora aperto: aggiornamento annullato. Chiudilo e riprova.",
                "echo.",
                "pause",
                "exit /b 1",
                "",
                ":failed",
                "echo [%time%] aggiornamento non riuscito >> \"%ERM_LOG%\"",
                "echo.",
                "echo   Aggiornamento non riuscito: la versione precedente e' stata lasciata com'era.",
                "echo   Scarica la nuova versione dalla pagina Releases di GitHub e sostituisci la cartella a mano.",
                "echo.",
                "if exist \"%ERM_LAUNCH%\" start \"\" \"%ERM_LAUNCH%\"",
                "pause",
                "exit /b 1",
                "");
        return s.replace("\n", "\r\n");
    }

    /** Sostituzione su Linux e macOS. */
    static String unixScript() {
        return String.join("\n",
                "#!/bin/sh",
                "# ER-Maker - applica l'aggiornamento (creato dall'app, non modificare)",
                "log() { echo \"[$(date '+%H:%M:%S')] $*\"; }",
                "log \"inizio\"",
                "for v in ERM_PID ERM_APP ERM_NEW ERM_OLD ERM_STAGE ERM_LAUNCH; do",
                "    eval \"val=\\$$v\"",
                "    if [ -z \"$val\" ]; then log \"variabile $v mancante: annullo\"; exit 1; fi",
                "done",
                "",
                "# 1) aspetta che ER-Maker si chiuda (massimo 90 secondi)",
                "i=0",
                "while kill -0 \"$ERM_PID\" 2>/dev/null; do",
                "    i=$((i + 1))",
                "    if [ \"$i\" -ge 90 ]; then log \"ER-Maker non si e' chiuso: aggiornamento annullato\"; exit 1; fi",
                "    sleep 1",
                "done",
                "sleep 1",
                "rm -rf \"$ERM_OLD\"",
                "",
                "# 2) mette da parte la versione vecchia e mette al suo posto la nuova",
                "if ! mv \"$ERM_APP\" \"$ERM_OLD\"; then",
                "    log \"impossibile spostare la versione attuale: aggiornamento annullato\"",
                "    exit 1",
                "fi",
                "if ! mv \"$ERM_NEW\" \"$ERM_APP\"; then",
                "    log \"ERRORE: rimetto la versione precedente\"",
                "    mv \"$ERM_OLD\" \"$ERM_APP\"",
                "    exit 1",
                "fi",
                "",
                "# macOS: la cartella dello zip contiene anche il file di disinstallazione e il LEGGIMI: si aggiornano se ci sono",
                "if [ \"$ERM_OS\" = \"mac\" ]; then",
                "    PARENT=$(dirname \"$ERM_APP\")",
                "    for f in \"Disinstalla ER-Maker.command\" \"LEGGIMI.txt\"; do",
                "        if [ -f \"$PARENT/$f\" ] && [ -f \"$ERM_STAGE/ER-Maker/$f\" ]; then cp -f \"$ERM_STAGE/ER-Maker/$f\" \"$PARENT/$f\"; fi",
                "    done",
                "fi",
                "",
                "rm -rf \"$ERM_OLD\" \"$ERM_STAGE\"",
                "log \"aggiornamento installato\"",
                "",
                "# 3) riapre ER-Maker (con il progetto che era aperto, se c'era)",
                "if [ \"$ERM_OS\" = \"mac\" ]; then",
                "    if [ -n \"$ERM_OPEN\" ]; then open \"$ERM_APP\" --args \"$ERM_OPEN\"; else open \"$ERM_APP\"; fi",
                "else",
                "    if [ -n \"$ERM_OPEN\" ]; then nohup \"$ERM_LAUNCH\" \"$ERM_OPEN\" >/dev/null 2>&1 & else nohup \"$ERM_LAUNCH\" >/dev/null 2>&1 & fi",
                "fi",
                "exit 0",
                "");
    }
}
