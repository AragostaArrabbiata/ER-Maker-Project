import com.ermaker.core.*;
import com.ermaker.io.*;
import com.ermaker.layout.*;
import com.ermaker.model.*;
import java.util.*;

/** Test della parte UML (classi, variabili/metodi, collegamenti): logica pura, senza JavaFX. */
public class UmlTest {
    static int fails = 0;
    static void check(boolean ok, String what) { if (!ok) { fails++; System.out.println("FAIL: " + what); } else System.out.println("ok:   " + what); }

    static boolean onBorder(double px, double py, NodeLayout l) {
        double x0 = l.node.getX(), y0 = l.node.getY(), x1 = x0 + l.w, y1 = y0 + l.h, eps = 0.5;
        boolean inside = px >= x0 - eps && px <= x1 + eps && py >= y0 - eps && py <= y1 + eps;
        boolean edge = Math.abs(px - x0) < eps || Math.abs(px - x1) < eps || Math.abs(py - y0) < eps || Math.abs(py - y1) < eps;
        return inside && edge;
    }

    public static void main(String[] a) throws Exception {
        TextMeasurer tm = (t, r) -> t.length() * r.size * 0.55;
        EditorModel m = new EditorModel();
        ErNode c1 = m.addClass(100, 100);
        ErNode c2 = m.addClass(400, 120);
        ErNode ent = m.addEntity(50, 300);
        check(c1.getType() == NodeType.CLASS && c1.getName().equals("Classe_1") && c2.getName().equals("Classe_2"), "classi con nome progressivo");

        m.addAttribute(c1.getId()); m.addAttribute(c1.getId());
        m.addMethod(c1.getId());
        check(c1.getAttributes().size() == 2 && c1.getMethods().size() == 1, "2 variabili e 1 metodo");
        check(!c1.getAttributes().get(0).isPk(), "le variabili di classe non sono PK");
        check(m.addMethod(ent.getId()) == null, "metodi solo sulle classi");

        String f0 = c1.getAttributes().get(0).getId(), mt = c1.getMethods().get(0).getId();
        m.renameAttribute(c1.getId(), f0, "height : double");
        m.renameAttribute(c1.getId(), mt, "getType()");
        check(c1.getAttributes().get(0).getName().equals("height : double") && c1.getMethods().get(0).getName().equals("getType()"), "rinomina variabile e metodo");
        check(UmlText.display("height : double", false).equals("- height : double"), "segno - automatico sulle variabili");
        check(UmlText.display("getType()", true).equals("+ getType()"), "segno + automatico sui metodi");
        check(UmlText.display("# id : int", false).equals("# id : int") && UmlText.display("+x", false).equals("+ x"), "segno scritto a mano rispettato");

        // collegamenti
        check(m.addEdge(c1.getId(), ent.getId()) == null && m.addEdge(ent.getId(), c2.getId()) == null, "classe-entita' rifiutato");
        m.setUmlKind(LinkKind.INHERITANCE);
        ErEdge e = m.addEdge(c1.getId(), c2.getId());
        check(e != null && e.getKind() == LinkKind.INHERITANCE && e.getCardinality().isEmpty(), "collegamento UML di ereditarieta'");
        check(m.addEdge(c2.getId(), c1.getId()) == null, "duplicato UML rifiutato");
        m.setEdgeKind(e.getId(), LinkKind.COMPOSITION);
        m.setCardinality(e.getId(), "1..*");
        check(e.getKind() == LinkKind.COMPOSITION && e.getCardinality().equals("1..*"), "cambio tipo ed etichetta");
        m.reverseEdge(e.getId());
        check(e.getSourceId().equals(c2.getId()) && e.getTargetId().equals(c1.getId()), "inverti direzione");
        m.undo(); m.undo(); m.undo();
        check(m.getProject().findEdge(e.getId()).getKind() == LinkKind.INHERITANCE && m.getProject().findEdge(e.getId()).getSourceId().equals(c1.getId()), "undo di inverti/etichetta/tipo");
        m.redo(); m.redo(); m.redo();
        check(m.getProject().findEdge(e.getId()).getKind() == LinkKind.COMPOSITION, "redo");

        // layout classe
        Map<String, NodeLayout> ls = LayoutEngine.layoutAll(m.getProject(), tm, "x");
        NodeLayout l1 = ls.get(c1.getId()), l2 = ls.get(c2.getId());
        check(l1.classBox && l1.w >= 150, "layout classe: larghezza minima");
        double expH = 32 + (12 + 2 * 18) + (12 + 18);
        check(Math.abs(l1.h - expH) < 0.01, "layout classe 2 variabili + 1 metodo: h=" + expH + " -> " + l1.h);
        check(l1.dividerY < l1.rowCy[0] && l1.rowCy[1] < l1.dividerY2 && l1.dividerY2 < l1.methodCy[0] && l1.methodCy[0] < l1.h, "righe fra le linee di divisione");
        double expEmpty = 32 + 24 + 24;
        check(Math.abs(l2.h - expEmpty) < 0.01, "classe vuota: h=" + expEmpty + " -> " + l2.h);
        LayoutEngine.EdgeGeom g = LayoutEngine.edge(e, ls);
        check(g != null && !Double.isNaN(g.x1) && !Double.isNaN(g.lx), "geometria collegamento UML");
        // dopo i redo il collegamento e' invertito: parte da c2 e arriva su c1; gli estremi stanno sul bordo delle classi
        NodeLayout ls1 = ls.get(e.getSourceId()), lt1 = ls.get(e.getTargetId());
        check(onBorder(g.x1, g.y1, ls1) && onBorder(g.x2, g.y2, lt1), "estremi UML sul bordo delle classi");
        check(LayoutEngine.edgeText(e).equals("1..*") && LayoutEngine.edgeText(new ErEdge("z", "a", "b", "", LinkKind.ASSOCIATION)).equals("..."), "testo etichetta UML");
        // classi sovrapposte: niente NaN
        Project q = new Project();
        q.getNodes().add(new ErNode("a", NodeType.CLASS, "A", 5, 5)); q.getNodes().add(new ErNode("b", NodeType.CLASS, "B", 5, 5));
        q.getEdges().add(new ErEdge("x", "a", "b", "", LinkKind.DEPENDENCY));
        LayoutEngine.EdgeGeom gq = LayoutEngine.edge(q.getEdges().get(0), LayoutEngine.layoutAll(q, tm, "x"));
        check(!Double.isNaN(gq.x1) && !Double.isNaN(gq.y2) && !Double.isNaN(gq.lx), "classi sovrapposte senza NaN");

        // forme dei simboli
        double[][] tri = UmlShapes.marker(LinkKind.INHERITANCE, false, 100, 50, -1, 0);
        check(tri != null && tri[0].length == 3 && Math.abs(tri[0][1] - (100 - UmlShapes.TRI_LEN)) < 0.001, "triangolo di ereditarieta' sul target");
        check(UmlShapes.marker(LinkKind.INHERITANCE, true, 0, 0, 1, 0) == null, "ereditarieta': niente simbolo sul source");
        double[][] dia = UmlShapes.marker(LinkKind.COMPOSITION, true, 0, 0, 1, 0);
        check(dia != null && dia[0].length == 4 && UmlShapes.solid(LinkKind.COMPOSITION) && !UmlShapes.solid(LinkKind.AGGREGATION), "rombo sul source (pieno solo composizione)");
        check(UmlShapes.marker(LinkKind.ASSOCIATION, false, 0, 0, 1, 0) == null && !UmlShapes.closed(LinkKind.DEPENDENCY), "associazione senza simboli, dipendenza a freccia aperta");

        // JSON round trip
        String json = ProjectCodec.toJson(m.getProject());
        Project back = ProjectCodec.fromJson(json);
        ErNode b1 = back.findNode(c1.getId());
        check(b1.getType() == NodeType.CLASS && b1.getAttributes().size() == 2 && b1.getMethods().size() == 1
                && b1.getMethods().get(0).getName().equals("getType()"), "JSON: classe con variabili e metodi");
        ErEdge be = back.findEdge(e.getId());
        check(be.getKind() == LinkKind.COMPOSITION && be.getCardinality().equals("1..*") && be.getSourceId().equals(c2.getId()) && be.getTargetId().equals(c1.getId()), "JSON: collegamento UML (partenza/arrivo)");
        check(back.getClassCounter() == 3 && ProjectCodec.toJson(back).equals(json), "JSON: contatore classi e round trip identico");
        // file vecchio (senza UML) resta valido
        Project old = ProjectCodec.fromJson("{\"nodes\":[{\"id\":\"n1\",\"type\":\"entity\",\"name\":\"A\",\"x\":1,\"y\":2}],\"edges\":[]}");
        check(old.getNodes().size() == 1 && old.getClassCounter() == 1 && old.getNodes().get(0).getMethods().isEmpty(), "file senza UML ancora leggibili");

        // XML round trip
        String xml = XmlExporter.export(m.getProject());
        check(xml.contains("<class ") && xml.contains("<method ") && xml.contains("kind=\"composition\""), "XML contiene class/method/kind");
        Project xb = XmlImporter.fromXml(xml);
        check(xb.findNode(c1.getId()).getType() == NodeType.CLASS && xb.findNode(c1.getId()).getMethods().size() == 1
                && xb.findEdge(e.getId()).getKind() == LinkKind.COMPOSITION, "XML round trip UML");

        // SVG
        m.setCardinality(e.getId(), "1..*");
        String svg = SvgExporter.export(m.getProject(), tm, "Nessun attributo");
        check(svg.contains("#fef9c3") && svg.contains("- height : double") && svg.contains("+ getType()") && svg.contains("1..*"), "SVG: classe gialla, segni - e +, etichetta");
        check(svg.contains("<polygon points=") , "SVG: rombo/triangolo");
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new java.io.ByteArrayInputStream(svg.getBytes("UTF-8")));
        check(true, "SVG UML ben formato");
        // tratteggio per realizzazione/dipendenza
        m.setEdgeKind(e.getId(), LinkKind.DEPENDENCY);
        String svg2 = SvgExporter.export(m.getProject(), tm, "x");
        check(svg2.contains("stroke-dasharray") && svg2.contains("<polyline"), "SVG: dipendenza tratteggiata con freccia aperta");

        // copia/duplica/elimina
        m.selectOnly(c1.getId()); m.duplicateSelected();
        ErNode dup = m.singleSelectedNode();
        check(dup.getMethods().size() == 1 && !dup.getMethods().get(0).getId().equals(mt) && dup.getName().endsWith("_copia"), "duplica classe: metodi copiati con id nuovi");
        m.removeAttribute(dup.getId(), dup.getMethods().get(0).getId());
        check(dup.getMethods().isEmpty() && c1.getMethods().size() == 1, "elimina metodo");
        m.selectOnly(c1.getId()); m.deleteSelected();
        check(m.getProject().getEdges().isEmpty(), "eliminare una classe elimina i suoi collegamenti");
        m.clearAll();
        check(m.getProject().getClassCounter() == 1, "svuota: contatore classi azzerato");

        System.out.println(fails == 0 ? "\nTUTTO OK (UML)" : "\nERRORI: " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }
}
