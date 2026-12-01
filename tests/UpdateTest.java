import com.ermaker.update.*;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Prove del sistema di aggiornamento (senza interfaccia grafica, con un finto server GitHub in locale). */
public class UpdateTest {
    static int fails = 0;
    static void check(boolean ok, String what) { if (!ok) { fails++; System.out.println("FAIL: " + what); } else System.out.println("ok:   " + what); }

    public static void main(String[] a) throws Exception {
        versions();
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = srv.getAddress().getPort();
        String base = "http://127.0.0.1:" + port;
        byte[] payload = new byte[300_000];
        new Random(7).nextBytes(payload);
        String payloadSha = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(payload));
        AtomicInteger apiMode = new AtomicInteger(0);   // 0 = ok, 1 = limite richieste, 2 = nessuna release, 3 = JSON rotto

        srv.createContext("/repos/o/r/releases/latest", ex -> {
            int m = apiMode.get();
            if (m == 1) { ex.sendResponseHeaders(403, -1); ex.close(); return; }
            if (m == 2) { ex.sendResponseHeaders(404, -1); ex.close(); return; }
            String json = m == 3 ? "{not json" : "{\"tag_name\":\"v3.1.0\",\"name\":\"ER-Maker 3.1.0\",\"body\":\"## Novita'\\n- UML\\n- aggiornamenti\",\"html_url\":\"" + base + "/o/r/releases/tag/v3.1.0\","
                    + "\"draft\":false,\"prerelease\":false,\"assets\":[{\"name\":\"ER-Maker-Windows.zip\",\"size\":" + payload.length
                    + ",\"browser_download_url\":\"" + base + "/dl/ER-Maker-Windows.zip\",\"digest\":\"sha256:" + payloadSha + "\"},"
                    + "{\"name\":\"SHA256SUMS.txt\",\"size\":10,\"browser_download_url\":\"" + base + "/dl/SHA256SUMS.txt\"}]}";
            byte[] b = json.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        });
        srv.createContext("/o/r/releases/latest", ex -> {    // strada di riserva: redirect verso il tag
            ex.getResponseHeaders().add("Location", base + "/o/r/releases/tag/v3.1.0");
            ex.sendResponseHeaders(302, -1); ex.close();
        });
        srv.createContext("/dl/ER-Maker-Windows.zip", ex -> {
            ex.sendResponseHeaders(200, payload.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(payload); }
        });
        srv.createContext("/dl/SHA256SUMS.txt", ex -> {
            byte[] b = (payloadSha + "  ER-Maker-Windows.zip\n" + "0".repeat(64) + "  ER-Maker-Linux.zip\n").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        });
        byte[] linuxZip = fakeLinuxZip();
        String linuxSha = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(linuxZip));
        AtomicInteger shaMode = new AtomicInteger(0);      // 0 = impronta giusta, 1 = impronta sbagliata
        srv.createContext("/repos/p/r/releases/latest", ex -> {
            String json = "{\"tag_name\":\"v9.9.9\",\"name\":\"9.9.9\",\"body\":\"\",\"assets\":[{\"name\":\"ER-Maker-Linux.zip\",\"size\":" + linuxZip.length
                    + ",\"browser_download_url\":\"" + base + "/dl/ER-Maker-Linux.zip\",\"digest\":\"sha256:" + (shaMode.get() == 1 ? "0".repeat(64) : linuxSha) + "\"}]}";
            byte[] b = json.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        });
        srv.createContext("/dl/ER-Maker-Linux.zip", ex -> {
            ex.sendResponseHeaders(200, linuxZip.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(linuxZip); }
        });
        srv.start();
        // server "grezzo" che dichiara 1000 byte, ne invia 500 e chiude la connessione (rete caduta a meta' download)
        java.net.ServerSocket raw = new java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"));
        Thread rawT = new Thread(() -> {
            try (java.net.Socket so = raw.accept()) {
                so.getInputStream().read(new byte[2048]);
                OutputStream o = so.getOutputStream();
                o.write("HTTP/1.1 200 OK\r\nContent-Length: 1000\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                o.write(new byte[500]);
                o.flush();
            } catch (IOException ignored) { }
        });
        rawT.setDaemon(true);
        rawT.start();
        try {
            UpdateChecker c = new UpdateChecker("o/r", "3.0.0", base, base);
            ReleaseInfo r = c.latest().orElseThrow();
            check(r.tag().equals("v3.1.0") && r.version().toString().equals("3.1.0"), "API: tag e versione");
            check(r.notes().contains("UML") && r.name().equals("ER-Maker 3.1.0"), "API: note di rilascio e titolo");
            check(r.find("ER-Maker-Windows.zip") != null && r.find("ER-Maker-Windows.zip").sha256().equals(payloadSha), "API: file allegato con SHA-256");
            check(c.newerThan(Version.parse("3.0.0")).isPresent(), "3.1.0 e' piu' nuova di 3.0.0");
            check(c.newerThan(Version.parse("3.1.0")).isEmpty(), "stessa versione: nessun aggiornamento");
            check(c.newerThan(Version.parse("3.2.0")).isEmpty(), "versione installata piu' nuova (build di sviluppo): nessun aggiornamento");

            apiMode.set(1);
            ReleaseInfo r2 = c.latest().orElseThrow();
            check(r2.tag().equals("v3.1.0") && r2.find("ER-Maker-Linux.zip").url().endsWith("/o/r/releases/download/v3.1.0/ER-Maker-Linux.zip"),
                    "limite API (403): si passa al redirect e si ricavano gli indirizzi di download");
            apiMode.set(2);
            check(c.latest().isEmpty(), "nessuna release (404): nessun errore");
            apiMode.set(3);
            boolean threw = false;
            try { c.latest(); } catch (IOException ex) { threw = true; }
            check(threw, "JSON non valido: errore gestito (IOException)");
            apiMode.set(0);

            // indirizzi non fidati
            check(!c.isTrusted(URI.create("http://evil.example/x.zip")), "host sconosciuto rifiutato");
            check(c.isTrusted(URI.create(base + "/dl/x")), "host del server di prova accettato");
            UpdateChecker prod = new UpdateChecker("o/r", "3.0.0", "https://api.github.com", "https://github.com");
            check(prod.isTrusted(URI.create("https://objects.githubusercontent.com/x")) && prod.isTrusted(URI.create("https://github.com/o/r/releases/download/v1/x.zip")), "GitHub e CDN accettati");
            check(!prod.isTrusted(URI.create("http://github.com/x")) && !prod.isTrusted(URI.create("https://github.com.evil.com/x")) && !prod.isTrusted(URI.create("https://evilgithub.com/x")),
                    "http e host simili a GitHub rifiutati");

            // download
            Path tmp = Files.createTempDirectory("erm-upd");
            long[] last = {0};
            String sha = Downloader.download(c, URI.create(base + "/dl/ER-Maker-Windows.zip"), tmp.resolve("a.zip"), payload.length, (d, t) -> last[0] = d, () -> false);
            check(sha.equals(payloadSha) && Files.size(tmp.resolve("a.zip")) == payload.length && last[0] == payload.length, "download: contenuto, SHA-256 e avanzamento");
            check(!Files.exists(tmp.resolve("a.zip.part")), "download: nessun file .part rimasto");
            boolean cancelled = false;
            try { Downloader.download(c, URI.create(base + "/dl/ER-Maker-Windows.zip"), tmp.resolve("b.zip"), -1, null, () -> true); } catch (CancellationException ex) { cancelled = true; }
            check(cancelled && !Files.exists(tmp.resolve("b.zip")) && !Files.exists(tmp.resolve("b.zip.part")), "download annullato: nessun file lasciato");
            boolean bad = false;
            try { Downloader.download(c, URI.create("http://127.0.0.1:" + raw.getLocalPort() + "/dl/short"), tmp.resolve("c.zip"), -1, null, () -> false); } catch (IOException ex) { bad = true; }
            check(bad && !Files.exists(tmp.resolve("c.zip")), "download incompleto rifiutato");
            bad = false;
            try { Downloader.download(c, URI.create(base + "/dl/ER-Maker-Windows.zip"), tmp.resolve("d.zip"), 123, null, () -> false); } catch (IOException ex) { bad = true; }
            check(bad && !Files.exists(tmp.resolve("d.zip")), "dimensione diversa da quella pubblicata rifiutata");
            String sums = Downloader.downloadText(c, URI.create(base + "/dl/SHA256SUMS.txt"));
            check(payloadSha.equals(Downloader.findHash(sums, "ER-Maker-Windows.zip")) && Downloader.findHash(sums, "manca.zip") == null, "SHA256SUMS.txt: lettura dell'impronta");
            check(Downloader.sha256(tmp.resolve("a.zip")).equals(payloadSha), "sha256 di un file su disco");
            zip(tmp);
            apply(tmp);
            prepare(tmp, new UpdateChecker("p/r", "3.0.0", base, base), shaMode);
        } finally {
            srv.stop(0);
            raw.close();
        }
        System.out.println();
        if (fails > 0) { System.out.println(fails + " prove FALLITE"); System.exit(1); }
        System.out.println("Prove aggiornamenti: tutte superate.");
    }

    // ------------------------------------------------------------------ versioni
    static void versions() {
        check(Version.parse("v3.0.1").isNewerThan(Version.parse("3.0.0")), "3.0.1 > 3.0.0 (con e senza 'v')");
        check(Version.parse("3.10.0").isNewerThan(Version.parse("3.9.9")), "3.10.0 > 3.9.9 (confronto numerico, non testuale)");
        check(Version.parse("4.0.0-beta.2").isNewerThan(Version.parse("4.0.0-beta.1")) && Version.parse("4.0.0").isNewerThan(Version.parse("4.0.0-rc.1")),
                "pre-release: beta.2 > beta.1 e stabile > rc");
        check(!Version.parse("3.0.0-beta").isNewerThan(Version.parse("3.0.0")), "3.0.0-beta non e' piu' nuova di 3.0.0");
        check(Version.parse("3.0").compareTo(Version.parse("3.0.0")) == 0, "3.0 == 3.0.0");
        check(Version.tryParse("latest") == null && Version.tryParse("") == null && Version.tryParse(null) == null && Version.tryParse("v1.x") == null, "testi non validi rifiutati");
        check(Version.parse("v4.2.1-beta.3").core().equals("4.2.1"), "core() toglie il suffisso (per jpackage)");
        check(PlatformInfo.desktopAssetName(PlatformInfo.Os.MAC, "aarch64").equals("ER-Maker-macOS-AppleSilicon.zip")
                && PlatformInfo.desktopAssetName(PlatformInfo.Os.MAC, "x86_64").equals("ER-Maker-macOS.zip")
                && PlatformInfo.desktopAssetName(PlatformInfo.Os.WINDOWS, "amd64").equals("ER-Maker-Windows.zip")
                && PlatformInfo.desktopAssetName(PlatformInfo.Os.LINUX, "amd64").equals("ER-Maker-Linux.zip")
                && PlatformInfo.desktopAssetName(PlatformInfo.Os.LINUX, "aarch64") == null, "scelta dello zip per sistema e processore");
    }

    // ------------------------------------------------------------------ estrazione zip
    static void zip(Path tmp) throws Exception {
        boolean posix = FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
        // zip "buono" creato dall'utility zip di sistema (come fa make-zip.sh): permessi + collegamento simbolico
        Path src = tmp.resolve("srcapp");
        Files.createDirectories(src.resolve("ER-Maker/bin"));
        Files.createDirectories(src.resolve("ER-Maker/lib"));
        Files.writeString(src.resolve("ER-Maker/bin/ER-Maker"), "#!/bin/sh\necho hi\n");
        Files.writeString(src.resolve("ER-Maker/lib/dati.txt"), "x");
        if (posix) {
            src.resolve("ER-Maker/bin/ER-Maker").toFile().setExecutable(true);
            Files.createSymbolicLink(src.resolve("ER-Maker/lib/link"), Path.of("dati.txt"));
            Files.setPosixFilePermissions(src.resolve("ER-Maker/lib/dati.txt"), PosixFilePermissionsOf("rw-r--r--"));
            Process p = new ProcessBuilder("zip", "-q", "-r", "-y", tmp.resolve("ok.zip").toString(), "ER-Maker").directory(src.toFile()).inheritIO().start();
            if (p.waitFor() != 0) { System.out.println("(zip di sistema non disponibile: prova saltata)"); return; }
            Path out = tmp.resolve("out");
            ZipExtractor.extract(tmp.resolve("ok.zip"), out);
            check(Files.isExecutable(out.resolve("ER-Maker/bin/ER-Maker")), "zip: il bit di esecuzione e' conservato");
            check(!Files.isExecutable(out.resolve("ER-Maker/lib/dati.txt")), "zip: i file normali non diventano eseguibili");
            check(Files.isSymbolicLink(out.resolve("ER-Maker/lib/link")) && Files.readString(out.resolve("ER-Maker/lib/link")).equals("x"), "zip: il collegamento simbolico e' ricreato");
        }
        // zip-slip: voce con ../
        Path evil = tmp.resolve("evil.zip");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(evil))) {
            z.putNextEntry(new ZipEntry("ER-Maker/ok.txt")); z.write(1); z.closeEntry();
            z.putNextEntry(new ZipEntry("../../fuori.txt")); z.write(2); z.closeEntry();
        }
        boolean blocked = false;
        try { ZipExtractor.extract(evil, tmp.resolve("out2")); } catch (IOException ex) { blocked = true; }
        check(blocked && !Files.exists(tmp.resolve("fuori.txt")), "zip-slip: percorso con ../ rifiutato");
        Path evil2 = tmp.resolve("evil2.zip");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(evil2))) {
            z.putNextEntry(new ZipEntry("/etc/passwd-x")); z.write(2); z.closeEntry();
        }
        blocked = false;
        try { ZipExtractor.extract(evil2, tmp.resolve("out3")); } catch (IOException ex) { blocked = true; }
        check(blocked, "zip: percorso assoluto rifiutato");
        // zip creato da Java (nessun permesso Unix): si estrae lo stesso
        Path plain = tmp.resolve("plain.zip");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(plain))) {
            z.putNextEntry(new ZipEntry("ER-Maker/app/ER-Maker.cfg")); z.write("cfg".getBytes()); z.closeEntry();
        }
        ZipExtractor.extract(plain, tmp.resolve("out4"));
        check(Files.readString(tmp.resolve("out4/ER-Maker/app/ER-Maker.cfg")).equals("cfg"), "zip senza permessi Unix (creato su Windows): estratto");
    }

    /** Zip come quello di ER-Maker-Linux.zip: una cartella ER-Maker con bin/, lib/app e lib/runtime. */
    static byte[] fakeLinuxZip() throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bo)) {
            for (String d : new String[]{"ER-Maker/", "ER-Maker/bin/", "ER-Maker/lib/", "ER-Maker/lib/app/", "ER-Maker/lib/runtime/"}) { z.putNextEntry(new ZipEntry(d)); z.closeEntry(); }
            for (String f : new String[]{"ER-Maker/bin/ER-Maker", "ER-Maker/lib/app/ER-Maker.cfg", "ER-Maker/lib/runtime/release"}) {
                z.putNextEntry(new ZipEntry(f)); z.write("NUOVA".getBytes()); z.closeEntry();
            }
        }
        return bo.toByteArray();
    }

    // ------------------------------------------------------------------ DesktopUpdater: riconoscimento dell'installazione e preparazione
    static void prepare(Path tmp, UpdateChecker c, AtomicInteger shaMode) throws Exception {
        String os = System.getProperty("os.name").toLowerCase();
        if (!os.contains("linux") || PlatformInfo.desktopAssetName() == null) { System.out.println("(prova di DesktopUpdater saltata: serve Linux x64)"); return; }
        System.setProperty("ermaker.data", tmp.resolve("data").toString());
        Path parent = tmp.resolve("Applicazioni utente");
        Path app = parent.resolve("ER-Maker");
        Files.createDirectories(app.resolve("bin")); Files.createDirectories(app.resolve("lib/app")); Files.createDirectories(app.resolve("lib/runtime"));
        Files.writeString(app.resolve("bin/ER-Maker"), "VECCHIA");
        Files.writeString(app.resolve("lib/app/ER-Maker.cfg"), "x");
        Files.writeString(app.resolve("lib/runtime/release"), "x");
        System.clearProperty("jpackage.app-path");
        check(DesktopUpdater.locate() == null && DesktopUpdater.support(null) == DesktopUpdater.Support.DEV_RUN, "avvio da IDE/Gradle (senza jpackage): nessun auto-aggiornamento");
        System.setProperty("jpackage.app-path", app.resolve("bin/ER-Maker").toString());
        DesktopUpdater.Install inst = DesktopUpdater.locate();
        check(inst != null && inst.appRoot().equals(app.toRealPath()) && inst.os() == PlatformInfo.Os.LINUX, "installazione riconosciuta dal percorso del programma");
        check(DesktopUpdater.support(inst) == DesktopUpdater.Support.OK, "cartella scrivibile: auto-aggiornamento possibile");

        ReleaseInfo rel = c.latest().orElseThrow();
        DesktopUpdater.Prepared p = DesktopUpdater.prepare(c, rel, inst, null, () -> false);
        check(p.newApp().equals(inst.stageDir().resolve("ER-Maker")) && Files.readString(p.newApp().resolve("bin/ER-Maker")).equals("NUOVA"), "prepare: nuova versione scaricata, verificata ed estratta accanto all'app");
        check(Files.readString(app.resolve("bin/ER-Maker")).equals("VECCHIA"), "prepare: la versione in uso non e' stata toccata");
        check(!Files.exists(DesktopUpdater.updatesDir().resolve("ER-Maker-Linux.zip")), "prepare: zip scaricato cancellato dopo l'estrazione");
        DesktopUpdater.cleanupLeftovers(inst);
        check(!Files.exists(inst.stageDir()), "cleanupLeftovers: cartella di appoggio rimossa");

        // una cartella dell'utente con lo stesso nome della cartella di appoggio non va mai toccata
        Files.createDirectories(inst.stageDir());
        Files.writeString(inst.stageDir().resolve("mio.txt"), "importante");
        boolean refused = false;
        try { DesktopUpdater.prepare(c, rel, inst, null, () -> false); } catch (IOException ex) { refused = true; }
        DesktopUpdater.cleanupLeftovers(inst);
        check(refused && Files.exists(inst.stageDir().resolve("mio.txt")), "una cartella dell'utente chiamata ER-Maker.update non viene cancellata");
        Files.delete(inst.stageDir().resolve("mio.txt")); Files.delete(inst.stageDir());

        // impronta SHA-256 sbagliata: rifiuto, nulla lasciato in giro
        shaMode.set(1);
        ReleaseInfo bad = c.latest().orElseThrow();
        boolean rejected = false;
        try { DesktopUpdater.prepare(c, bad, inst, null, () -> false); } catch (IOException ex) { rejected = ex.getMessage().contains("SHA-256"); }
        check(rejected && !Files.exists(inst.stageDir()) && !Files.exists(DesktopUpdater.updatesDir().resolve("ER-Maker-Linux.zip")), "SHA-256 diversa: aggiornamento rifiutato e file eliminati");
        shaMode.set(0);
        System.clearProperty("jpackage.app-path");
    }

    static Set<PosixFilePermission> PosixFilePermissionsOf(String s) { return java.nio.file.attribute.PosixFilePermissions.fromString(s); }

    // ------------------------------------------------------------------ script di sostituzione (Linux/macOS)
    static void apply(Path tmp) throws Exception {
        if (System.getProperty("os.name").toLowerCase().contains("win")) { System.out.println("(prova dello script Unix saltata su Windows)"); return; }
        Method m = new Method();
        String script = m.unixScript();
        check(script.startsWith("#!/bin/sh") && !script.contains("\r") && script.chars().allMatch(ch -> ch < 128), "script Unix: shebang, fine riga LF e solo ASCII");
        String win = m.windowsScript();
        check(win.contains("\r\n") && win.chars().allMatch(ch -> ch < 128) && !win.contains("\n(") , "script Windows: CRLF e solo caratteri ASCII");
        check(win.contains("if defined ERM_OPEN goto openfile"), "script Windows: nessun blocco tra parentesi con percorsi");

        // cartella con spazio e accento nel nome: l'aggiornamento non deve dipendere dai caratteri del percorso
        Path parent = tmp.resolve("Programmi utente \u00e8");
        Path app = parent.resolve("ER-Maker");
        Files.createDirectories(app.resolve("bin"));
        Files.writeString(app.resolve("bin/ER-Maker"), "VECCHIA");
        Path stage = parent.resolve("ER-Maker.update");
        Path newApp = stage.resolve("ER-Maker");
        Files.createDirectories(newApp.resolve("bin"));
        Path marker = tmp.resolve("riavviato.txt");
        Files.writeString(newApp.resolve("bin/ER-Maker"), "#!/bin/sh\necho \"avviato con: $1\" > \"" + marker + "\"\n");
        newApp.resolve("bin/ER-Maker").toFile().setExecutable(true);

        Path sh = tmp.resolve("apply.sh");
        Files.writeString(sh, script);
        Process dead = new ProcessBuilder("true").start(); dead.waitFor();     // un PID gia' terminato
        Map<String, String> env = new HashMap<>();
        env.put("ERM_PID", Long.toString(dead.pid()));
        env.put("ERM_OS", "linux");
        env.put("ERM_APP", app.toString());
        env.put("ERM_NEW", newApp.toString());
        env.put("ERM_OLD", parent.resolve("ER-Maker.old").toString());
        env.put("ERM_STAGE", stage.toString());
        env.put("ERM_LAUNCH", app.resolve("bin/ER-Maker").toString());
        env.put("ERM_OPEN", tmp.resolve("Mio progetto.erm").toString());
        ProcessBuilder pb = new ProcessBuilder("/bin/sh", sh.toString()).redirectErrorStream(true);
        pb.environment().putAll(env);
        Process run = pb.start();
        String out = new String(run.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        check(run.waitFor() == 0, "script: terminato senza errori" + (out.contains("annullato") ? " -> " + out : ""));
        check(Files.readString(app.resolve("bin/ER-Maker")).contains("avviato con"), "script: la nuova versione e' al posto della vecchia");
        check(!Files.exists(parent.resolve("ER-Maker.old")) && !Files.exists(stage), "script: cartelle di appoggio cancellate");
        for (int i = 0; i < 50 && !Files.exists(marker); i++) Thread.sleep(100);
        check(Files.exists(marker) && Files.readString(marker).contains("Mio progetto.erm"), "script: l'app e' riaperta con il progetto (percorso con spazi)");

        // errore: la cartella nuova non c'e' -> rollback, la vecchia resta
        Path app2 = parent.resolve("Altra");
        Files.createDirectories(app2.resolve("bin"));
        Files.writeString(app2.resolve("bin/ER-Maker"), "INTATTA");
        ProcessBuilder pb2 = new ProcessBuilder("/bin/sh", sh.toString()).redirectErrorStream(true);
        pb2.environment().putAll(env);
        pb2.environment().put("ERM_APP", app2.toString());
        pb2.environment().put("ERM_OLD", parent.resolve("Altra.old").toString());
        pb2.environment().put("ERM_NEW", parent.resolve("non-esiste").toString());
        pb2.environment().put("ERM_STAGE", parent.resolve("Altra.update").toString());
        pb2.environment().put("ERM_LAUNCH", app2.resolve("bin/ER-Maker").toString());
        Process run2 = pb2.start();
        run2.getInputStream().readAllBytes();
        check(run2.waitFor() != 0 && Files.readString(app2.resolve("bin/ER-Maker")).equals("INTATTA") && !Files.exists(parent.resolve("Altra.old")),
                "script: se la nuova cartella manca, la versione precedente viene rimessa a posto");

        // app ancora in esecuzione: l'aggiornamento non deve toccare nulla (provato con un breve limite simulato dal PID del test stesso)
        // (il limite e' 90 s: qui si verifica solo che il PID vivo venga riconosciuto, terminando il processo di prova subito)
        Process sleeper = new ProcessBuilder("sleep", "30").start();
        ProcessBuilder pb3 = new ProcessBuilder("/bin/sh", sh.toString()).redirectErrorStream(true);
        pb3.environment().putAll(env);
        pb3.environment().put("ERM_PID", Long.toString(sleeper.pid()));
        Process run3 = pb3.start();
        Thread.sleep(2500);
        check(run3.isAlive(), "script: aspetta finche' l'app e' ancora aperta");
        run3.destroy(); sleeper.destroy();
    }

    /** Accesso ai metodi non pubblici degli script tramite reflection (restano privati nel codice dell'app). */
    static final class Method {
        String unixScript() throws Exception { return call("unixScript"); }
        String windowsScript() throws Exception { return call("windowsScript"); }
        private String call(String n) throws Exception {
            java.lang.reflect.Method mm = DesktopUpdater.class.getDeclaredMethod(n);
            mm.setAccessible(true);
            return (String) mm.invoke(null);
        }
    }
}
