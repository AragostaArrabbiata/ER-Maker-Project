package com.ermaker.ui;

import com.ermaker.service.I18n;
import javafx.beans.binding.StringBinding;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/** Piccole utility per costruire l'interfaccia. */
public final class UiKit {
    private UiKit() {}

    /** Icona Font Awesome Solid. colorClass: una delle classi c-* di base.css. */
    public static Label icon(String glyph, double size, String colorClass) {
        Label l = new Label(glyph);
        l.setFont(Fonts.solid(size));
        l.getStyleClass().addAll("icon", colorClass);
        l.setMouseTransparent(true);
        return l;
    }

    public static Label iconRegular(String glyph, double size, String colorClass) {
        Label l = new Label(glyph);
        l.setFont(Fonts.regular(size));
        l.getStyleClass().addAll("icon", colorClass);
        l.setMouseTransparent(true);
        return l;
    }

    /** Testo con classi di stile (dimensione/peso/colore). */
    public static Label text(String s, String... classes) {
        Label l = new Label(s);
        l.getStyleClass().addAll(classes);
        return l;
    }

    public static Label text(ObservableValue<String> s, String... classes) {
        Label l = new Label();
        l.textProperty().bind(s);
        l.getStyleClass().addAll(classes);
        return l;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static Button button(Node graphic, String... classes) {
        Button b = new Button();
        b.setGraphic(graphic);
        b.setFocusTraversable(false);
        b.getStyleClass().addAll(classes);
        return b;
    }

    public static Button iconButton(String glyph, double size, String colorClass, String... classes) {
        return button(icon(glyph, size, colorClass), classes);
    }

    public static HBox row(double spacing, Node... children) {
        HBox h = new HBox(spacing, children);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    public static void tip(Control c, StringBinding text) {
        Tooltip t = new Tooltip();
        t.textProperty().bind(text);
        t.setShowDelay(Duration.millis(450));
        c.setTooltip(t);
    }

    public static void tip(Control c, String key) { tip(c, I18n.bind(key)); }
}
