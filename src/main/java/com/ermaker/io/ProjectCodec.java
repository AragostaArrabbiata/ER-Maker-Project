package com.ermaker.io;

import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.LinkKind;
import com.ermaker.model.NodeType;
import com.ermaker.model.Project;
import com.ermaker.util.Json;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Formato di file del progetto (.erm e .json): JSON UTF-8.
 * I nomi dei campi coincidono con lo stato della versione web, quindi i due formati sono compatibili.
 */
public final class ProjectCodec {
    private ProjectCodec() {}

    public static final String FORMAT = "ER-Maker";
    public static final int VERSION = 1;

    public static String toJson(Project p) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("version", VERSION);
        root.put("name", p.getName());
        root.put("entityCounter", p.getEntityCounter());
        root.put("relationCounter", p.getRelationCounter());
        if (p.getClassCounter() > 1) root.put("classCounter", p.getClassCounter());

        List<Object> nodes = new ArrayList<>();
        for (ErNode n : p.getNodes()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.getId());
            m.put("type", n.getType().key());
            m.put("name", n.getName());
            m.put("x", n.getX());
            m.put("y", n.getY());
            if (n.getWidth() > 0) m.put("width", n.getWidth());
            if (n.getHeight() > 0) m.put("height", n.getHeight());
            List<Object> attrs = new ArrayList<>();
            for (ErAttribute a : n.getAttributes()) {
                Map<String, Object> am = new LinkedHashMap<>();
                am.put("id", a.getId());
                am.put("name", a.getName());
                am.put("isPK", a.isPk());
                attrs.add(am);
            }
            m.put("attributes", attrs);
            if (n.getType() == NodeType.CLASS) {
                List<Object> meths = new ArrayList<>();
                for (ErAttribute a : n.getMethods()) {
                    Map<String, Object> am = new LinkedHashMap<>();
                    am.put("id", a.getId());
                    am.put("name", a.getName());
                    meths.add(am);
                }
                m.put("methods", meths);
            }
            nodes.add(m);
        }
        root.put("nodes", nodes);

        List<Object> edges = new ArrayList<>();
        for (ErEdge e : p.getEdges()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("sourceId", e.getSourceId());
            m.put("targetId", e.getTargetId());
            m.put("cardinality", e.getCardinality());
            if (e.isUml()) m.put("kind", e.getKind().key());
            edges.add(m);
        }
        root.put("edges", edges);
        return Json.write(root, true);
    }

    /** @throws IllegalArgumentException se il contenuto non e' un progetto valido */
    public static Project fromJson(String text) {
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (Json.JsonException ex) {
            throw new IllegalArgumentException("JSON non valido: " + ex.getMessage(), ex);
        }
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("Il file non contiene un progetto ER-Maker");
        Map<String, Object> root = Json.asMap(parsed);
        if (!root.containsKey("nodes") && !root.containsKey("edges")) {
            throw new IllegalArgumentException("Il file non contiene un progetto ER-Maker");
        }
        try {
            return build(root);
        } catch (Json.JsonException ex) {
            throw new IllegalArgumentException("Struttura del progetto non valida: " + ex.getMessage(), ex);
        }
    }

    private static Project build(Map<String, Object> root) {
        Project p = new Project();
        p.setName(Json.str(root, "name", ""));
        p.setEntityCounter((int) Json.num(root, "entityCounter", 1));
        p.setRelationCounter((int) Json.num(root, "relationCounter", 1));
        p.setClassCounter((int) Json.num(root, "classCounter", 1));

        Set<String> ids = new HashSet<>();
        int auto = 0;
        for (Object o : Json.asList(root.get("nodes"))) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = Json.asMap(o);
            String id = Json.str(m, "id", "");
            if (id.isEmpty() || !ids.add(id)) {
                do { id = "node_import_" + (++auto); } while (!ids.add(id));
            }
            ErNode n = new ErNode(id, NodeType.fromKey(Json.str(m, "type", "entity")),
                    Json.str(m, "name", ""), Json.num(m, "x", 0), Json.num(m, "y", 0));
            n.setWidth(Math.max(0, Json.num(m, "width", 0)));
            n.setHeight(Math.max(0, Json.num(m, "height", 0)));
            int ai = 0;
            for (Object ao : Json.asList(m.get("attributes"))) {
                if (!(ao instanceof Map)) continue;
                Map<String, Object> am = Json.asMap(ao);
                String aid = Json.str(am, "id", "attr_" + id + "_" + (ai++));
                n.getAttributes().add(new ErAttribute(aid, Json.str(am, "name", ""), Json.bool(am, "isPK", false)));
            }
            int mi = 0;
            for (Object mo : Json.asList(m.get("methods"))) {
                if (!(mo instanceof Map)) continue;
                Map<String, Object> mm = Json.asMap(mo);
                String mid = Json.str(mm, "id", "meth_" + id + "_" + (mi++));
                n.getMethods().add(new ErAttribute(mid, Json.str(mm, "name", ""), false));
            }
            p.getNodes().add(n);
        }
        Set<String> edgeIds = new HashSet<>();
        int ei = 0;
        for (Object o : Json.asList(root.get("edges"))) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = Json.asMap(o);
            String s = Json.str(m, "sourceId", "");
            String t = Json.str(m, "targetId", "");
            if (p.findNode(s) == null || p.findNode(t) == null || s.equals(t)) continue;
            String id = Json.str(m, "id", "");
            if (id.isEmpty() || !edgeIds.add(id)) {
                do { id = "edge_import_" + (++ei); } while (!edgeIds.add(id));
            }
            LinkKind kind = LinkKind.fromKey(Json.str(m, "kind", "er"));
            p.getEdges().add(new ErEdge(id, s, t, Json.str(m, "cardinality", kind.isUml() ? "" : "[1,1]"), kind));
        }
        return p;
    }
}
