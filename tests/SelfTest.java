import com.ermaker.core.*;
import com.ermaker.io.*;
import com.ermaker.layout.*;
import com.ermaker.model.*;
import com.ermaker.util.Json;
import java.nio.file.*;
import java.util.*;

public class SelfTest {
    static int fails = 0;
    static void check(boolean ok, String what) { if (!ok) { fails++; System.out.println("FAIL: " + what); } else System.out.println("ok:   " + what); }

    public static void main(String[] a) throws Exception {
        TextMeasurer tm = (t, r) -> t.length() * r.size * 0.55;
        EditorModel m = new EditorModel();
        ErNode e1 = m.addEntity(100, 100);
        ErNode e2 = m.addEntity(400, 100);
        ErNode r1 = m.addRelationship(250, 250);
        m.addAttribute(e1.getId()); m.addAttribute(e1.getId());
        check(e1.getAttributes().get(0).isPk() && !e1.getAttributes().get(1).isPk(), "primo attributo PK, secondo no");
        check(m.addEdge(e1.getId(), r1.getId()) != null, "edge e1-r1");
        check(m.addEdge(r1.getId(), e1.getId()) == null, "edge duplicato rifiutato");
        check(m.addEdge(e1.getId(), e1.getId()) == null, "self edge rifiutato");
        ErEdge ed = m.addEdge(r1.getId(), e2.getId());
        m.setCardinality(ed.getId(), "[0,N]");
        check(m.getProject().getNodes().size() == 3 && m.getProject().getEdges().size() == 2, "3 nodi, 2 edge");

        m.undo(); // annulla cardinalita'
        check(m.getProject().findEdge(ed.getId()).getCardinality().equals("[1,1]"), "undo cardinalita'");
        m.redo();
        check(m.getProject().findEdge(ed.getId()).getCardinality().equals("[0,N]"), "redo cardinalita'");

        m.selectOnly(e1.getId()); m.deleteSelected();
        check(m.getProject().getNodes().size() == 2 && m.getProject().getEdges().size() == 1, "delete rimuove edge collegati");
        m.undo();
        check(m.getProject().getNodes().size() == 3 && m.getProject().getEdges().size() == 2, "undo delete");

        m.selectOnly(e2.getId()); m.copy(); m.paste(10, 10);
        check(m.getProject().getNodes().size() == 4, "paste");
        m.duplicateSelected();
        check(m.getProject().getNodes().size() == 5 && m.singleSelectedNode().getName().endsWith("_copia"), "duplicate");

        // round trip file
        String json = ProjectCodec.toJson(m.getProject());
        Project back = ProjectCodec.fromJson(json);
        check(back.getNodes().size() == 5 && back.getEdges().size() == 2, "round trip JSON conteggi");
        check(ProjectCodec.toJson(back).equals(json), "round trip JSON identico");
        Path tmp = Files.createTempFile("er", ".erm");
        FileIO.writeProject(tmp, m.getProject());
        Project fromFile = FileIO.readProject(tmp);
        check(fromFile.getNodes().get(0).getAttributes().size() == 2, "file read/write");

        // caratteri speciali
        m.getProject().findNode(e2.getId()).setName("Città \"Ünï\" <&> \\ \n tab\t");
        Project p2 = ProjectCodec.fromJson(ProjectCodec.toJson(m.getProject()));
        check(p2.findNode(e2.getId()).getName().equals(m.getProject().findNode(e2.getId()).getName()), "escape/unicode JSON");

        // formato web (stato grezzo)
        String web = "{\"nodes\":[{\"id\":\"n1\",\"type\":\"entity\",\"name\":\"A\",\"x\":1,\"y\":2,\"attributes\":[{\"id\":\"a\",\"name\":\"id\",\"isPK\":true}]}],\"edges\":[{\"id\":\"e\",\"sourceId\":\"n1\",\"targetId\":\"zz\",\"cardinality\":\"[1,1]\"}]}";
        Project pw = ProjectCodec.fromJson(web);
        check(pw.getNodes().size() == 1 && pw.getEdges().isEmpty(), "import formato web, edge orfano scartato");
        try { ProjectCodec.fromJson("{\"foo\":1}"); check(false, "rifiuta json estraneo"); } catch (IllegalArgumentException ex) { check(true, "rifiuta json estraneo"); }
        try { ProjectCodec.fromJson("not json"); check(false, "rifiuta testo"); } catch (IllegalArgumentException ex) { check(true, "rifiuta testo"); }
        try { ProjectCodec.fromJson("[1,2]"); check(false, "rifiuta array"); } catch (IllegalArgumentException ex) { check(true, "rifiuta array"); }

        // layout
        Map<String, NodeLayout> ls = LayoutEngine.layoutAll(m.getProject(), tm, "Nessun attributo");
        NodeLayout l1 = ls.get(e1.getId());
        check(l1.w >= 150 && Math.abs(l1.h - (58 + 2 * 16 + 4)) < 0.01, "entita' 2 attributi: h=94 -> " + l1.h);
        NodeLayout lr = ls.get(r1.getId());
        check(lr.w >= 180 && Math.abs(lr.h - 59) < 0.01, "relazione senza attributi h=59 -> " + lr.h);
        LayoutEngine.EdgeGeom g = LayoutEngine.edge(m.getProject().getEdges().get(0), ls);
        check(g != null && !Double.isNaN(g.lx) && !Double.isNaN(g.ly), "geometria edge");
        // edge fra due relazioni / nodi sovrapposti non devono dare NaN
        Project q = new Project();
        ErNode ra = new ErNode("a", NodeType.RELATIONSHIP, "A", 0, 0), rb = new ErNode("b", NodeType.RELATIONSHIP, "B", 0, 0);
        q.getNodes().add(ra); q.getNodes().add(rb); q.getEdges().add(new ErEdge("x", "a", "b", "[1,1]"));
        Map<String, NodeLayout> lq = LayoutEngine.layoutAll(q, tm, "x");
        LayoutEngine.EdgeGeom gq = LayoutEngine.edge(q.getEdges().get(0), lq);
        check(!Double.isNaN(gq.lx), "edge rel-rel");
        Project q2 = new Project();
        q2.getNodes().add(new ErNode("a", NodeType.ENTITY, "A", 5, 5)); q2.getNodes().add(new ErNode("b", NodeType.ENTITY, "B", 5, 5));
        q2.getEdges().add(new ErEdge("x", "a", "b", "[1,1]"));
        LayoutEngine.EdgeGeom gq2 = LayoutEngine.edge(q2.getEdges().get(0), LayoutEngine.layoutAll(q2, tm, "x"));
        check(!Double.isNaN(gq2.lx) && !Double.isNaN(gq2.ly), "edge fra nodi sovrapposti (no NaN)");

        // export
        String svg = SvgExporter.export(m.getProject(), tm, "Nessun attributo");
        check(svg.startsWith("<?xml") && svg.contains("<polygon") && svg.contains("[0,N]") && svg.contains("&lt;&amp;&gt;"), "SVG contiene polygon, cardinalita', escape");
        String xml = XmlExporter.export(m.getProject());
        check(xml.contains("<erModel") && xml.contains("<connection") && xml.contains("primaryKey=\"true\""), "XML");
        // XML ben formato
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new java.io.ByteArrayInputStream(xml.getBytes("UTF-8")));
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new java.io.ByteArrayInputStream(svg.getBytes("UTF-8")));
        check(true, "XML e SVG ben formati");
        // SVG progetto vuoto
        String empty = SvgExporter.export(new Project(), tm, "x");
        check(empty.contains("<svg"), "SVG progetto vuoto");

        // history limite
        EditorModel h = new EditorModel();
        for (int i = 0; i < 80; i++) h.addEntity(i, i);
        int undone = 0; while (h.canUndo()) { h.undo(); undone++; }
        check(undone == 49, "history max 50 passi (undo=" + undone + ")");
        check(h.getProject().getNodes().size() == 80 - 49, "stato dopo undo massimi");

        // Settings
        Path sf = Files.createTempFile("set", ".properties");
        com.ermaker.service.Settings s = new com.ermaker.service.Settings(sf);
        s.setDark(true); s.setLanguage("en"); s.setAutosaveMinutes(7); s.setAutosaveEnabled(false); s.addRecent(tmp); s.save();
        com.ermaker.service.Settings s2 = new com.ermaker.service.Settings(sf); s2.load();
        check(s2.isDark() && s2.getLanguage().equals("en") && s2.getAutosaveMinutes() == 5 && !s2.isAutosaveEnabled() && s2.getRecent().size() == 1, "settings round trip (7 -> 5 normalizzato)");

        System.out.println(fails == 0 ? "\nTUTTO OK" : "\nERRORI: " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }
}
