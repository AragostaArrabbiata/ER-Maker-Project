package com.ermaker.io;

import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.LinkKind;
import com.ermaker.model.NodeType;
import com.ermaker.model.Project;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Importa un progetto dal formato XML prodotto da {@link XmlExporter}. */
public final class XmlImporter {
    private XmlImporter() {}

    public static Project fromXml(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            Element root = doc.getDocumentElement();
            if (!"erModel".equals(root.getTagName())) {
                throw new IllegalArgumentException("Il file XML non e' un progetto ER-Maker");
            }
            Project p = new Project();
            p.setName(root.getAttribute("name"));
            Set<String> ids = new HashSet<>();
            NodeList all = root.getElementsByTagName("*");
            for (int i = 0; i < all.getLength(); i++) {
                Node nd = all.item(i);
                if (!(nd instanceof Element)) continue;
                Element e = (Element) nd;
                String tag = e.getTagName();
                if (tag.equals("entity") || tag.equals("relationship") || tag.equals("class")) {
                    String id = e.getAttribute("id");
                    if (id.isEmpty() || !ids.add(id)) id = "node_xml_" + i;
                    ErNode n = new ErNode(id, NodeType.fromKey(tag), e.getAttribute("name"),
                            d(e.getAttribute("x")), d(e.getAttribute("y")));
                    n.setWidth(d(e.getAttribute("width")));
                    n.setHeight(d(e.getAttribute("height")));
                    NodeList ch = e.getElementsByTagName("attribute");
                    for (int k = 0; k < ch.getLength(); k++) {
                        Element a = (Element) ch.item(k);
                        String aid = a.getAttribute("id");
                        if (aid.isEmpty()) aid = "attr_xml_" + i + "_" + k;
                        n.getAttributes().add(new ErAttribute(aid, a.getAttribute("name"),
                                Boolean.parseBoolean(a.getAttribute("primaryKey"))));
                    }
                    NodeList ms = e.getElementsByTagName("method");
                    for (int k = 0; k < ms.getLength(); k++) {
                        Element a = (Element) ms.item(k);
                        String aid = a.getAttribute("id");
                        if (aid.isEmpty()) aid = "meth_xml_" + i + "_" + k;
                        n.getMethods().add(new ErAttribute(aid, a.getAttribute("name"), false));
                    }
                    p.getNodes().add(n);
                }
            }
            NodeList conns = root.getElementsByTagName("connection");
            for (int i = 0; i < conns.getLength(); i++) {
                Element c = (Element) conns.item(i);
                String s = c.getAttribute("source"), t = c.getAttribute("target");
                if (p.findNode(s) == null || p.findNode(t) == null || s.equals(t)) continue;
                String id = c.getAttribute("id");
                if (id.isEmpty()) id = "edge_xml_" + i;
                String card = c.getAttribute("cardinality");
                LinkKind kind = LinkKind.fromKey(c.getAttribute("kind"));
                p.getEdges().add(new ErEdge(id, s, t, card.isEmpty() && !kind.isUml() ? "[1,1]" : card, kind));
            }
            return p;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("XML non valido: " + ex.getMessage(), ex);
        }
    }

    private static double d(String s) {
        try {
            return s == null || s.isEmpty() ? 0 : Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
