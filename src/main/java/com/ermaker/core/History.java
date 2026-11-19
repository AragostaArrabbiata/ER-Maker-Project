package com.ermaker.core;

import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.Project;

import java.util.ArrayList;
import java.util.List;

/** Cronologia annulla/ripeti basata su istantanee del progetto (max 50 passi, come l'originale). */
final class History {
    static final int MAX = 50;

    static final class Snapshot {
        final List<ErNode> nodes = new ArrayList<>();
        final List<ErEdge> edges = new ArrayList<>();
        final int entityCounter;
        final int relationCounter;
        final int classCounter;

        Snapshot(Project p) {
            for (ErNode n : p.getNodes()) nodes.add(n.copy());
            for (ErEdge e : p.getEdges()) edges.add(e.copy());
            entityCounter = p.getEntityCounter();
            relationCounter = p.getRelationCounter();
            classCounter = p.getClassCounter();
        }

        void restoreInto(Project p) {
            p.getNodes().clear();
            p.getEdges().clear();
            for (ErNode n : nodes) p.getNodes().add(n.copy());
            for (ErEdge e : edges) p.getEdges().add(e.copy());
            p.setEntityCounter(entityCounter);
            p.setRelationCounter(relationCounter);
            p.setClassCounter(classCounter);
        }
    }

    private final List<Snapshot> stack = new ArrayList<>();
    private int index = -1;

    void clear() { stack.clear(); index = -1; }

    void push(Snapshot s) {
        while (stack.size() > index + 1) stack.remove(stack.size() - 1);
        stack.add(s);
        if (stack.size() > MAX) stack.remove(0);
        index = stack.size() - 1;
    }

    boolean canUndo() { return index > 0; }
    boolean canRedo() { return index >= 0 && index < stack.size() - 1; }

    Snapshot undo() { return canUndo() ? stack.get(--index) : null; }
    Snapshot redo() { return canRedo() ? stack.get(++index) : null; }
}
