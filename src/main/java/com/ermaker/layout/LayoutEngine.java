package com.ermaker.layout;

import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.NodeType;
import com.ermaker.model.Project;
import com.ermaker.model.UmlText;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Calcola dimensioni e posizioni interne degli elementi replicando le misure CSS
 * (Tailwind) della pagina web originale.
 */
public final class LayoutEngine {
    private LayoutEngine() {}

    public static final double HEX_INSET = 28;
    public static final double LABEL_HEIGHT = 21;

    public static Map<String, NodeLayout> layoutAll(Project p, TextMeasurer m, String emptyLabel) {
        Map<String, NodeLayout> map = new LinkedHashMap<>();
        for (ErNode n : p.getNodes()) map.put(n.getId(), layout(n, m, emptyLabel));
        return map;
    }

    public static NodeLayout layout(ErNode n, TextMeasurer m, String emptyLabel) {
        switch (n.getType()) {
            case ENTITY: return entity(n, m, emptyLabel);
            case CLASS: return umlClass(n, m);
            default: return relationship(n, m);
        }
    }

    // ------------------------------------------------------------- entita'
    private static NodeLayout entity(ErNode n, TextMeasurer m, String emptyLabel) {
        NodeLayout l = new NodeLayout(n);
        List<ErAttribute> attrs = n.getAttributes();
        int cnt = attrs.size();

        double contentW = 12 + m.width(n.getName(), FontRole.ENTITY_TITLE) + 12;
        for (ErAttribute a : attrs) {
            contentW = Math.max(contentW, 12 + 10 + 8 + m.width(a.getName(), FontRole.ENTITY_ATTR) + 12);
        }
        if (cnt == 0) {
            contentW = Math.max(contentW, 12 + m.width(emptyLabel, FontRole.ENTITY_EMPTY) + 12);
        }
        l.w = Math.max(Math.max(150, n.getWidth()), 4 + contentW);

        double rowsH = cnt > 0 ? cnt * 16 + (cnt - 1) * 4 : 16.5;
        l.h = Math.max(n.getHeight(), 58 + rowsH);

        l.titleX = 14;
        l.titleCy = 20;
        l.dividerY = 39;
        l.empty = cnt == 0;
        l.emptyCx = l.w / 2;
        l.emptyCy = 48 + 8.25;
        l.rowIconCx = new double[cnt];
        l.rowTextX = new double[cnt];
        l.rowCy = new double[cnt];
        for (int i = 0; i < cnt; i++) {
            l.rowIconCx[i] = 19;
            l.rowTextX[i] = 32;
            l.rowCy[i] = 48 + i * 20 + 8;
        }
        return l;
    }

    // -------------------------------------------------------- classe UML
    public static final double CLASS_TITLE_H = 32;
    public static final double CLASS_ROW_H = 18;
    public static final double CLASS_PAD = 6;
    public static final double CLASS_EMPTY_H = 24;

    private static NodeLayout umlClass(ErNode n, TextMeasurer m) {
        NodeLayout l = new NodeLayout(n);
        l.classBox = true;
        List<ErAttribute> fields = n.getAttributes();
        List<ErAttribute> methods = n.getMethods();

        double tw = m.width(n.getName(), FontRole.CLASS_TITLE);
        double contentW = 12 + tw + 12;
        for (ErAttribute a : fields) {
            contentW = Math.max(contentW, 12 + m.width(UmlText.display(a.getName(), false), FontRole.CLASS_MEMBER) + 12);
        }
        for (ErAttribute a : methods) {
            contentW = Math.max(contentW, 12 + m.width(UmlText.display(a.getName(), true), FontRole.CLASS_MEMBER) + 12);
        }
        l.w = Math.max(Math.max(150, n.getWidth()), 4 + contentW);

        double fieldsH = fields.isEmpty() ? CLASS_EMPTY_H : 2 * CLASS_PAD + fields.size() * CLASS_ROW_H;
        double methodsH = methods.isEmpty() ? CLASS_EMPTY_H : 2 * CLASS_PAD + methods.size() * CLASS_ROW_H;
        l.h = Math.max(n.getHeight(), CLASS_TITLE_H + fieldsH + methodsH);

        l.titleX = (l.w - tw) / 2;
        l.titleCy = CLASS_TITLE_H / 2;
        l.dividerY = CLASS_TITLE_H;
        l.dividerY2 = CLASS_TITLE_H + fieldsH;
        l.memberX = 12;
        l.rowIconCx = new double[fields.size()];
        l.rowTextX = new double[fields.size()];
        l.rowCy = new double[fields.size()];
        for (int i = 0; i < fields.size(); i++) {
            l.rowTextX[i] = l.memberX;
            l.rowCy[i] = CLASS_TITLE_H + CLASS_PAD + i * CLASS_ROW_H + CLASS_ROW_H / 2;
        }
        l.methodCy = new double[methods.size()];
        for (int i = 0; i < methods.size(); i++) {
            l.methodCy[i] = l.dividerY2 + CLASS_PAD + i * CLASS_ROW_H + CLASS_ROW_H / 2;
        }
        return l;
    }

    // ----------------------------------------------------------- relazione
    private static NodeLayout relationship(ErNode n, TextMeasurer m) {
        NodeLayout l = new NodeLayout(n);
        List<ErAttribute> attrs = n.getAttributes();
        int cnt = attrs.size();

        double titleBoxW = m.width(n.getName(), FontRole.REL_TITLE) + 16;
        double[] rowW = new double[cnt];
        double inner = titleBoxW;
        for (int i = 0; i < cnt; i++) {
            rowW[i] = 14 + m.width(attrs.get(i).getName(), FontRole.REL_ATTR);
            inner = Math.max(inner, rowW[i]);
        }
        l.w = Math.max(Math.max(180, n.getWidth()), 80 + inner);

        double rowsH = cnt > 0 ? cnt * 16.5 + (cnt - 1) * 4 : 0;
        double contentH = 32 + 19 + 8 + rowsH;
        l.h = Math.max(n.getHeight(), contentH);
        double offY = (l.h - contentH) / 2;

        double x0 = (l.w - titleBoxW) / 2;
        l.titleX = x0 + 8;
        l.titleCy = offY + 16 + 8;
        l.underlineX1 = x0;
        l.underlineX2 = x0 + titleBoxW;
        l.underlineY = offY + 34.5;

        l.rowIconCx = new double[cnt];
        l.rowTextX = new double[cnt];
        l.rowCy = new double[cnt];
        double top = offY + 16 + 19 + 8;
        for (int i = 0; i < cnt; i++) {
            double left = (l.w - rowW[i]) / 2;
            l.rowIconCx[i] = left + 4;
            l.rowTextX[i] = left + 14;
            l.rowCy[i] = top + i * 20.5 + 8.25;
        }
        return l;
    }

    // ------------------------------------------------------------ collegamenti
    /** Punti del segmento (centro-centro) e posizione dell'etichetta di cardinalita'. */
    public static final class EdgeGeom {
        public final double x1, y1, x2, y2, lx, ly;

        EdgeGeom(double x1, double y1, double x2, double y2, double lx, double ly) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2; this.lx = lx; this.ly = ly;
        }
    }

    /** Porta fedele di edgeGeom() dell'originale. */
    public static EdgeGeom edge(ErEdge e, Map<String, NodeLayout> layouts) {
        NodeLayout s = layouts.get(e.getSourceId());
        NodeLayout t = layouts.get(e.getTargetId());
        if (s == null || t == null) return null;
        double c1x = s.centerX(), c1y = s.centerY(), c2x = t.centerX(), c2y = t.centerY();
        double lx = (c1x + c2x) / 2, ly = (c1y + c2y) / 2;

        if (e.getKind().isUml()) {
            // collegamento UML: la linea va da bordo a bordo (frecce e rombi stanno sul bordo della classe)
            double dx = c2x - c1x, dy = c2y - c1y;
            double len = Math.hypot(dx, dy);
            double ux = len == 0 ? 1 : dx / len, uy = len == 0 ? 0 : dy / len;
            double d1 = clip(s.w / 2, s.h / 2, ux, uy), d2 = clip(t.w / 2, t.h / 2, ux, uy);
            if (d1 + d2 >= len) { d1 = 0; d2 = 0; }   // classi sovrapposte: da centro a centro
            double ax = c1x + ux * d1, ay = c1y + uy * d1, bx = c2x - ux * d2, by = c2y - uy * d2;
            return new EdgeGeom(ax, ay, bx, by, (ax + bx) / 2, (ay + by) / 2);
        }

        NodeLayout ent = s.node.getType() == NodeType.ENTITY ? s : (t.node.getType() == NodeType.ENTITY ? t : null);
        if (ent != null) {
            boolean isSrc = ent == s;
            double cex = isSrc ? c1x : c2x, cey = isSrc ? c1y : c2y;
            double cox = isSrc ? c2x : c1x, coy = isSrc ? c2y : c1y;
            double len = Math.hypot(cox - cex, coy - cey);
            if (len == 0) len = 1;
            double ux = (cox - cex) / len, uy = (coy - cey) / len;
            double bx = ux != 0 ? (ent.w / 2) / Math.abs(ux) : Double.POSITIVE_INFINITY;
            double by = uy != 0 ? (ent.h / 2) / Math.abs(uy) : Double.POSITIVE_INFINITY;
            double bd = Math.min(bx, by);
            double d = Math.min(bd + 28, len / 2);
            lx = cex + ux * d;
            ly = cey + uy * d;
        }
        return new EdgeGeom(c1x, c1y, c2x, c2y, lx, ly);
    }

    /** Distanza dal centro al bordo di un rettangolo (semi-lati hw, hh) nella direzione (ux, uy). */
    private static double clip(double hw, double hh, double ux, double uy) {
        double bx = ux != 0 ? hw / Math.abs(ux) : Double.POSITIVE_INFINITY;
        double by = uy != 0 ? hh / Math.abs(uy) : Double.POSITIVE_INFINITY;
        return Math.min(bx, by);
    }

    public static String edgeText(ErEdge e) {
        String c = e.getCardinality();
        if (e.getKind().isUml()) return c == null || c.isEmpty() ? "..." : c;
        return c == null || c.isEmpty() ? "[ ? ]" : c;
    }

    public static double labelWidth(TextMeasurer m, String text) {
        return m.width(text, FontRole.EDGE_LABEL) + 18;   // px-2 (16) + bordo (2)
    }

    // ------------------------------------------------------------- limiti
    /** {x0, y0, x1, y1} del diagramma con margine; null se vuoto. */
    public static double[] bounds(Project p, Map<String, NodeLayout> layouts, double pad) {
        if (p.getNodes().isEmpty()) return null;
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (NodeLayout l : layouts.values()) {
            x0 = Math.min(x0, l.node.getX());
            y0 = Math.min(y0, l.node.getY());
            x1 = Math.max(x1, l.node.getX() + l.w);
            y1 = Math.max(y1, l.node.getY() + l.h);
        }
        return new double[]{x0 - pad, y0 - pad, x1 + pad, y1 + pad};
    }
}
