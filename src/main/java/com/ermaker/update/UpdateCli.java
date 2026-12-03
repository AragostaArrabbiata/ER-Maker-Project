package com.ermaker.update;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Diagnostica da riga di comando, senza aprire la finestra:
 * <pre>  ER-Maker --update-selftest [file-di-uscita]</pre>
 * Scrive versione, sistema, zip che userebbe e l'esito di un controllo vero su GitHub. Serve alla build (GitHub Actions)
 * per verificare che l'app gia' impacchettata riesca a collegarsi in HTTPS (nel runtime ridotto di jlink manca il modulo
 * jdk.crypto.ec se non e' stato aggiunto: senza di lui nessun aggiornamento potrebbe mai funzionare), e a te per capire
 * perche' un computer non si aggiorna.
 */
public final class UpdateCli {
    private UpdateCli() {}

    /** @return true se l'argomento era un comando di diagnostica (gia' eseguito: il chiamante deve solo terminare) */
    public static boolean handle(String[] args) {
        if (args.length == 0 || !"--update-selftest".equals(args[0])) return false;
        StringBuilder out = new StringBuilder();
        int code = 0;
        out.append("version=").append(AppInfo.version()).append('\n');
        out.append("repo=").append(AppInfo.repo()).append('\n');
        out.append("os=").append(System.getProperty("os.name")).append(" / ").append(System.getProperty("os.arch")).append('\n');
        out.append("asset=").append(PlatformInfo.desktopAssetName()).append('\n');
        out.append("jpackage.app-path=").append(System.getProperty("jpackage.app-path")).append('\n');
        DesktopUpdater.Install inst = DesktopUpdater.locate();
        out.append("support=").append(DesktopUpdater.support(inst)).append('\n');
        try {
            Optional<ReleaseInfo> r = new UpdateChecker().latest();
            out.append(r.isPresent() ? "RESULT=OK latest=" + r.get().tag() + " assets=" + r.get().assets().size() : "RESULT=OK latest=none").append('\n');
        } catch (IOException | RuntimeException ex) {
            out.append("RESULT=ERROR ").append(ex).append('\n');
            code = 1;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            out.append("RESULT=ERROR interrotto\n");
            code = 1;
        }
        if (args.length > 1) {
            try {
                Files.writeString(Path.of(args[1]), out.toString(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                System.err.println("Impossibile scrivere " + args[1] + ": " + ex);
                code = 1;
            }
        } else {
            System.out.print(out);
        }
        System.exit(code);
        return true;
    }
}
