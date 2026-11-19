package com.ermaker.layout;

/** Stili di testo usati nel diagramma (equivalenti alle classi Tailwind dell'originale web). */
public enum FontRole {
    ENTITY_TITLE(14, 700, false, false),   // font-bold text-sm
    ENTITY_ATTR(12, 600, false, false),    // font-semibold text-xs
    ENTITY_EMPTY(11, 400, true, false),    // text-[11px] italic
    REL_TITLE(12, 700, false, false),      // font-bold text-xs
    REL_ATTR(11, 600, false, false),       // font-semibold text-[11px]
    EDGE_LABEL(10, 700, false, true),      // font-mono font-bold text-[10px]
    CLASS_TITLE(14, 700, false, false),    // nome classe UML
    CLASS_MEMBER(12, 500, false, false);   // variabili e metodi della classe UML

    public final double size;
    public final int weight;
    public final boolean italic;
    public final boolean mono;

    FontRole(double size, int weight, boolean italic, boolean mono) {
        this.size = size;
        this.weight = weight;
        this.italic = italic;
        this.mono = mono;
    }
}
