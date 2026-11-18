import com.ermaker.core.*; import com.ermaker.io.*; import com.ermaker.model.*;
public class XmlTest { public static void main(String[] a){
  EditorModel m=new EditorModel(); ErNode e=m.addEntity(10,20); ErNode r=m.addRelationship(200,40);
  m.addAttribute(e.getId()); m.addAttribute(e.getId()); m.addAttribute(r.getId());
  m.resize(e.getId(),300,200);
  ErEdge ed=m.addEdge(e.getId(),r.getId()); m.setCardinality(ed.getId(),"[1,N]");
  m.getProject().findNode(e.getId()).setName("Città <&> \"x\"");
  String xml=XmlExporter.export(m.getProject());
  Project p=XmlImporter.fromXml(xml);
  boolean ok = p.getNodes().size()==2 && p.getEdges().size()==1 && p.getEdges().get(0).getCardinality().equals("[1,N]")
     && p.findNode(e.getId()).getName().equals("Città <&> \"x\"") && p.findNode(e.getId()).getWidth()==300 && p.findNode(e.getId()).getAttributes().size()==2
     && p.findNode(e.getId()).getAttributes().get(0).isPk();
  System.out.println(ok?"XML round trip OK":"XML round trip FAIL");
  try { XmlImporter.fromXml("<foo/>"); System.out.println("FAIL non-erModel"); } catch(IllegalArgumentException x){ System.out.println("ok rifiuta xml estraneo"); }
  try { XmlImporter.fromXml("<!DOCTYPE x [<!ENTITY a SYSTEM 'file:///etc/passwd'>]><erModel>&a;</erModel>"); System.out.println("FAIL XXE"); } catch(IllegalArgumentException x){ System.out.println("ok XXE bloccato"); }
  System.exit(ok?0:1);
}}
