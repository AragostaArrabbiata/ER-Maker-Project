package com.ermaker.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Entita' (rettangolo), relazione (esagono) o classe UML (rettangolo giallo).
 * Per la classe: {@code attributes} = variabili, {@code methods} = metodi. width/height = 0 significa "automatico".
 */
public final class ErNode {
    private String id;
    private final NodeType type;
    private String name;
    private double x;
    private double y;
    private double width;
    private double height;
    private final List<ErAttribute> attributes = new ArrayList<>();
    private final List<ErAttribute> methods = new ArrayList<>();

    public ErNode(String id, NodeType type, String name, double x, double y) {
        this.id = id;
        this.type = type;
        this.name = name;
        this.x = x;
        this.y = y;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public NodeType getType() { return type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public double getWidth() { return width; }
    public void setWidth(double width) { this.width = width; }
    public double getHeight() { return height; }
    public void setHeight(double height) { this.height = height; }
    public List<ErAttribute> getAttributes() { return attributes; }
    /** Metodi della classe UML (vuoto per entita' e relazioni). */
    public List<ErAttribute> getMethods() { return methods; }

    public ErNode copy() {
        ErNode n = new ErNode(id, type, name, x, y);
        n.width = width;
        n.height = height;
        for (ErAttribute a : attributes) n.attributes.add(a.copy());
        for (ErAttribute a : methods) n.methods.add(a.copy());
        return n;
    }
}
