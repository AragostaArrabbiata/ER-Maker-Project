package com.ermaker.ui;

import com.ermaker.core.EditorModel;
import com.ermaker.layout.LayoutEngine;
import com.ermaker.layout.NodeLayout;
import com.ermaker.layout.Palette;
import com.ermaker.model.ErEdge;
import com.ermaker.model.ErNode;
import com.ermaker.model.Project;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Area di lavoro: griglia fissa, pan/zoom, selezione a riquadro, trascinamento, collegamenti.
 * Tutto il diagramma e' disegnato su un unico Canvas (stesso codice dell'esportazione).
 */
public final class EditorCanvas extends Pane {

    public enum Tool { SELECT, PAN }

    /** Eventi verso la finestra principale (menu, popover, pannello). */
    public interface Hooks {
        void closePopups();
        void showObjectMenu(double screenX, double screenY);
        void showCanvasMenu(double screenX, double screenY);
        void showCardinality(String edgeId, double screenX, double screenY);
        void selectionFinished();
        void viewChanged();
    }

    private enum Mode { NONE, PAN, MARQUEE, DRAG }

    private final Canvas canvas = new Canvas();
    private final EditorModel model;
    private final Hooks hooks;
    private final Supplier<String> emptyLabel;

    private boolean dark;
    private double zoom = 1.0, panX, panY;
    private Tool tool = Tool.SELECT;
    private Map<String, NodeLayout> layouts = Map.of();

    private Mode mode = Mode.NONE;
    private MouseButton pressedButton;
    private double pressX, pressY, panStartX, panStartY;
    private boolean moved;
    private double dragLastWx, dragLastWy;
    private double mqX0, mqY0, mqX1, mqY1;
    private double cursorWx, cursorWy;

    public EditorCanvas(EditorModel model, Hooks hooks, Supplier<String> emptyLabel) {
        this.model = model;
        this.hooks = hooks;
        this.emptyLabel = emptyLabel;
        getChildren().add(canvas);
        setMinSize(0, 0);
        widthProperty().addListener((o, a, b) -> { canvas.setWidth(b.doubleValue()); repaint(); });
        heightProperty().addListener((o, a, b) -> { canvas.setHeight(b.doubleValue()); repaint(); });
        model.addListener(this::repaint);

        setOnMousePressed(this::onPressed);
        setOnMouseDragged(this::onDragged);
        setOnMouseMoved(e -> { cursorWx = toWorldX(e.getX()); cursorWy = toWorldY(e.getY()); });
        setOnMouseReleased(this::onReleased);
        setOnScroll(this::onScroll);
        setOnContextMenuRequested(e -> e.consume());
    }

    // ------------------------------------------------------------- vista
    public void setDark(boolean d) { dark = d; repaint(); }
    public double getZoom() { return zoom; }
    public double getCursorWorldX() { return cursorWx; }
    public double getCursorWorldY() { return cursorWy; }

    public void setTool(Tool t) {
        tool = t;
        setCursor(t == Tool.PAN ? Cursor.OPEN_HAND : Cursor.DEFAULT);
    }

    public void zoomIn() { setZoom(zoom + 0.1); }
    public void zoomOut() { setZoom(zoom - 0.1); }

    private void setZoom(double z) {
        zoom = Math.max(0.4, Math.min(2.5, Math.round(z * 100) / 100.0));
        repaint();
        hooks.viewChanged();
    }

    public void resetView() {
        zoom = 1.0;
        panX = 0;
        panY = 0;
        repaint();
        hooks.viewChanged();
    }

    /** Punto del mondo al centro della vista (dove aggiungere nuovi elementi). */
    public double[] viewCenterWorld() {
        return new double[]{(getWidth() / 2 - panX) / zoom, (getHeight() / 2 - panY) / zoom};
    }

    private double toWorldX(double sx) { return (sx - panX) / zoom; }
    private double toWorldY(double sy) { return (sy - panY) / zoom; }

    // ---------------------------------------------------------- disegno
    public void repaint() {
        double w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Project p = model.getProject();
        layouts = LayoutEngine.layoutAll(p, FxTextMeasurer.INSTANCE, emptyLabel.get());
        Palette pal = dark ? Palette.DARK : Palette.LIGHT;

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setTransform(1, 0, 0, 1, 0, 0);
        gc.setEffect(null);
        gc.setFill(Color.web(pal.bg));
        gc.fillRect(0, 0, w, h);

        // griglia fissa (24 px) come .canvas-bg-grid
        gc.setFill(Color.web(pal.gridDot, pal.gridAlpha));
        for (double x = 12; x < w; x += 24) {
            for (double y = 12; y < h; y += 24) gc.fillOval(x - 1, y - 1, 2, 2);
        }

        gc.save();
        gc.translate(panX, panY);
        gc.scale(zoom, zoom);
        DiagramPainter.Options o = new DiagramPainter.Options();
        o.selected = new LinkedHashSet<>(model.getSelection());
        o.sourceId = model.isConnectMode() ? model.getConnectSourceId() : null;
        o.shadows = true;
        o.umlChips = true;
        o.emptyLabel = emptyLabel.get();
        DiagramPainter.paint(gc, p, layouts, pal, FxTextMeasurer.INSTANCE, o);
        gc.restore();

        if (mode == Mode.MARQUEE) {
            double l = Math.min(mqX0, mqX1), t = Math.min(mqY0, mqY1);
            double rw = Math.abs(mqX1 - mqX0), rh = Math.abs(mqY1 - mqY0);
            gc.setFill(Color.web("#3b82f6", 0.15));
            gc.fillRoundRect(l, t, rw, rh, 8, 8);
            gc.setStroke(Color.web("#3b82f6"));
            gc.setLineWidth(2);
            gc.strokeRoundRect(l + 1, t + 1, Math.max(0, rw - 2), Math.max(0, rh - 2), 6, 6);
        }
    }

    /** Geometria calcolata dell'elemento (dopo l'ultimo disegno). */
    public NodeLayout layoutOf(String id) { return layouts.get(id); }

    // ------------------------------------------------------- hit testing
    private String labelAt(double wx, double wy) {
        List<ErEdge> edges = model.getProject().getEdges();
        for (int i = edges.size() - 1; i >= 0; i--) {
            ErEdge e = edges.get(i);
            LayoutEngine.EdgeGeom g = LayoutEngine.edge(e, layouts);
            if (g == null) continue;
            double lw = LayoutEngine.labelWidth(FxTextMeasurer.INSTANCE, LayoutEngine.edgeText(e));
            if (Math.abs(wx - g.lx) <= lw / 2 && Math.abs(wy - g.ly) <= LayoutEngine.LABEL_HEIGHT / 2) return e.getId();
        }
        return null;
    }

    private String nodeAt(double wx, double wy) {
        Set<String> sel = model.getSelection();
        String src = model.isConnectMode() ? model.getConnectSourceId() : null;
        List<ErNode> nodes = model.getProject().getNodes();
        // per primi i nodi disegnati sopra (selezionati / sorgente)
        for (int i = nodes.size() - 1; i >= 0; i--) {
            ErNode n = nodes.get(i);
            if ((sel.contains(n.getId()) || n.getId().equals(src)) && hit(n, wx, wy)) return n.getId();
        }
        for (int i = nodes.size() - 1; i >= 0; i--) {
            if (hit(nodes.get(i), wx, wy)) return nodes.get(i).getId();
        }
        return null;
    }

    private boolean hit(ErNode n, double wx, double wy) {
        NodeLayout l = layouts.get(n.getId());
        return l != null && l.contains(wx, wy);
    }

    // ------------------------------------------------------------- mouse
    private void onPressed(MouseEvent e) {
        requestFocus();
        hooks.closePopups();
        pressedButton = e.getButton();
        pressX = e.getX();
        pressY = e.getY();
        moved = false;
        double wx = toWorldX(pressX), wy = toWorldY(pressY);
        cursorWx = wx;
        cursorWy = wy;
        mode = Mode.NONE;

        if (e.getButton() == MouseButton.SECONDARY) {
            startPan();
            return;
        }
        if (e.getButton() != MouseButton.PRIMARY) return;

        String lab = labelAt(wx, wy);
        if (lab != null) {
            hooks.showCardinality(lab, e.getScreenX(), e.getScreenY());
            return;
        }
        String nid = nodeAt(wx, wy);
        if (nid != null) {
            if (model.isConnectMode()) {
                model.connectClick(nid);
                return;
            }
            if (e.isShiftDown()) model.toggleSelection(nid);
            else if (!model.getSelection().contains(nid)) model.selectOnly(nid);
            hooks.selectionFinished();
            mode = Mode.DRAG;
            dragLastWx = wx;
            dragLastWy = wy;
            return;
        }
        // sfondo
        if (tool == Tool.PAN) {
            startPan();
        } else {
            if (!model.getSelection().isEmpty()) model.clearSelection();
            mode = Mode.MARQUEE;
            mqX0 = mqX1 = pressX;
            mqY0 = mqY1 = pressY;
            repaint();
        }
    }

    private void startPan() {
        mode = Mode.PAN;
        panStartX = panX;
        panStartY = panY;
        setCursor(Cursor.CLOSED_HAND);
    }

    private void onDragged(MouseEvent e) {
        double wx = toWorldX(e.getX()), wy = toWorldY(e.getY());
        cursorWx = wx;
        cursorWy = wy;
        switch (mode) {
            case PAN:
                if (Math.hypot(e.getX() - pressX, e.getY() - pressY) > 3) moved = true;
                panX = panStartX + (e.getX() - pressX);
                panY = panStartY + (e.getY() - pressY);
                repaint();
                break;
            case MARQUEE: {
                mqX1 = e.getX();
                mqY1 = e.getY();
                double bl = toWorldX(Math.min(mqX0, mqX1)), bt = toWorldY(Math.min(mqY0, mqY1));
                double br = toWorldX(Math.max(mqX0, mqX1)), bb = toWorldY(Math.max(mqY0, mqY1));
                List<String> ids = new ArrayList<>();
                for (ErNode n : model.getProject().getNodes()) {
                    NodeLayout l = layouts.get(n.getId());
                    if (l == null) continue;
                    if (n.getX() < br && n.getX() + l.w > bl && n.getY() < bb && n.getY() + l.h > bt) ids.add(n.getId());
                }
                model.setSelection(ids);   // ridisegna
                repaint();
                break;
            }
            case DRAG: {
                double dx = wx - dragLastWx, dy = wy - dragLastWy;
                if (dx != 0 || dy != 0) {
                    moved = true;
                    model.moveSelected(dx, dy);
                    dragLastWx = wx;
                    dragLastWy = wy;
                }
                break;
            }
            default:
                break;
        }
    }

    private void onReleased(MouseEvent e) {
        Mode m = mode;
        mode = Mode.NONE;
        setCursor(tool == Tool.PAN ? Cursor.OPEN_HAND : Cursor.DEFAULT);
        if (m == Mode.PAN && pressedButton == MouseButton.SECONDARY && !moved) {
            double wx = toWorldX(pressX), wy = toWorldY(pressY);
            String lab = labelAt(wx, wy);
            if (lab != null) {
                hooks.showCardinality(lab, e.getScreenX(), e.getScreenY());
            } else {
                String nid = nodeAt(wx, wy);
                if (nid != null) {
                    if (!model.getSelection().contains(nid)) model.selectOnly(nid);
                    hooks.selectionFinished();
                    hooks.showObjectMenu(e.getScreenX(), e.getScreenY());
                } else {
                    hooks.showCanvasMenu(e.getScreenX(), e.getScreenY());
                }
            }
        } else if (m == Mode.MARQUEE) {
            repaint();
            hooks.selectionFinished();
        } else if (m == Mode.DRAG && moved) {
            model.commitChange();
        }
    }

    private void onScroll(ScrollEvent e) {
        if (Math.abs(e.getDeltaY()) < 1) return;
        if (e.getDeltaY() > 0) zoomIn(); else zoomOut();
        e.consume();
    }
}
