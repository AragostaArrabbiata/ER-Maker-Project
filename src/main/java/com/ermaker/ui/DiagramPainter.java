package com.ermaker.ui;

import com.ermaker.layout.FontRole;
import com.ermaker.layout.LayoutEngine;
import com.ermaker.layout.NodeLayout;
import com.ermaker.layout.Palette;
import com.ermaker.layout.TextMeasurer;
import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.NodeType;
import com.ermaker.model.Project;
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
            if (g != null) gc.strokeLine(g.x1, g.y1, g.x2, g.y2);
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
        if (l.node.getType() == NodeType.ENTITY) entity(gc, l, pal, o, selected, source);
        else relationship(gc, l, pal, o, selected, source);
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
