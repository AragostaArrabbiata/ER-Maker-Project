package com.ermaker.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Cartelle usate dall'applicazione.
 * <pre>
 *  Dati app   %APPDATA%\ER-Maker\            impostazioni, ripristino, log (si rimuove con la disinstallazione opzionale)
 *  Progetti   Documenti\ER-Maker\Progetti    salvataggi dell'utente (non vengono mai cancellati dal disinstallatore)
 *  Export     Documenti\ER-Maker\Esportazioni
 * </pre>
 */
public final class AppPaths {
    private AppPaths() {}

    public static final String APP_FOLDER = "ER-Maker";
    public static final String PROJECT_EXT = "erm";

    /** Cartella dei dati applicativi (sovrascrivibile con -Dermaker.data=... per i test). */
    public static Path dataDir() {
        String override = System.getProperty("ermaker.data");
        if (override != null && !override.isBlank()) return Paths.get(override);
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", ".");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            Path base = appData != null && !appData.isBlank() ? Paths.get(appData) : Paths.get(home, "AppData", "Roaming");
            return base.resolve(APP_FOLDER);
        }
        if (os.contains("mac")) return Paths.get(home, "Library", "Application Support", APP_FOLDER);
        String xdg = System.getenv("XDG_CONFIG_HOME");
        Path base = xdg != null && !xdg.isBlank() ? Paths.get(xdg) : Paths.get(home, ".config");
        return base.resolve("er-maker");
    }

    public static Path settingsFile() { return dataDir().resolve("settings.properties"); }
    public static Path autosaveDir() { return dataDir().resolve("autosave"); }
    public static Path recoveryFile() { return autosaveDir().resolve("recovery." + PROJECT_EXT); }
    public static Path logsDir() { return dataDir().resolve("logs"); }
    public static Path logFile() { return logsDir().resolve("error.log"); }

    public static Path documentsRoot() {
        String override = System.getProperty("ermaker.documents");
        if (override != null && !override.isBlank()) return Paths.get(override).resolve(APP_FOLDER);
        return Paths.get(System.getProperty("user.home", "."), "Documents", APP_FOLDER);
    }

    public static Path projectsDir() { return documentsRoot().resolve("Progetti"); }
    public static Path exportsDir() { return documentsRoot().resolve("Esportazioni"); }

    /** Crea tutte le cartelle necessarie (errori ignorati: l'app funziona comunque). */
    public static void ensureAll() {
        for (Path p : new Path[]{dataDir(), autosaveDir(), logsDir(), projectsDir(), exportsDir()}) {
            try {
                Files.createDirectories(p);
            } catch (IOException ignored) {
                // cartella non creabile (permessi): le operazioni successive mostreranno l'errore
            }
        }
    }
}
