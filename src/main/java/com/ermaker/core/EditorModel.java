package com.ermaker.core;

import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.LinkKind;
import com.ermaker.model.NodeType;
import com.ermaker.model.Project;
import com.ermaker.util.Ids;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Stato e operazioni dell'editor (nessuna dipendenza da JavaFX, quindi testabile).
 * Ogni operazione che modifica il diagramma registra un passo di cronologia.
 */
public final class EditorModel {
    private Project project = new Project();
    private Path file;
    private boolean dirty;
    private final Set<String> selection = new LinkedHashSet<>();
    private boolean connectMode;
    private String connectSourceId;
    private LinkKind umlKind = LinkKind.ASSOCIATION;
    private final List<ErNode> clipboard = new ArrayList<>();
    private final History history = new History();
    private final List<Runnable> listeners = new ArrayList<>();
    private Naming naming = Naming.DEFAULT;

    public EditorModel() {
        history.push(new History.Snapshot(project));
    }

    // ------------------------------------------------------------ osservatori
    public void addListener(Runnable r) { listeners.add(r); }

    private void fire() {
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    public void setNaming(Naming n) { this.naming = n == null ? Naming.DEFAULT : n; }

    // ---------------------------------------------------------------- stato
    public Project getProject() { return project; }
    public Path getFile() { return file; }
    public boolean isDirty() { return dirty; }
    public Set<String> getSelection() { return selection; }
    public boolean isConnectMode() { return connectMode; }
    public String getConnectSourceId() { return connectSourceId; }
    /** Tipo di collegamento UML usato quando si collegano due classi. */
    public LinkKind getUmlKind() { return umlKind; }
    public void setUmlKind(LinkKind k) { umlKind = k == null || !k.isUml() ? LinkKind.ASSOCIATION : k; fire(); }
    public boolean canUndo() { return history.canUndo(); }
    public boolean canRedo() { return history.canRedo(); }
    public boolean hasClipboard() { return !clipboard.isEmpty(); }

    public String singleSelectedId() {
        return selection.size() == 1 ? selection.iterator().next() : null;
    }

    public ErNode singleSelectedNode() {
        String id = singleSelectedId();
        return id == null ? null : project.findNode(id);
    }

    public List<ErNode> selectedNodes() {
        List<ErNode> r = new ArrayList<>();
        for (ErNode n : project.getNodes()) if (selection.contains(n.getId())) r.add(n);
        return r;
    }

    /** Sostituisce il progetto (nuovo/apri/ripristino) e azzera la cronologia. */
    public void load(Project p, Path file, boolean dirty) {
        this.project = p;
        this.file = file;
        this.dirty = dirty;
        selection.clear();
        connectMode = false;
        connectSourceId = null;
        history.clear();
        history.push(new History.Snapshot(project));
        fire();
    }

    public void newProject() { load(new Project(), null, false); }

    public void setFile(Path f) { this.file = f; fire(); }

    public void markClean() { dirty = false; fire(); }

    private void commit() {
        history.push(new History.Snapshot(project));
        dirty = true;
        fire();
    }

    /** Registra lo stato attuale (dopo modifiche "live" come il trascinamento o la digitazione). */
    public void commitChange() { commit(); }

    // ------------------------------------------------------- annulla / ripeti
    public void undo() {
        History.Snapshot s = history.undo();
        if (s == null) return;
        s.restoreInto(project);
        dirty = true;
        pruneSelection();
        fire();
    }

    public void redo() {
        History.Snapshot s = history.redo();
        if (s == null) return;
        s.restoreInto(project);
        dirty = true;
        pruneSelection();
        fire();
    }

    private void pruneSelection() {
        selection.removeIf(id -> project.findNode(id) == null);
        if (connectSourceId != null && project.findNode(connectSourceId) == null) connectSourceId = null;
    }

    // ------------------------------------------------------------ selezione
    public void setSelection(Collection<String> ids) {
        selection.clear();
        selection.addAll(ids);
        fire();
    }

    public void selectOnly(String id) {
        selection.clear();
        selection.add(id);
        fire();
    }

    public void toggleSelection(String id) {
        if (!selection.remove(id)) selection.add(id);
        fire();
    }

    public void clearSelection() {
        if (selection.isEmpty()) return;
        selection.clear();
        fire();
    }

    // ------------------------------------------------------------- creazione
    public ErNode addEntity(double x, double y) {
        ErNode n = new ErNode(Ids.next("node"), NodeType.ENTITY, naming.entity(project.getEntityCounter()), x, y);
        project.setEntityCounter(project.getEntityCounter() + 1);
        project.getNodes().add(n);
        selection.clear();
        selection.add(n.getId());
        commit();
        return n;
    }

    public ErNode addRelationship(double x, double y) {
        ErNode n = new ErNode(Ids.next("node"), NodeType.RELATIONSHIP,
                naming.relation(project.getRelationCounter()), x, y);
        project.setRelationCounter(project.getRelationCounter() + 1);
        project.getNodes().add(n);
        selection.clear();
        selection.add(n.getId());
        commit();
        return n;
    }

    public ErNode addClass(double x, double y) {
        ErNode n = new ErNode(Ids.next("node"), NodeType.CLASS, naming.klass(project.getClassCounter()), x, y);
        project.setClassCounter(project.getClassCounter() + 1);
        project.getNodes().add(n);
        selection.clear();
        selection.add(n.getId());
        commit();
        return n;
    }

    // ------------------------------------------------------------ collegamenti
    public void setConnectMode(boolean on) {
        connectMode = on;
        connectSourceId = null;
        fire();
    }

    public boolean hasEdgeBetween(String a, String b) {
        for (ErEdge e : project.getEdges()) {
            if ((e.getSourceId().equals(a) && e.getTargetId().equals(b))
                    || (e.getSourceId().equals(b) && e.getTargetId().equals(a))) return true;
        }
        return false;
    }

    public ErEdge addEdge(String sourceId, String targetId) {
        if (sourceId.equals(targetId) || project.findNode(sourceId) == null || project.findNode(targetId) == null
                || hasEdgeBetween(sourceId, targetId)) return null;
        boolean uml = project.findNode(sourceId).getType() == NodeType.CLASS;
        if (uml != (project.findNode(targetId).getType() == NodeType.CLASS)) return null;   // classi UML solo con classi
        ErEdge e = uml ? new ErEdge(Ids.next("edge"), sourceId, targetId, "", umlKind)
                : new ErEdge(Ids.next("edge"), sourceId, targetId, "[1,1]");
        project.getEdges().add(e);
        commit();
        return e;
    }

    /** Click su un elemento mentre la modalita' "Collega" e' attiva. */
    public void connectClick(String nodeId) {
        if (connectSourceId == null) {
            connectSourceId = nodeId;
            fire();
        } else if (connectSourceId.equals(nodeId)) {
            connectSourceId = null;
            fire();
        } else {
            String src = connectSourceId;
            connectSourceId = null;
            connectMode = false;   // come l'originale: dopo il collegamento la modalita' si disattiva
            if (addEdge(src, nodeId) == null) fire();
        }
    }

    public void setCardinality(String edgeId, String card) {
        ErEdge e = project.findEdge(edgeId);
        if (e == null) return;
        e.setCardinality(card);
        commit();
    }

    public void setEdgeKind(String edgeId, LinkKind kind) {
        ErEdge e = project.findEdge(edgeId);
        if (e == null || !e.isUml() || kind == null || !kind.isUml() || e.getKind() == kind) return;
        e.setKind(kind);
        commit();
    }

    /** Scambia partenza e arrivo di un collegamento (utile per frecce e rombi UML). */
    public void reverseEdge(String edgeId) {
        ErEdge e = project.findEdge(edgeId);
        if (e == null) return;
        e.reverse();
        commit();
    }

    public void deleteEdge(String edgeId) {
        if (project.getEdges().removeIf(e -> e.getId().equals(edgeId))) commit();
    }

    // -------------------------------------------------------------- modifica
    public void deleteSelected() {
        if (selection.isEmpty()) return;
        Set<String> ids = new LinkedHashSet<>(selection);
        project.getNodes().removeIf(n -> ids.contains(n.getId()));
        project.getEdges().removeIf(e -> ids.contains(e.getSourceId()) || ids.contains(e.getTargetId()));
        selection.clear();
        connectSourceId = null;
        commit();
    }

    /** Spostamento "live" (nessun passo di cronologia: usare commitChange() al termine). */
    public void moveSelected(double dx, double dy) {
        for (ErNode n : selectedNodes()) {
            n.setX(n.getX() + dx);
            n.setY(n.getY() + dy);
        }
        fire();
    }

    public void resize(String id, double w, double h) {
        ErNode n = project.findNode(id);
        if (n == null) return;
        n.setWidth(Math.max(100, Math.min(800, w)));
        n.setHeight(Math.max(80, Math.min(600, h)));
        commit();
    }

    public void resetSize(String id) {
        ErNode n = project.findNode(id);
        if (n == null) return;
        n.setWidth(0);
        n.setHeight(0);
        commit();
    }

    public void renameNode(String id, String name, boolean commit) {
        ErNode n = project.findNode(id);
        if (n == null) return;
        n.setName(name);
        if (commit) commit(); else { dirty = true; fire(); }
    }

    public ErAttribute addAttribute(String nodeId) {
        ErNode n = project.findNode(nodeId);
        if (n == null) return null;
        boolean cls = n.getType() == NodeType.CLASS;
        ErAttribute a = new ErAttribute(Ids.next("attr"),
                cls ? naming.field(n.getAttributes().size() + 1) : naming.attribute(n.getAttributes().size() + 1),
                !cls && n.getAttributes().isEmpty());
        n.getAttributes().add(a);
        commit();
        return a;
    }

    /** Aggiunge un metodo a una classe UML. */
    public ErAttribute addMethod(String nodeId) {
        ErNode n = project.findNode(nodeId);
        if (n == null || n.getType() != NodeType.CLASS) return null;
        ErAttribute a = new ErAttribute(Ids.next("meth"), naming.method(n.getMethods().size() + 1), false);
        n.getMethods().add(a);
        commit();
        return a;
    }

    public void renameAttribute(String nodeId, String attrId, String name) {
        ErAttribute a = findAttr(nodeId, attrId);
        if (a == null || a.getName().equals(name)) return;
        a.setName(name);
        commit();
    }

    public void toggleAttributePk(String nodeId, String attrId) {
        ErAttribute a = findAttr(nodeId, attrId);
        if (a == null) return;
        a.setPk(!a.isPk());
        commit();
    }

    public void removeAttribute(String nodeId, String attrId) {
        ErNode n = project.findNode(nodeId);
        if (n == null) return;
        boolean removed = n.getAttributes().removeIf(a -> a.getId().equals(attrId));
        removed |= n.getMethods().removeIf(a -> a.getId().equals(attrId));
        if (removed) commit();
    }

    private ErAttribute findAttr(String nodeId, String attrId) {
        ErNode n = project.findNode(nodeId);
        if (n == null) return null;
        for (ErAttribute a : n.getAttributes()) if (a.getId().equals(attrId)) return a;
        for (ErAttribute a : n.getMethods()) if (a.getId().equals(attrId)) return a;
        return null;
    }

    public void clearAll() {
        project.getNodes().clear();
        project.getEdges().clear();
        project.setEntityCounter(1);
        project.setRelationCounter(1);
        project.setClassCounter(1);
        selection.clear();
        connectSourceId = null;
        commit();
    }

    // ------------------------------------------------------ appunti / duplica
    public void copy() {
        clipboard.clear();
        for (ErNode n : selectedNodes()) clipboard.add(n.copy());
    }

    public void cut() {
        copy();
        deleteSelected();
    }

    /** Incolla gli elementi copiati: l'angolo in alto a sinistra del gruppo va in (x, y). */
    public void paste(double x, double y) {
        if (clipboard.isEmpty()) return;
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        for (ErNode n : clipboard) { minX = Math.min(minX, n.getX()); minY = Math.min(minY, n.getY()); }
        List<String> added = new ArrayList<>();
        for (ErNode n : clipboard) {
            ErNode c = cloneNode(n, x + (n.getX() - minX), y + (n.getY() - minY), false);
            project.getNodes().add(c);
            added.add(c.getId());
        }
        selection.clear();
        selection.addAll(added);
        commit();
    }

    public void duplicateSelected() {
        List<String> added = new ArrayList<>();
        for (ErNode n : selectedNodes()) {
            ErNode c = cloneNode(n, n.getX() + 30, n.getY() + 30, true);
            project.getNodes().add(c);
            added.add(c.getId());
        }
        if (added.isEmpty()) return;
        selection.clear();
        selection.addAll(added);
        commit();
    }

    private ErNode cloneNode(ErNode n, double x, double y, boolean suffix) {
        ErNode c = n.copy();
        c.setId(Ids.next("node"));
        c.setX(x);
        c.setY(y);
        if (suffix) c.setName(n.getName() + naming.copySuffix());
        for (ErAttribute a : c.getAttributes()) a.setId(Ids.next("attr"));
        for (ErAttribute a : c.getMethods()) a.setId(Ids.next("meth"));
        return c;
    }
}
