package com.ermaker.model;

/**
 * Tipo di collegamento. ER = linea con cardinalita' (comportamento storico);
 * gli altri sono i collegamenti UML fra classi.
 * La freccia / il rombo sono disegnati dal lato indicato da {@link #targetMarker()} / {@link #sourceMarker()}.
 */
public enum LinkKind {
    ER("er", false, false, false),
    ASSOCIATION("association", false, false, false),
    INHERITANCE("inheritance", false, true, false),       // triangolo vuoto sulla classe padre (target)
    REALIZATION("realization", true, true, false),        // tratteggiata + triangolo vuoto sul target
    AGGREGATION("aggregation", false, false, true),       // rombo vuoto sul source ("contenitore")
    COMPOSITION("composition", false, false, true),       // rombo pieno sul source
    DEPENDENCY("dependency", true, true, false);          // tratteggiata + freccia aperta sul target

    private final String key;
    private final boolean dashed;
    private final boolean target;
    private final boolean source;

    LinkKind(String key, boolean dashed, boolean target, boolean source) {
        this.key = key;
        this.dashed = dashed;
        this.target = target;
        this.source = source;
    }

    public String key() { return key; }
    public boolean isUml() { return this != ER; }
    public boolean dashed() { return dashed; }
    public boolean targetMarker() { return target; }
    public boolean sourceMarker() { return source; }

    public static LinkKind fromKey(String k) {
        if (k != null) for (LinkKind v : values()) if (v.key.equalsIgnoreCase(k)) return v;
        return ER;
    }

    /** Tipi proposti all'utente per i collegamenti UML. */
    public static LinkKind[] umlKinds() {
        return new LinkKind[]{ASSOCIATION, INHERITANCE, REALIZATION, AGGREGATION, COMPOSITION, DEPENDENCY};
    }
}
