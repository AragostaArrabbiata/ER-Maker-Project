package com.ermaker.service;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Localizzazione con cambio lingua in tempo reale: la UI usa {@link #bind(String)} e
 * i testi si aggiornano da soli quando cambia la lingua (nessun riavvio).
 */
public final class I18n {
    private I18n() {}

    public static final String[] LANGUAGES = {"it", "en"};

    private static final ObjectProperty<Locale> LOCALE = new SimpleObjectProperty<>(Locale.ITALIAN);
    private static final Map<String, Properties> CACHE = new ConcurrentHashMap<>();

    public static ObjectProperty<Locale> localeProperty() { return LOCALE; }

    public static String language() { return LOCALE.get().getLanguage(); }

    public static void setLanguage(String code) {
        LOCALE.set("en".equals(code) ? Locale.ENGLISH : Locale.ITALIAN);
    }

    private static Properties bundle(String lang) {
        return CACHE.computeIfAbsent(lang, l -> {
            Properties p = new Properties();
            String path = "/i18n/messages_" + l + ".properties";
            try (InputStream in = I18n.class.getResourceAsStream(path)) {
                if (in != null) p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException ex) {
                AppLog.error("Impossibile leggere " + path, ex);
            }
            return p;
        });
    }

    public static String get(String key) {
        String v = bundle(language()).getProperty(key);
        if (v == null) v = bundle("it").getProperty(key);
        return v != null ? v : "!" + key + "!";
    }

    public static String format(String key, Object... args) {
        try {
            return new MessageFormat(get(key), LOCALE.get()).format(args);
        } catch (IllegalArgumentException ex) {
            return get(key);
        }
    }

    /** Come {@link #bind(String)} ma in maiuscolo. */
    public static StringBinding bindUpper(String key) {
        return Bindings.createStringBinding(() -> get(key).toUpperCase(LOCALE.get()), LOCALE);
    }

    /** Come {@link #bind(String)} ma con parametri ({0}, {1}...). */
    public static StringBinding bindFormat(String key, Object... args) {
        return Bindings.createStringBinding(() -> format(key, args), LOCALE);
    }

    /** Binding che si aggiorna al cambio lingua. */
    public static StringBinding bind(String key) {
        return Bindings.createStringBinding(() -> get(key), LOCALE);
    }
}
