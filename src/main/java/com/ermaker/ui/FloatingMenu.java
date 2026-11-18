package com.ermaker.ui;

import javafx.beans.binding.StringBinding;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Screen;
import javafx.stage.Window;

/** Menu contestuale con lo stile dei menu dell'originale (Popup con contenuto personalizzato). */
public final class FloatingMenu {
    private final Popup popup = new Popup();
    private final VBox box = new VBox();

    public FloatingMenu(double width) {
        box.getStyleClass().add("ctx-menu");
        box.setPrefWidth(width);
        box.setMinWidth(width);
        box.setMaxWidth(width);
        ThemeManager.register(box);
        popup.getContent().add(box);
        popup.setAutoHide(true);
        popup.setConsumeAutoHidingEvents(false);
        popup.setHideOnEscape(true);
    }

    public void clear() { box.getChildren().clear(); }

    public Button addItem(String glyph, String iconClass, StringBinding text, Runnable action, boolean danger, boolean tall) {
        Label ic = UiKit.icon(glyph, 12, iconClass);
        ic.setMinWidth(14);
        ic.setAlignment(Pos.CENTER);
        Label tx = new Label();
        tx.textProperty().bind(text);
        tx.getStyleClass().add(danger ? "menu-text-danger" : "menu-text");
        HBox h = new HBox(8, ic, tx);
        h.setAlignment(Pos.CENTER_LEFT);
        Button b = UiKit.button(h, "menu-item", danger ? "menu-item-danger" : "menu-item-normal", tall ? "menu-item-tall" : "menu-item-short");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> {
            hide();
            if (action != null) action.run();
        });
        box.getChildren().add(b);
        return b;
    }

    /** Voce senza icona colorata specifica (testo semplice, per elenchi dinamici). */
    public Button addPlain(String text, Runnable action) {
        Label tx = new Label(text);
        tx.getStyleClass().add("menu-text");
        Button b = UiKit.button(tx, "menu-item", "menu-item-normal", "menu-item-short");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> {
            hide();
            if (action != null) action.run();
        });
        box.getChildren().add(b);
        return b;
    }

    public void addSeparator() {
        Region r = new Region();
        r.getStyleClass().add("menu-sep");
        VBox.setMargin(r, new javafx.geometry.Insets(4, 0, 4, 0));
        box.getChildren().add(r);
    }

    public boolean isShowing() { return popup.isShowing(); }

    public void hide() { popup.hide(); }

    public void show(Window owner, double sx, double sy) {
        double w = box.getPrefWidth();
        double h = box.prefHeight(w);
        Rectangle2D vb = Screen.getPrimary().getVisualBounds();
        for (Screen s : Screen.getScreensForRectangle(sx, sy, 1, 1)) { vb = s.getVisualBounds(); break; }
        double x = Math.min(sx, vb.getMaxX() - w - 6);
        double y = Math.min(sy, vb.getMaxY() - h - 6);
        popup.show(owner, Math.max(vb.getMinX(), x), Math.max(vb.getMinY(), y));
    }
}
