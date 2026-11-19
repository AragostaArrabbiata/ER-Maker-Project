package com.ermaker.io;

import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.Project;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;

/** Esporta il modello ER in XML (interscambio dati). */
public final class XmlExporter {
    private XmlExporter() {}

    public static String export(Project p) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            Document doc = f.newDocumentBuilder().newDocument();
            Element root = doc.createElement("erModel");
            root.setAttribute("name", p.getName());
            root.setAttribute("format", ProjectCodec.FORMAT);
            root.setAttribute("version", String.valueOf(ProjectCodec.VERSION));
            doc.appendChild(root);

            Element nodes = doc.createElement("elements");
            root.appendChild(nodes);
            for (ErNode n : p.getNodes()) {
                Element e = doc.createElement(n.getType().key());
                e.setAttribute("id", n.getId());
                e.setAttribute("name", n.getName());
                e.setAttribute("x", num(n.getX()));
                e.setAttribute("y", num(n.getY()));
                if (n.getWidth() > 0) e.setAttribute("width", num(n.getWidth()));
                if (n.getHeight() > 0) e.setAttribute("height", num(n.getHeight()));
                for (ErAttribute a : n.getAttributes()) {
                    Element ae = doc.createElement("attribute");
                    ae.setAttribute("id", a.getId());
                    ae.setAttribute("name", a.getName());
                    ae.setAttribute("primaryKey", String.valueOf(a.isPk()));
                    e.appendChild(ae);
                }
                for (ErAttribute a : n.getMethods()) {
                    Element me = doc.createElement("method");
                    me.setAttribute("id", a.getId());
                    me.setAttribute("name", a.getName());
                    e.appendChild(me);
                }
                nodes.appendChild(e);
            }

            Element conns = doc.createElement("connections");
            root.appendChild(conns);
            for (ErEdge ed : p.getEdges()) {
                Element c = doc.createElement("connection");
                c.setAttribute("id", ed.getId());
                c.setAttribute("source", ed.getSourceId());
                c.setAttribute("target", ed.getTargetId());
                c.setAttribute("cardinality", ed.getCardinality());
                if (ed.isUml()) c.setAttribute("kind", ed.getKind().key());
                conns.appendChild(c);
            }

            TransformerFactory tf = TransformerFactory.newInstance();
            tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            Transformer t = tf.newTransformer();
            t.setOutputProperty(OutputKeys.INDENT, "yes");
            t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            StringWriter w = new StringWriter();
            t.transform(new DOMSource(doc), new StreamResult(w));
            return w.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Errore durante l'esportazione XML: " + ex.getMessage(), ex);
        }
    }

    private static String num(double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : Double.toString(d);
    }
}
