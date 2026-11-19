package com.ermaker.ui;

import com.ermaker.layout.FontRole;
import com.ermaker.layout.LayoutEngine;
import com.ermaker.layout.NodeLayout;
import com.ermaker.layout.Palette;
import com.ermaker.layout.TextMeasurer;
import com.ermaker.layout.UmlShapes;
import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.NodeType;
import com.ermaker.model.Project;
import com.ermaker.model.UmlText;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Disegna il diagramma su un GraphicsContext (schermo ed esportazione immagini usano lo stesso codice). */
public final class DiagramPainter {
    private DiagramPainter() {}

    private static final DropShadow SHADOW =
            new DropShadow(BlurType.GAUSSIAN, Color.rgb(0, 0, 0, 0.14), 8, 0, 0, 3);

    public static final class Options {
        public Set<String> selected = Set.of();
        public String sourceId;
        public boolean shadows;
        public String emptyLabel = "";
        /** Sullo schermo i collegamenti UML senza etichetta mostrano un piccolo "..." cliccabile. */
        public boolean umlChips;
    }

    public static void paint(GraphicsContext gc, Project p, Map<String, NodeLayout> layouts, Palette pal,
                             TextMeasurer m, Options o) {
        gc.setEffect(null);
        gc.setLineCap(StrokeLineCap.BUTT);
        gc.setLineJoin(StrokeLineJoin.MITER);

        // 1) linee
        gc.setStroke(Color.web(pal.edge));
        gc.setLineWidth(2);
        for (ErEdge e : p.getEdges()) {
            LayoutEngine.EdgeGeom g = LayoutEngine.edge(e, layouts);
            if (g == null) continue;
            if (e.getKind().dashed()) gc.setLineDashes(7, 5);
            gc.strokeLine(g.x1, g.y1, g.x2, g.y2);
            gc.setLineDashes((double[]) null);
            if (e.isUml()) umlMarkers(gc, e, g, pal);
        }

        // 2) elementi (quelli selezionati / sorgente sopra gli altri, come z-20 dell'originale)
        List<NodeLayout> top = new ArrayList<>();
        for (ErNode n : p.getNodes()) {
            NodeLayout l = layouts.get(n.getId());
            if (l == null) continue;
            if (isHighlighted(n, o)) top.add(l); else node(gc, l, pal, o, false, false);
        }
        for (NodeLayout l : top) {
            boolean src = o.sourceId != null && o.sourceId.equals(l.node.getId());
            node(gc, l, pal, o, o.selected.contains(l.node.getId()), src);
        }

        // 3) etichette cardinalita'
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        for (ErEdge e : p.getEdges()) {
            LayoutEngine.EdgeGeom g = LayoutEngine.edge(e, layouts);
            if (g == null) continue;
            if (e.isUml() && !o.umlChips && (e.getCardinality() == null || e.getCardinality().isEmpty())) continue;
            String t = LayoutEngine.edgeText(e);
            double lw = LayoutEngine.labelWidth(m, t), lh = LayoutEngine.LABEL_HEIGHT;
            double x = g.lx - lw / 2, y = g.ly - lh / 2;
            gc.setFill(Color.web(pal.labelBg));
            gc.fillRoundRect(x, y, lw, lh, 8, 8);
            gc.setStroke(Color.web(pal.labelBorder));
            gc.setLineWidth(1);
            gc.strokeRoundRect(x + 0.5, y + 0.5, lw - 1, lh - 1, 7, 7);
            gc.setFill(Color.web(pal.labelText));
            gc.setFont(Fonts.forRole(FontRole.EDGE_LABEL));
            gc.fillText(t, g.lx, g.ly);
        }
    }

    private static boolean isHighlighted(ErNode n, Options o) {
        return o.selected.contains(n.getId()) || (o.sourceId != null && o.sourceId.equals(n.getId()));
    }

    private static void node(GraphicsContext gc, NodeLayout l, Palette pal, Options o, boolean selected, boolean source) {
        switch (l.node.getType()) {
            case ENTITY: entity(gc, l, pal, o, selected, source); break;
            case CLASS: umlClass(gc, l, pal, o, selected, source); break;
            default: relationship(gc, l, pal, o, selected, source); break;
        }
    }

    // ------------------------------------------------------------- entita'
    private static void entity(GraphicsContext gc, NodeLayout l, Palette pal, Options o, boolean selected, boolean source) {
        ErNode n = l.node;
        double x = n.getX(), y = n.getY(), w = l.w, h = l.h;

        if (source || selected) {
            double ring = source ? 4 : 2;                 // ring-4 giallo / ring-2 blu
            double t = 2 + ring;                          // + ring-offset-2 bianco
            gc.setFill(Color.web(source ? Palette.SOURCE : Palette.RING));
            gc.fillRoundRect(x - t, y - t, w + 2 * t, h + 2 * t, 2 * (2 + t), 2 * (2 + t));
            gc.setFill(Color.WHITE);
            gc.fillRoundRect(x - 2, y - 2, w + 4, h + 4, 8, 8);
        }

        if (o.shadows) gc.setEffect(SHADOW);
        gc.setFill(Color.web(pal.entityFill));
        gc.fillRoundRect(x, y, w, h, 4, 4);
        gc.setEffect(null);

        gc.setStroke(Color.web(pal.entityStroke));
        gc.setLineWidth(2);
        gc.strokeRoundRect(x + 1, y + 1, w - 2, h - 2, 3, 3);
        gc.strokeLine(x + 1, y + l.dividerY, x + w - 1, y + l.dividerY);

        gc.setTextBaseline(VPos.CENTER);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web(pal.entityTitle));
        gc.setFont(Fonts.forRole(FontRole.ENTITY_TITLE));
        gc.fillText(n.getName(), x + l.titleX, y + l.titleCy);

        if (l.empty) {
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFill(Color.web(pal.entityEmpty));
            gc.setFont(Fonts.forRole(FontRole.ENTITY_EMPTY));
            gc.fillText(o.emptyLabel, x + l.emptyCx, y + l.emptyCy);
            gc.setTextAlign(TextAlignment.LEFT);
        }
        attributes(gc, l, x, y, pal.entityIcon, pal.entityText, 5, FontRole.ENTITY_ATTR);
    }

    // ---------------------------------------------------------- classe UML
    private static void umlClass(GraphicsContext gc, NodeLayout l, Palette pal, Options o, boolean selected, boolean source) {
        ErNode n = l.node;
        double x = n.getX(), y = n.getY(), w = l.w, h = l.h;

        if (source || selected) {
            double ring = source ? 4 : 2;
            double t = 2 + ring;
            gc.setFill(Color.web(source ? Palette.SOURCE : Palette.RING));
            gc.fillRoundRect(x - t, y - t, w + 2 * t, h + 2 * t, 2 * (2 + t), 2 * (2 + t));
            gc.setFill(Color.WHITE);
            gc.fillRoundRect(x - 2, y - 2, w + 4, h + 4, 8, 8);
        }

        if (o.shadows) gc.setEffect(SHADOW);
        gc.setFill(Color.web(pal.classFill));
        gc.fillRoundRect(x, y, w, h, 4, 4);
        gc.setEffect(null);

        gc.setStroke(Color.web(pal.classStroke));
        gc.setLineWidth(2);
        gc.strokeRoundRect(x + 1, y + 1, w - 2, h - 2, 3, 3);
        gc.strokeLine(x + 1, y + l.dividerY, x + w - 1, y + l.dividerY);
        gc.strokeLine(x + 1, y + l.dividerY2, x + w - 1, y + l.dividerY2);

        gc.setTextBaseline(VPos.CENTER);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.web(pal.classTitle));
        gc.setFont(Fonts.forRole(FontRole.CLASS_TITLE));
        gc.fillText(n.getName(), x + w / 2, y + l.titleCy);

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web(pal.classText));
        gc.setFont(Fonts.forRole(FontRole.CLASS_MEMBER));
        List<ErAttribute> fields = n.getAttributes();
        for (int k = 0; k < fields.size(); k++) {
            gc.fillText(UmlText.display(fields.get(k).getName(), false), x + l.memberX, y + l.rowCy[k]);
        }
        List<ErAttribute> methods = n.getMethods();
        for (int k = 0; k < methods.size(); k++) {
            gc.fillText(UmlText.display(methods.get(k).getName(), true), x + l.memberX, y + l.methodCy[k]);
        }
    }

    /** Rombo / triangolo / freccia ai due estremi di un collegamento UML. */
    private static void umlMarkers(GraphicsContext gc, ErEdge e, LayoutEngine.EdgeGeom g, Palette pal) {
        double len = Math.hypot(g.x2 - g.x1, g.y2 - g.y1);
        if (len < 1) return;
        double ux = (g.x2 - g.x1) / len, uy = (g.y2 - g.y1) / len;
        marker(gc, e, UmlShapes.marker(e.getKind(), false, g.x2, g.y2, -ux, -uy), pal);
        marker(gc, e, UmlShapes.marker(e.getKind(), true, g.x1, g.y1, ux, uy), pal);
    }

    private static void marker(GraphicsContext gc, ErEdge e, double[][] pts, Palette pal) {
        if (pts == null) return;
        gc.setLineWidth(2);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        gc.setStroke(Color.web(pal.edge));
        if (UmlShapes.closed(e.getKind())) {
            gc.setFill(Color.web(UmlShapes.solid(e.getKind()) ? pal.edge : pal.labelBg));
            gc.fillPolygon(pts[0], pts[1], pts[0].length);
            gc.strokePolygon(pts[0], pts[1], pts[0].length);
        } else {
            gc.strokePolyline(pts[0], pts[1], pts[0].length);
        }
        gc.setLineJoin(StrokeLineJoin.MITER);
    }

    // ----------------------------------------------------------- relazione
    private static void relationship(GraphicsContext gc, NodeLayout l, Palette pal, Options o, boolean selected, boolean source) {
        ErNode n = l.node;
        double x = n.getX(), y = n.getY(), w = l.w, h = l.h, i = LayoutEngine.HEX_INSET;
        double[] xs = {x + i, x + w - i, x + w, x + w - i, x + i, x};
        double[] ys = {y, y, y + h / 2, y + h, y + h, y + h / 2};

        if (o.shadows) gc.setEffect(SHADOW);
        gc.setFill(Color.web(pal.relFill));
        gc.fillPolygon(xs, ys, 6);
        gc.setEffect(null);

        gc.setLineJoin(StrokeLineJoin.ROUND);
        if (source) { gc.setStroke(Color.web(Palette.SOURCE)); gc.setLineWidth(4); }
        else if (selected) { gc.setStroke(Color.web(Palette.RING)); gc.setLineWidth(4); }
        else { gc.setStroke(Color.web(pal.relStroke)); gc.setLineWidth(2); }
        gc.strokePolygon(xs, ys, 6);
        gc.setLineJoin(StrokeLineJoin.MITER);

        gc.setStroke(Color.web(pal.relUnderline));
        gc.setLineWidth(1);
        gc.strokeLine(x + l.underlineX1, y + l.underlineY, x + l.underlineX2, y + l.underlineY);

        gc.setTextBaseline(VPos.CENTER);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web(pal.relTitle));
        gc.setFont(Fonts.forRole(FontRole.REL_TITLE));
        gc.fillText(n.getName(), x + l.titleX, y + l.titleCy);
        attributes(gc, l, x, y, pal.relIcon, pal.relText, 4, FontRole.REL_ATTR);
    }

    private static void attributes(GraphicsContext gc, NodeLayout l, double x, double y,
                                   String iconColor, String textColor, double iconR, FontRole role) {
        List<ErAttribute> attrs = l.node.getAttributes();
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setTextBaseline(VPos.CENTER);
        for (int k = 0; k < attrs.size(); k++) {
            ErAttribute a = attrs.get(k);
            double cx = x + l.rowIconCx[k], cy = y + l.rowCy[k];
            if (a.isPk()) {
                gc.setFill(Color.web(iconColor));
                gc.fillOval(cx - iconR, cy - iconR, iconR * 2, iconR * 2);
            } else {
                gc.setStroke(Color.web(iconColor));
                gc.setLineWidth(2);
                gc.strokeOval(cx - iconR + 1, cy - iconR + 1, iconR * 2 - 2, iconR * 2 - 2);
            }
            gc.setFill(Color.web(textColor));
            gc.setFont(Fonts.forRole(role));
            gc.fillText(a.getName(), x + l.rowTextX[k], cy);
        }
    }
}
