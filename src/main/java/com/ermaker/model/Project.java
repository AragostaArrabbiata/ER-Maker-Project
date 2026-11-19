package com.ermaker.model;

import java.util.ArrayList;
import java.util.List;

/** Contenuto completo di un progetto ER. */
public final class Project {
    private String name = "";
    private final List<ErNode> nodes = new ArrayList<>();
    private final List<ErEdge> edges = new ArrayList<>();
    private int entityCounter = 1;
    private int relationCounter = 1;
    private int classCounter = 1;

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }
    public List<ErNode> getNodes() { return nodes; }
    public List<ErEdge> getEdges() { return edges; }
    public int getEntityCounter() { return entityCounter; }
    public void setEntityCounter(int v) { entityCounter = Math.max(1, v); }
    public int getRelationCounter() { return relationCounter; }
    public void setRelationCounter(int v) { relationCounter = Math.max(1, v); }
    public int getClassCounter() { return classCounter; }
    public void setClassCounter(int v) { classCounter = Math.max(1, v); }

    public ErNode findNode(String id) {
        for (ErNode n : nodes) if (n.getId().equals(id)) return n;
        return null;
    }

    public ErEdge findEdge(String id) {
        for (ErEdge e : edges) if (e.getId().equals(id)) return e;
        return null;
    }
}
