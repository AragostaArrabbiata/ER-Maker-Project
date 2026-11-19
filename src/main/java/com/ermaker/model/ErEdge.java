package com.ermaker.model;

/**
 * Collegamento fra due elementi.
 * ER: cardinalita' ([0,1], [1,1], [0,N], [1,N]). UML: {@link #getKind()} + etichetta libera (molteplicita', ruolo...),
 * salvata nello stesso campo "cardinality".
 */
public final class ErEdge {
    private final String id;
    private String sourceId;
    private String targetId;
    private String cardinality;
    private LinkKind kind;

    public ErEdge(String id, String sourceId, String targetId, String cardinality) {
        this(id, sourceId, targetId, cardinality, LinkKind.ER);
    }

    public ErEdge(String id, String sourceId, String targetId, String cardinality, LinkKind kind) {
        this.id = id;
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.cardinality = cardinality;
        this.kind = kind == null ? LinkKind.ER : kind;
    }

    public String getId() { return id; }
    public String getSourceId() { return sourceId; }
    public String getTargetId() { return targetId; }
    public String getCardinality() { return cardinality; }
    public void setCardinality(String cardinality) { this.cardinality = cardinality; }
    public LinkKind getKind() { return kind; }
    public void setKind(LinkKind kind) { this.kind = kind == null ? LinkKind.ER : kind; }
    public boolean isUml() { return kind.isUml(); }

    /** Scambia partenza e arrivo (cambia il lato di freccia / rombo). */
    public void reverse() {
        String t = sourceId;
        sourceId = targetId;
        targetId = t;
    }

    public ErEdge copy() { return new ErEdge(id, sourceId, targetId, cardinality, kind); }
}
