package com.ermaker.model;

/** Tipo di elemento del diagramma: entita'/relazione (ER) oppure classe (UML). */
public enum NodeType {
    ENTITY("entity"),
    RELATIONSHIP("relationship"),
    CLASS("class");

    private final String key;

    NodeType(String key) { this.key = key; }

    /** Valore usato nei file (identico a quello della versione web). */
    public String key() { return key; }

    public static NodeType fromKey(String k) {
        if ("relationship".equalsIgnoreCase(k)) return RELATIONSHIP;
        if ("class".equalsIgnoreCase(k)) return CLASS;
        return ENTITY;
    }
}
