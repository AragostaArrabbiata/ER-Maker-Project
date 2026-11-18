package com.ermaker.model;

/** Tipo di elemento del diagramma ER. */
public enum NodeType {
    ENTITY("entity"),
    RELATIONSHIP("relationship");

    private final String key;

    NodeType(String key) { this.key = key; }

    /** Valore usato nei file (identico a quello della versione web). */
    public String key() { return key; }

    public static NodeType fromKey(String k) {
        return "relationship".equalsIgnoreCase(k) ? RELATIONSHIP : ENTITY;
    }
}
