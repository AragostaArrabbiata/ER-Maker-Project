package com.ermaker.layout;

/** Colori del diagramma (valori Tailwind dell'originale) per tema chiaro e scuro. */
public final class Palette {
    public final String bg;
    public final String gridDot;
    public final double gridAlpha;
    public final String edge;
    public final String entityFill, entityStroke, entityTitle, entityText, entityIcon, entityEmpty;
    public final String relFill, relStroke, relTitle, relUnderline, relText, relIcon;
    public final String labelBg, labelBorder, labelText;
    public final String classFill, classStroke, classTitle, classText, classEmpty;

    private Palette(String bg, String gridDot, double gridAlpha, String edge,
                    String entityFill, String entityStroke, String entityTitle, String entityText,
                    String entityIcon, String entityEmpty,
                    String relFill, String relStroke, String relTitle, String relUnderline,
                    String relText, String relIcon,
                    String labelBg, String labelBorder, String labelText,
                    String classFill, String classStroke, String classTitle, String classText, String classEmpty) {
        this.bg = bg; this.gridDot = gridDot; this.gridAlpha = gridAlpha; this.edge = edge;
        this.entityFill = entityFill; this.entityStroke = entityStroke; this.entityTitle = entityTitle;
        this.entityText = entityText; this.entityIcon = entityIcon; this.entityEmpty = entityEmpty;
        this.relFill = relFill; this.relStroke = relStroke; this.relTitle = relTitle;
        this.relUnderline = relUnderline; this.relText = relText; this.relIcon = relIcon;
        this.labelBg = labelBg; this.labelBorder = labelBorder; this.labelText = labelText;
        this.classFill = classFill; this.classStroke = classStroke; this.classTitle = classTitle;
        this.classText = classText; this.classEmpty = classEmpty;
    }

    public static final String RING = "#3b82f6";      // blue-500
    public static final String SOURCE = "#facc15";    // yellow-400

    /** Tema chiaro (usato anche per l'esportazione, come nell'originale). */
    public static final Palette LIGHT = new Palette(
            "#f1f5f9", "#9ca3af", 0.35, "#475569",
            "#eff6ff", "#2563eb", "#1e3a8a", "#1e3a8a", "#1d4ed8", "#60a5fa",
            "#ecfdf5", "#059669", "#064e3b", "#34d399", "#064e3b", "#065f46",
            "#ffffff", "#3b82f6", "#2563eb",
            "#fef9c3", "#ca8a04", "#713f12", "#713f12", "#a16207");

    public static final Palette DARK = new Palette(
            "#0f172a", "#4b5563", 0.45, "#475569",
            "#1e293b", "#60a5fa", "#dbeafe", "#e2e8f0", "#f1f5f9", "#64748b",
            "#1e293b", "#34d399", "#6ee7b7", "#047857", "#e2e8f0", "#f1f5f9",
            "#1e293b", "#3b82f6", "#93c5fd",
            "#422006", "#facc15", "#fef08a", "#fef9c3", "#ca8a04");
}
