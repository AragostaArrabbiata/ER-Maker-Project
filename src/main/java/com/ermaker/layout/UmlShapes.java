package com.ermaker.layout;

import com.ermaker.model.LinkKind;

/**
 * Geometria dei simboli dei collegamenti UML (triangolo, rombo, freccia aperta).
 * Puro calcolo, condiviso da schermo/PNG ({@code DiagramPainter}) e SVG ({@code SvgExporter}).
 */
public final class UmlShapes {
    private UmlShapes() {}

    public static final double TRI_LEN = 16, TRI_HALF = 8;
    public static final double DIA_LEN = 20, DIA_HALF = 7;
    public static final double ARROW_LEN = 13, ARROW_HALF = 6;

    /** Il simbolo e' un poligono chiuso (true) oppure una freccia aperta a due tratti (false). */
    public static boolean closed(LinkKind k) { return k != LinkKind.DEPENDENCY && k != LinkKind.ASSOCIATION; }

    /** Rombo / triangolo riempiti di colore pieno (solo composizione). */
    public static boolean solid(LinkKind k) { return k == LinkKind.COMPOSITION; }

    /**
     * Punti del simbolo per il collegamento {@code kind}.
     *
     * @param atSource true per il simbolo sul lato di partenza (rombo), false per quello sul lato di arrivo
     * @param tx,ty    punto sul bordo della classe dove poggia la punta
     * @param ux,uy    versore che dal bordo punta verso l'interno della linea
     * @return {xs, ys} oppure null se questo lato non ha simbolo
     */
    public static double[][] marker(LinkKind kind, boolean atSource, double tx, double ty, double ux, double uy) {
        if (atSource ? !kind.sourceMarker() : !kind.targetMarker()) return null;
        double px = -uy, py = ux;
        if (kind == LinkKind.AGGREGATION || kind == LinkKind.COMPOSITION) {
            double mx = tx + ux * DIA_LEN / 2, my = ty + uy * DIA_LEN / 2;
            return new double[][]{
                    {tx, mx + px * DIA_HALF, tx + ux * DIA_LEN, mx - px * DIA_HALF},
                    {ty, my + py * DIA_HALF, ty + uy * DIA_LEN, my - py * DIA_HALF}};
        }
        if (kind == LinkKind.DEPENDENCY) {
            double bx = tx + ux * ARROW_LEN, by = ty + uy * ARROW_LEN;
            return new double[][]{
                    {bx + px * ARROW_HALF, tx, bx - px * ARROW_HALF},
                    {by + py * ARROW_HALF, ty, by - py * ARROW_HALF}};
        }
        double bx = tx + ux * TRI_LEN, by = ty + uy * TRI_LEN;
        return new double[][]{
                {tx, bx + px * TRI_HALF, bx - px * TRI_HALF},
                {ty, by + py * TRI_HALF, by - py * TRI_HALF}};
    }
}
