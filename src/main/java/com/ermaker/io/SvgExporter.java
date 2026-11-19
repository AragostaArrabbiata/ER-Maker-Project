package com.ermaker.io;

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

import java.util.Locale;
import java.util.Map;

/** Esporta il diagramma come SVG vettoriale (sfondo bianco con griglia, come l'esportazione JPG originale). */
public final class SvgExporter {
    private SvgExporter() {}

    private static final String FONT = "Inter, 'Segoe UI', Arial, sans-serif";
    private static final String MONO = "Consolas, 'Courier New', monospace";

    public static String export(Project p, TextMeasurer m, String emptyLabel) {
        Palette pal = Palette.LIGHT;
        Map<String, NodeLayout> layouts = LayoutEngine.layoutAll(p, m, emptyLabel);
        double[] b = LayoutEngine.bounds(p, layouts, 40);
        if (b == null) b = new double[]{0, 0, 400, 300};
        // l'etichetta di una cardinalita' puo' sporgere: allargo se serve
        double w = b[2] - b[0], h = b[3] - b[1];

        StringBuilder s = new StringBuilder(8192);
        s.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        s.append(String.format(Locale.ROOT,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%s\" height=\"%s\" viewBox=\"%s %s %s %s\">\n",
                f(w), f(h), f(b[0]), f(b[1]), f(w), f(h)));
        s.append("<defs><pattern id=\"grid\" x=\"-1\" y=\"-1\" width=\"24\" height=\"24\" patternUnits=\"userSpaceOnUse\">")
                .append("<rect x=\"0\" y=\"0\" width=\"2\" height=\"2\" fill=\"").append(pal.gridDot)
                .append("\" fill-opacity=\"0.6\"/></pattern></defs>\n");
        s.append(String.format(Locale.ROOT, "<rect x=\"%s\" y=\"%s\" width=\"%s\" height=\"%s\" fill=\"#ffffff\"/>\n",
                f(b[0]), f(b[1]), f(w), f(h)));
        s.append(String.format(Locale.ROOT, "<rect x=\"%s\" y=\"%s\" width=\"%s\" height=\"%s\" fill=\"url(#grid)\"/>\n",
                f(b[0]), f(b[1]), f(w), f(h)));

        for (ErEdge e : p.getEdges()) {
            LayoutEngine.EdgeGeom g = LayoutEngine.edge(e, layouts);
            if (g == null) continue;
            s.append(String.format(Locale.ROOT,
                    "<line x1=\"%s\" y1=\"%s\" x2=\"%s\" y2=\"%s\" stroke=\"%s\" stroke-width=\"2\"%s/>\n",
                    f(g.x1), f(g.y1), f(g.x2), f(g.y2), pal.edge, e.getKind().dashed() ? " stroke-dasharray=\"7 5\"" : ""));
            if (e.isUml()) umlMarkers(s, e, g, pal);
        }

        for (ErNode n : p.getNodes()) node(s, layouts.get(n.getId()), pal, emptyLabel);

        for (ErEdge e : p.getEdges()) {
            LayoutEngine.EdgeGeom g = LayoutEngine.edge(e, layouts);
            if (g == null) continue;
            if (e.isUml() && (e.getCardinality() == null || e.getCardinality().isEmpty())) continue;
            String t = LayoutEngine.edgeText(e);
            double lw = LayoutEngine.labelWidth(m, t), lh = LayoutEngine.LABEL_HEIGHT;
            s.append(String.format(Locale.ROOT,
                    "<rect x=\"%s\" y=\"%s\" width=\"%s\" height=\"%s\" rx=\"4\" fill=\"%s\" stroke=\"%s\"/>\n",
                    f(g.lx - lw / 2 + 0.5), f(g.ly - lh / 2 + 0.5), f(lw - 1), f(lh - 1), pal.labelBg, pal.labelBorder));
            s.append(String.format(Locale.ROOT,
                    "<text x=\"%s\" y=\"%s\" text-anchor=\"middle\" dominant-baseline=\"central\" font-family=\"%s\" font-size=\"10\" font-weight=\"700\" fill=\"%s\">%s</text>\n",
                    f(g.lx), f(g.ly), MONO, pal.labelText, esc(t)));
        }
        s.append("</svg>\n");
        return s.toString();
    }

    private static void node(StringBuilder s, NodeLayout l, Palette pal, String emptyLabel) {
        ErNode n = l.node;
        double x = n.getX(), y = n.getY();
        boolean ent = n.getType() == NodeType.ENTITY;
        s.append(String.format(Locale.ROOT, "<g transform=\"translate(%s %s)\">\n", f(x), f(y)));
        if (l.classBox) {
            classNode(s, l, pal);
            s.append("</g>\n");
            return;
        }
        if (ent) {
            s.append(String.format(Locale.ROOT,
                    "<rect x=\"1\" y=\"1\" width=\"%s\" height=\"%s\" rx=\"2\" fill=\"%s\" stroke=\"%s\" stroke-width=\"2\"/>\n",
                    f(l.w - 2), f(l.h - 2), pal.entityFill, pal.entityStroke));
            s.append(String.format(Locale.ROOT,
                    "<line x1=\"0\" y1=\"%s\" x2=\"%s\" y2=\"%s\" stroke=\"%s\" stroke-width=\"2\"/>\n",
                    f(l.dividerY), f(l.w), f(l.dividerY), pal.entityStroke));
            text(s, l.titleX, l.titleCy, n.getName(), FontRole.ENTITY_TITLE, pal.entityTitle, "start");
            if (l.empty) {
                text(s, l.emptyCx, l.emptyCy, emptyLabel, FontRole.ENTITY_EMPTY, pal.entityEmpty, "middle");
            }
        } else {
            double i = LayoutEngine.HEX_INSET;
            s.append(String.format(Locale.ROOT,
                    "<polygon points=\"%s,0 %s,0 %s,%s %s,%s %s,%s 0,%s\" fill=\"%s\" stroke=\"%s\" stroke-width=\"2\" stroke-linejoin=\"round\"/>\n",
                    f(i), f(l.w - i), f(l.w), f(l.h / 2), f(l.w - i), f(l.h), f(i), f(l.h), f(l.h / 2),
                    pal.relFill, pal.relStroke));
            s.append(String.format(Locale.ROOT,
                    "<line x1=\"%s\" y1=\"%s\" x2=\"%s\" y2=\"%s\" stroke=\"%s\" stroke-width=\"1\"/>\n",
                    f(l.underlineX1), f(l.underlineY), f(l.underlineX2), f(l.underlineY), pal.relUnderline));
            text(s, l.titleX, l.titleCy, n.getName(), FontRole.REL_TITLE, pal.relTitle, "start");
        }
        for (int k = 0; k < n.getAttributes().size(); k++) {
            ErAttribute a = n.getAttributes().get(k);
            String ic = ent ? pal.entityIcon : pal.relIcon;
            double r = ent ? 4 : 3;
            if (a.isPk()) {
                s.append(String.format(Locale.ROOT, "<circle cx=\"%s\" cy=\"%s\" r=\"%s\" fill=\"%s\"/>\n",
                        f(l.rowIconCx[k]), f(l.rowCy[k]), f(r + 1), ic));
            } else {
                s.append(String.format(Locale.ROOT,
                        "<circle cx=\"%s\" cy=\"%s\" r=\"%s\" fill=\"none\" stroke=\"%s\" stroke-width=\"2\"/>\n",
                        f(l.rowIconCx[k]), f(l.rowCy[k]), f(r), ic));
            }
            text(s, l.rowTextX[k], l.rowCy[k], a.getName(),
                    ent ? FontRole.ENTITY_ATTR : FontRole.REL_ATTR, ent ? pal.entityText : pal.relText, "start");
        }
        s.append("</g>\n");
    }

    private static void classNode(StringBuilder s, NodeLayout l, Palette pal) {
        ErNode n = l.node;
        s.append(String.format(Locale.ROOT,
                "<rect x=\"1\" y=\"1\" width=\"%s\" height=\"%s\" rx=\"2\" fill=\"%s\" stroke=\"%s\" stroke-width=\"2\"/>\n",
                f(l.w - 2), f(l.h - 2), pal.classFill, pal.classStroke));
        for (double dy : new double[]{l.dividerY, l.dividerY2}) {
            s.append(String.format(Locale.ROOT,
                    "<line x1=\"0\" y1=\"%s\" x2=\"%s\" y2=\"%s\" stroke=\"%s\" stroke-width=\"2\"/>\n",
                    f(dy), f(l.w), f(dy), pal.classStroke));
        }
        text(s, l.w / 2, l.titleCy, n.getName(), FontRole.CLASS_TITLE, pal.classTitle, "middle");
        for (int k = 0; k < n.getAttributes().size(); k++) {
            text(s, l.memberX, l.rowCy[k], UmlText.display(n.getAttributes().get(k).getName(), false),
                    FontRole.CLASS_MEMBER, pal.classText, "start");
        }
        for (int k = 0; k < n.getMethods().size(); k++) {
            text(s, l.memberX, l.methodCy[k], UmlText.display(n.getMethods().get(k).getName(), true),
                    FontRole.CLASS_MEMBER, pal.classText, "start");
        }
    }

    /** Rombo / triangolo / freccia ai due estremi del collegamento UML. */
    private static void umlMarkers(StringBuilder s, ErEdge e, LayoutEngine.EdgeGeom g, Palette pal) {
        double len = Math.hypot(g.x2 - g.x1, g.y2 - g.y1);
        if (len < 1) return;
        double ux = (g.x2 - g.x1) / len, uy = (g.y2 - g.y1) / len;
        marker(s, e, UmlShapes.marker(e.getKind(), false, g.x2, g.y2, -ux, -uy), pal);
        marker(s, e, UmlShapes.marker(e.getKind(), true, g.x1, g.y1, ux, uy), pal);
    }

    private static void marker(StringBuilder s, ErEdge e, double[][] pts, Palette pal) {
        if (pts == null) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pts[0].length; i++) sb.append(i == 0 ? "" : " ").append(f(pts[0][i])).append(',').append(f(pts[1][i]));
        boolean closed = UmlShapes.closed(e.getKind());
        String fill = closed ? (UmlShapes.solid(e.getKind()) ? pal.edge : pal.labelBg) : "none";
        s.append(String.format(Locale.ROOT,
                "<%s points=\"%s\" fill=\"%s\" stroke=\"%s\" stroke-width=\"2\" stroke-linejoin=\"round\"/>\n",
                closed ? "polygon" : "polyline", sb, fill, pal.edge));
    }

    private static void text(StringBuilder s, double x, double y, String t, FontRole r, String color, String anchor) {
        s.append(String.format(Locale.ROOT,
                "<text x=\"%s\" y=\"%s\" text-anchor=\"%s\" dominant-baseline=\"central\" font-family=\"%s\" font-size=\"%s\" font-weight=\"%d\"%s fill=\"%s\">%s</text>\n",
                f(x), f(y), anchor, FONT, f(r.size), r.weight, r.italic ? " font-style=\"italic\"" : "", color, esc(t)));
    }

    private static String f(double d) {
        if (d == Math.rint(d)) return Long.toString((long) d);
        return String.format(Locale.ROOT, "%.2f", d);
    }

    private static String esc(String t) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                default: if (c >= 0x20 || c == '\t') b.append(c);
            }
        }
        return b.toString();
    }
}
