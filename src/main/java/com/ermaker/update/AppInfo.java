package com.ermaker.update;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Versione dell'app in esecuzione e repository GitHub da cui arrivano gli aggiornamenti.
 * I valori sono scritti da Gradle in /version.properties a ogni build (la versione e' quella del tag della Release,
 * vedi build.gradle): non va piu' cambiata a mano in nessun file di codice.
 */
public final class AppInfo {
    private AppInfo() {}

    /** Versione usata quando l'app gira senza essere stata costruita da Gradle (IDE, test): non cerca aggiornamenti. */
    public static final String DEV_VERSION = "0.0.0-dev";
    /** Repository predefinito, usato solo se version.properties non lo indica. */
    public static final String DEFAULT_REPO = "AragostaArrabbiata/ER-Maker";

    private static final Properties PROPS = load();

    private static Properties load() {
        Properties p = new Properties();
        try (InputStream in = AppInfo.class.getResourceAsStream("/version.properties")) {
            if (in != null) p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // si usano i valori predefiniti
        }
        return p;
    }

    private static String value(String key) {
        String v = PROPS.getProperty(key);
        // "${...}" = file copiato senza che Gradle abbia sostituito i segnaposto
        return v == null || v.isBlank() || v.contains("${") ? null : v.trim();
    }

    public static String version() {
        String o = System.getProperty("ermaker.version");   // solo per prove manuali
        if (o != null && !o.isBlank()) return o.trim();
        String v = value("version");
        return v != null && Version.tryParse(v) != null ? v : DEV_VERSION;
    }

    public static boolean isDevBuild() { return DEV_VERSION.equals(version()); }

    public static String repo() {
        String o = System.getProperty("ermaker.update.repo");
        if (o != null && !o.isBlank()) return o.trim();
        String v = value("repo");
        return v != null && v.matches("[\\w.-]+/[\\w.-]+") ? v : DEFAULT_REPO;
    }

    public static String releasesPageUrl() { return "https://github.com/" + repo() + "/releases"; }
}
