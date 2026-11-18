package com.ermaker.ui;

import javafx.scene.Parent;
import javafx.scene.Scene;

import java.util.ArrayList;
import java.util.List;

/**
 * Gestione tema chiaro/scuro: stesso layout (base.css), colori diversi (light.css / dark.css).
 * Il cambio e' immediato su tutte le finestre e i popup registrati.
 */
public final class ThemeManager {
    private ThemeManager() {}

    private static final List<Scene> SCENES = new ArrayList<>();
    private static final List<Parent> PARENTS = new ArrayList<>();
    private static boolean dark;

    private static String sheet(String name) {
        return ThemeManager.class.getResource("/css/" + name).toExternalForm();
    }

    private static List<String> sheets() {
        return List.of(sheet("base.css"), sheet(dark ? "dark.css" : "light.css"));
    }

    public static boolean isDark() { return dark; }

    public static void register(Scene s) {
        SCENES.add(s);
        s.getStylesheets().setAll(sheets());
    }

    /** Per i contenuti dei Popup (hanno una scena propria): serve anche la classe "themed". */
    public static void register(Parent p) {
        if (!p.getStyleClass().contains("themed")) p.getStyleClass().add("themed");
        PARENTS.add(p);
        p.getStylesheets().setAll(sheets());
    }

    public static void setDark(boolean d) {
        dark = d;
        List<String> sh = sheets();
        for (Scene s : SCENES) s.getStylesheets().setAll(sh);
        for (Parent p : PARENTS) p.getStylesheets().setAll(sh);
    }
}
