package com.ermaker.model;

/** Collegamento fra due elementi, con cardinalita' ([0,1], [1,1], [0,N], [1,N]). */
public final class ErEdge {
    private final String id;
    private final String sourceId;
    private final String targetId;
    private String cardinality;

    public ErEdge(String id, String sourceId, String targetId, String cardinality) {
        this.id = id;
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.cardinality = cardinality;
    }

    public String getId() { return id; }
    public String getSourceId() { return sourceId; }
    public String getTargetId() { return targetId; }
    public String getCardinality() { return cardinality; }
    public void setCardinality(String cardinality) { this.cardinality = cardinality; }

    public ErEdge copy() { return new ErEdge(id, sourceId, targetId, cardinality); }
}
