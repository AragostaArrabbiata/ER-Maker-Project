package com.ermaker.model;

/** Attributo di un'entita' o di una relazione. */
public final class ErAttribute {
    private String id;
    private String name;
    private boolean pk;

    public ErAttribute(String id, String name, boolean pk) {
        this.id = id;
        this.name = name;
        this.pk = pk;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isPk() { return pk; }
    public void setPk(boolean pk) { this.pk = pk; }

    public ErAttribute copy() { return new ErAttribute(id, name, pk); }
}
