package com.ermaker.layout;

import com.ermaker.model.ErNode;

/** Geometria calcolata di un elemento. Le coordinate "rel" sono relative all'angolo in alto a sinistra. */
public final class NodeLayout {
    public final ErNode node;
    public double w;
    public double h;

    public double titleX;
    public double titleCy;
    /** Entita': ordinata (centro) della linea che separa titolo e attributi. */
    public double dividerY;
    /** Relazione: sottolineatura del titolo. */
    public double underlineX1;
    public double underlineX2;
    public double underlineY;
    /** Testo "Nessun attributo" (solo entita' senza attributi). */
    public boolean empty;
    public double emptyCx;
    public double emptyCy;

    public double[] rowIconCx = new double[0];
    public double[] rowTextX = new double[0];
    public double[] rowCy = new double[0];

    public NodeLayout(ErNode node) { this.node = node; }

    public double centerX() { return node.getX() + w / 2; }
    public double centerY() { return node.getY() + h / 2; }

    public boolean contains(double px, double py) {
        return px >= node.getX() && px <= node.getX() + w && py >= node.getY() && py <= node.getY() + h;
    }
}
