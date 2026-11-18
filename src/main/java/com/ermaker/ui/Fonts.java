package com.ermaker.ui;

import com.ermaker.layout.FontRole;
import com.ermaker.service.AppLog;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Carica i font incorporati (Inter + Font Awesome) e fornisce i font del diagramma. */
public final class Fonts {
    private Fonts() {}

    private static final String[] FILES = {
            "Inter-Regular.ttf", "Inter-Italic.ttf", "Inter-Medium.ttf", "Inter-SemiBold.ttf", "Inter-Bold.ttf",
            "fa-solid-900.ttf", "fa-regular-400.ttf"};

    private static String interRegular, interItalic, interMedium, interSemi, interBold, faSolid, faRegular;
    private static boolean hasInter;
    private static String fallbackFamily = "System";
    private static final Map<String, Font> CACHE = new HashMap<>();

    public static void load() {
        for (String f : FILES) {
            try (InputStream in = Fonts.class.getResourceAsStream("/fonts/" + f)) {
                if (in == null) continue;
                Font font = Font.loadFont(in, 12);
                if (font == null) continue;
                switch (f) {
                    case "Inter-Regular.ttf": interRegular = font.getName(); break;
                    case "Inter-Italic.ttf": interItalic = font.getName(); break;
                    case "Inter-Medium.ttf": interMedium = font.getName(); break;
                    case "Inter-SemiBold.ttf": interSemi = font.getName(); break;
                    case "Inter-Bold.ttf": interBold = font.getName(); break;
                    case "fa-solid-900.ttf": faSolid = font.getName(); break;
                    case "fa-regular-400.ttf": faRegular = font.getName(); break;
                    default: break;
                }
            } catch (Exception ex) {
                AppLog.error("Font non caricato: " + f, ex);
            }
        }
        hasInter = interRegular != null && interBold != null;
        java.util.List<String> fams = Font.getFamilies();
        if (fams.contains("Segoe UI")) fallbackFamily = "Segoe UI";
    }

    public static boolean hasIconFont() { return faSolid != null; }

    /** Font Awesome Solid. */
    public static Font solid(double size) { return named(faSolid, size, "Segoe UI Symbol"); }

    /** Font Awesome Regular. */
    public static Font regular(double size) { return named(faRegular, size, "Segoe UI Symbol"); }

    public static Font ui(int weight, double size, boolean italic) {
        String key = "ui" + weight + (italic ? "i" : "n") + size;
        return CACHE.computeIfAbsent(key, k -> {
            if (hasInter) {
                String name;
                if (italic && interItalic != null) name = interItalic;
                else if (weight >= 700) name = interBold;
                else if (weight >= 600 && interSemi != null) name = interSemi;
                else if (weight >= 500 && interMedium != null) name = interMedium;
                else name = interRegular;
                return new Font(name, size);
            }
            return Font.font(fallbackFamily, weight >= 600 ? FontWeight.BOLD : FontWeight.NORMAL,
                    italic ? FontPosture.ITALIC : FontPosture.REGULAR, size);
        });
    }

    public static Font mono(double size) {
        return CACHE.computeIfAbsent("mono" + size, k -> {
            Font f = Font.font("Consolas", FontWeight.BOLD, size);
            return f;
        });
    }

    public static Font forRole(FontRole r) {
        return r.mono ? mono(r.size) : ui(r.weight, r.size, r.italic);
    }

    private static Font named(String name, double size, String fallback) {
        String key = "n" + name + size;
        return CACHE.computeIfAbsent(key, k -> name != null ? new Font(name, size) : new Font(fallback, size));
    }
}
