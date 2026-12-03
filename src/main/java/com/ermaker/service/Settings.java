package com.ermaker.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Impostazioni utente salvate in settings.properties nella cartella dati dell'app. */
public final class Settings {
    public static final int[] AUTOSAVE_CHOICES = {1, 2, 5, 10, 15, 30};
    private static final int MAX_RECENT = 8;

    private final Path file;
    private boolean dark;
    private String language = "it";
    private boolean autosaveEnabled = true;
    private int autosaveMinutes = 5;
    private String lastOpenDir = "";
    private String lastExportDir = "";
    private boolean updateAuto = true;
    private long updateLastCheck;
    private String lastRunVersion = "";
    private final List<String> recent = new ArrayList<>();

    public Settings(Path file) { this.file = file; }

    public static Settings loadDefault() {
        Settings s = new Settings(AppPaths.settingsFile());
        s.load();
        return s;
    }

    public void load() {
        if (!Files.isRegularFile(file)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException ex) {
            AppLog.error("Lettura impostazioni non riuscita", ex);
            return;
        }
        dark = "dark".equals(p.getProperty("theme", "light"));
        String lang = p.getProperty("language", "it");
        language = "en".equals(lang) ? "en" : "it";
        autosaveEnabled = Boolean.parseBoolean(p.getProperty("autosave.enabled", "true"));
        try {
            autosaveMinutes = normalizeMinutes(Integer.parseInt(p.getProperty("autosave.minutes", "5").trim()));
        } catch (NumberFormatException ex) {
            autosaveMinutes = 5;
        }
        updateAuto = Boolean.parseBoolean(p.getProperty("update.auto", "true"));
        try {
            updateLastCheck = Long.parseLong(p.getProperty("update.lastCheck", "0").trim());
        } catch (NumberFormatException ex) {
            updateLastCheck = 0;
        }
        lastRunVersion = p.getProperty("app.lastVersion", "");
        lastOpenDir = p.getProperty("dir.open", "");
        lastExportDir = p.getProperty("dir.export", "");
        recent.clear();
        for (int i = 0; i < MAX_RECENT; i++) {
            String r = p.getProperty("recent." + i);
            if (r != null && !r.isBlank()) recent.add(r);
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("theme", dark ? "dark" : "light");
        p.setProperty("language", language);
        p.setProperty("autosave.enabled", Boolean.toString(autosaveEnabled));
        p.setProperty("autosave.minutes", Integer.toString(autosaveMinutes));
        p.setProperty("update.auto", Boolean.toString(updateAuto));
        p.setProperty("update.lastCheck", Long.toString(updateLastCheck));
        p.setProperty("app.lastVersion", lastRunVersion);
        p.setProperty("dir.open", lastOpenDir);
        p.setProperty("dir.export", lastExportDir);
        for (int i = 0; i < recent.size(); i++) p.setProperty("recent." + i, recent.get(i));
        try {
            Files.createDirectories(file.getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                p.store(new java.io.OutputStreamWriter(out, java.nio.charset.StandardCharsets.UTF_8), "ER-Maker settings");
            }
        } catch (IOException ex) {
            AppLog.error("Salvataggio impostazioni non riuscito", ex);
        }
    }

    public static int normalizeMinutes(int m) {
        int best = AUTOSAVE_CHOICES[0];
        for (int c : AUTOSAVE_CHOICES) if (Math.abs(c - m) < Math.abs(best - m)) best = c;
        return best;
    }

    public boolean isDark() { return dark; }
    public void setDark(boolean d) { dark = d; }
    public String getLanguage() { return language; }
    public void setLanguage(String l) { language = "en".equals(l) ? "en" : "it"; }
    public boolean isAutosaveEnabled() { return autosaveEnabled; }
    public void setAutosaveEnabled(boolean v) { autosaveEnabled = v; }
    public int getAutosaveMinutes() { return autosaveMinutes; }
    public void setAutosaveMinutes(int m) { autosaveMinutes = normalizeMinutes(m); }
    /** Controllo automatico degli aggiornamenti all'avvio e ogni poche ore. */
    public boolean isUpdateAuto() { return updateAuto; }
    public void setUpdateAuto(boolean v) { updateAuto = v; }
    /** Ultimo controllo eseguito (millisecondi dal 1970), per non interrogare GitHub a ogni avvio. */
    public long getUpdateLastCheck() { return updateLastCheck; }
    public void setUpdateLastCheck(long t) { updateLastCheck = t; }
    /** Versione con cui l'app e' stata avviata l'ultima volta (serve a mostrare "aggiornato alla versione X"). */
    public String getLastRunVersion() { return lastRunVersion; }
    public void setLastRunVersion(String v) { lastRunVersion = v == null ? "" : v; }
    public String getLastOpenDir() { return lastOpenDir; }
    public void setLastOpenDir(String d) { lastOpenDir = d == null ? "" : d; }
    public String getLastExportDir() { return lastExportDir; }
    public void setLastExportDir(String d) { lastExportDir = d == null ? "" : d; }
    public List<String> getRecent() { return recent; }

    public void addRecent(Path p) {
        String s = p.toAbsolutePath().toString();
        recent.remove(s);
        recent.add(0, s);
        while (recent.size() > MAX_RECENT) recent.remove(recent.size() - 1);
    }
}
