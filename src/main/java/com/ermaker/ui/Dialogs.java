package com.ermaker.ui;

import com.ermaker.core.EditorModel;
import com.ermaker.model.ErNode;
import com.ermaker.layout.NodeLayout;
import com.ermaker.service.AppPaths;
import com.ermaker.service.I18n;
import com.ermaker.service.Settings;
import javafx.beans.binding.StringBinding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Finestre di dialogo interne (stesso aspetto dei modali dell'originale). */
public final class Dialogs {
    private Dialogs() {}

    /** Pulsante di un dialogo: style = primary | secondary | danger | purple. */
    public record Btn(StringBinding text, String style, Runnable action) {}

    public interface ExportActions {
        void jpg();
        void png();
        void svg();
        void json();
        void xml();
        void project();
    }

    public interface SettingsActions {
        void theme(boolean dark);
        void language(String code);
        void autosaveChanged();
        void openFolder(Path p);
        /** Salva la scelta "cerca aggiornamenti all'avvio". */
        void updateAutoChanged();
        /** Controlla subito se c'e' una nuova versione; {@code status} riceve (sul thread grafico) l'esito da mostrare. */
        void checkUpdates(java.util.function.Consumer<String> status);
    }

    // ----------------------------------------------------------------- base
    static VBox card(double width) {
        VBox c = new VBox(16);
        c.getStyleClass().add("modal-card");
        c.setPrefWidth(width);
        c.setMinWidth(width);
        c.setMaxWidth(width);
        c.setMaxHeight(Region.USE_PREF_SIZE);
        return c;
    }

    static HBox header(String glyph, String iconClass, StringBinding title, Runnable close) {
        HBox h = new HBox(8);
        h.setAlignment(Pos.CENTER_LEFT);
        if (glyph != null) h.getChildren().add(UiKit.icon(glyph, 14, iconClass));
        h.getChildren().add(UiKit.text(title, "modal-title"));
        h.getChildren().add(UiKit.spacer());
        if (close != null) {
            Button x = UiKit.iconButton(Icons.XMARK, 14, "c-faint", "plain-btn", "close-btn");
            x.setOnAction(e -> close.run());
            h.getChildren().add(x);
        }
        return h;
    }

    static Label desc(StringBinding s) {
        Label l = UiKit.text(s, "text-12", "c-muted");
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    static Button styled(Btn b) {
        Label l = UiKit.text(b.text(), "text-12", "f500", b.style().equals("secondary") ? "c-text" : "c-white");
        Button btn = UiKit.button(l, "dlg-btn", "dlg-" + b.style());
        btn.setOnAction(e -> b.action().run());
        return btn;
    }

    // -------------------------------------------------------------- conferma
    public static Node confirm(StringBinding title, String message, Btn... buttons) {
        VBox c = card(400);
        Label msg = UiKit.text(message, "text-12", "c-muted");
        msg.setWrapText(true);
        msg.setMaxWidth(Double.MAX_VALUE);
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_RIGHT);
        for (Btn b : buttons) row.getChildren().add(styled(b));
        c.getChildren().addAll(header(null, null, title, null), msg, row);
        return c;
    }

    // ------------------------------------------------------------ dimensione
    public static Node resize(EditorModel model, EditorCanvas canvas, String nodeId, Runnable close) {
        ErNode n = model.getProject().findNode(nodeId);
        NodeLayout l = canvas.layoutOf(nodeId);
        double w0 = n != null && n.getWidth() > 0 ? n.getWidth() : (l != null ? l.w : 150);
        double h0 = n != null && n.getHeight() > 0 ? n.getHeight() : (l != null ? l.h : 100);

        TextField wf = numberField(Math.round(w0));
        TextField hf = numberField(Math.round(h0));

        VBox c = card(384);
        Button apply = styled(new Btn(I18n.bind("resize.apply"), "purple", () -> {
            double w = parse(wf, w0), h = parse(hf, h0);
            model.resize(nodeId, w, h);
            close.run();
        }));
        apply.setMaxWidth(Double.MAX_VALUE);
        Button auto = styled(new Btn(I18n.bind("resize.auto"), "secondary", () -> {
            model.resetSize(nodeId);
            close.run();
        }));
        auto.setMaxWidth(Double.MAX_VALUE);

        c.getChildren().addAll(
                header(Icons.EXPAND, "c-purple", I18n.bind("resize.title"), close),
                desc(I18n.bind("resize.desc")),
                fieldBlock("c-blue5", I18n.bind("resize.width"), wf),
                fieldBlock("c-emerald5", I18n.bind("resize.height"), hf),
                apply, auto);
        wf.requestFocus();
        return c;
    }

    /** Finestra per digitare l'etichetta di un collegamento UML (molteplicita', ruolo...). */
    public static Node editLabel(String initial, Consumer<String> apply, Runnable close) {
        TextField tf = new TextField(initial == null ? "" : initial);
        tf.getStyleClass().addAll("er-input", "f600");
        VBox c = card(384);
        Button ok = styled(new Btn(I18n.bind("dlg.label.apply"), "primary", () -> {
            apply.accept(tf.getText().trim());
            close.run();
        }));
        ok.setMaxWidth(Double.MAX_VALUE);
        tf.setOnAction(e -> ok.fire());
        c.getChildren().addAll(
                header(Icons.UML_LINK, "c-amber5", I18n.bind("dlg.label.title"), close),
                desc(I18n.bind("dlg.label.desc")), tf, ok);
        javafx.application.Platform.runLater(() -> { tf.requestFocus(); tf.selectAll(); });
        return c;
    }

    private static VBox fieldBlock(String dotClass, StringBinding label, TextField tf) {
        Circle dot = new Circle(5);
        dot.getStyleClass().add(dotClass.equals("c-blue5") ? "dot-blue" : "dot-green");
        HBox lh = new HBox(6, dot, UiKit.text(label, "text-11", "f500", "c-text2"));
        lh.setAlignment(Pos.CENTER_LEFT);
        return new VBox(4, lh, tf);
    }

    private static TextField numberField(long v) {
        TextField tf = new TextField(Long.toString(v));
        tf.getStyleClass().addAll("er-input", "f600");
        tf.setTextFormatter(new TextFormatter<String>(ch -> ch.getControlNewText().matches("\\d{0,4}") ? ch : null));
        return tf;
    }

    private static double parse(TextField tf, double def) {
        try {
            return Double.parseDouble(tf.getText().trim());
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    // -------------------------------------------------------------- esporta
    public static Node export(ExportActions a, Runnable close) {
        VBox c = card(384);
        Button jpg = styled(new Btn(I18n.bind("export.jpg.btn"), "primary", a::jpg));
        jpg.setGraphic(UiKit.row(8, UiKit.icon(Icons.FILE_IMAGE, 12, "c-white"),
                UiKit.text(I18n.bind("export.jpg.btn"), "text-12", "f500", "c-white")));
        jpg.setMaxWidth(Double.MAX_VALUE);
        jpg.getStyleClass().add("dlg-wide");
        ((HBox) jpg.getGraphic()).setAlignment(Pos.CENTER);

        c.getChildren().addAll(
                header(null, null, I18n.bind("export.title"), close),
                desc(I18n.bind("export.desc")),
                jpg,
                formatRow(Icons.FILE_IMAGE, "export.png", "export.png.desc", a::png),
                formatRow(Icons.VECTOR, "export.svg", "export.svg.desc", a::svg),
                formatRow(Icons.CODE, "export.json", "export.json.desc", a::json),
                formatRow(Icons.CODE, "export.xml", "export.xml.desc", a::xml),
                formatRow(Icons.FLOPPY, "export.project", "export.project.desc", a::project));
        return c;
    }

    private static Button formatRow(String glyph, String titleKey, String descKey, Runnable action) {
        Label ic = UiKit.icon(glyph, 14, "c-blue5");
        ic.setMinWidth(20);
        VBox t = new VBox(1, UiKit.text(I18n.bind(titleKey), "text-12", "f600", "c-text"),
                UiKit.text(I18n.bind(descKey), "text-10", "c-muted"));
        HBox h = new HBox(10, ic, t);
        h.setAlignment(Pos.CENTER_LEFT);
        Button b = UiKit.button(h, "format-row");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> action.run());
        return b;
    }

    // ----------------------------------------------------------- impostazioni
    public static Node settings(Settings s, SettingsActions a, Runnable close) {
        VBox c = card(560);
        c.setSpacing(18);

        // Aspetto
        ToggleButton[] theme = segmented(
                List.of(Icons.SUN, Icons.MOON),
                List.of(I18n.bind("settings.theme.light"), I18n.bind("settings.theme.dark")),
                s.isDark() ? 1 : 0, i -> a.theme(i == 1));

        // Lingua
        StringBinding it = new StringBinding() { @Override protected String computeValue() { return "Italiano"; } };
        StringBinding en = new StringBinding() { @Override protected String computeValue() { return "English"; } };
        ToggleButton[] lang = segmented(List.of(Icons.LANGUAGE, Icons.LANGUAGE), List.of(it, en),
                "en".equals(s.getLanguage()) ? 1 : 0, i -> a.language(i == 1 ? "en" : "it"));

        // Salvataggio automatico
        ToggleButton sw = new ToggleButton();
        sw.getStyleClass().add("switch");
        sw.setFocusTraversable(false);
        Circle knob = new Circle(9);
        knob.getStyleClass().add("switch-knob");
        sw.setGraphic(knob);
        sw.setSelected(s.isAutosaveEnabled());
        sw.setAlignment(sw.isSelected() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        List<ToggleButton> chips = new ArrayList<>();
        ToggleGroup chipGroup = new ToggleGroup();
        HBox chipRow = new HBox(6);
        for (int m : Settings.AUTOSAVE_CHOICES) {
            ToggleButton tb = new ToggleButton(m + " min");
            tb.getStyleClass().add("chip");
            tb.setFocusTraversable(false);
            tb.setToggleGroup(chipGroup);
            tb.setUserData(m);
            tb.setSelected(m == s.getAutosaveMinutes());
            chips.add(tb);
            chipRow.getChildren().add(tb);
        }
        chipGroup.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) {
                if (old != null) chipGroup.selectToggle(old);
                return;
            }
            s.setAutosaveMinutes((Integer) now.getUserData());
            a.autosaveChanged();
        });
        chipRow.setDisable(!s.isAutosaveEnabled());
        sw.selectedProperty().addListener((o, was, now) -> {
            sw.setAlignment(now ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            chipRow.setDisable(!now);
            s.setAutosaveEnabled(now);
            a.autosaveChanged();
        });
        HBox swRow = new HBox(10, sw, UiKit.text(I18n.bind("settings.autosave.enable"), "text-12", "c-text"));
        swRow.setAlignment(Pos.CENTER_LEFT);

        // Cartelle
        VBox folders = new VBox(8,
                folderRow("settings.folder.data", AppPaths.dataDir(), a),
                folderRow("settings.folder.projects", AppPaths.projectsDir(), a),
                folderRow("settings.folder.exports", AppPaths.exportsDir(), a));

        // Aggiornamenti
        ToggleButton upSw = new ToggleButton();
        upSw.getStyleClass().add("switch");
        upSw.setFocusTraversable(false);
        Circle upKnob = new Circle(9);
        upKnob.getStyleClass().add("switch-knob");
        upSw.setGraphic(upKnob);
        upSw.setSelected(s.isUpdateAuto());
        upSw.setAlignment(upSw.isSelected() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        upSw.selectedProperty().addListener((o, was, now) -> {
            upSw.setAlignment(now ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            s.setUpdateAuto(now);
            a.updateAutoChanged();
        });
        HBox upSwRow = new HBox(10, upSw, UiKit.text(I18n.bind("settings.updates.auto"), "text-12", "c-text"));
        upSwRow.setAlignment(Pos.CENTER_LEFT);
        Label upStatus = UiKit.text("", "text-11", "c-muted");
        upStatus.setWrapText(true);
        Button upCheck = UiKit.button(UiKit.text(I18n.bind("settings.updates.check"), "text-11", "f500", "c-text"), "dlg-btn", "dlg-secondary");
        upCheck.setOnAction(e -> {
            upCheck.setDisable(true);
            upStatus.setText(I18n.get("settings.updates.checking"));
            a.checkUpdates(msg -> { upStatus.setText(msg); upCheck.setDisable(false); });
        });
        HBox upCheckRow = new HBox(10, upCheck, upStatus);
        upCheckRow.setAlignment(Pos.CENTER_LEFT);
        Label upVersion = new Label();
        upVersion.getStyleClass().addAll("text-12", "f500", "c-text");
        upVersion.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                () -> I18n.format("settings.updates.version", com.ermaker.update.AppInfo.version()), I18n.localeProperty()));

        VBox content = new VBox(18,
                section(Icons.PALETTE, "settings.appearance", labeled("settings.theme", row(theme))),
                section(Icons.LANGUAGE, "settings.language",
                        labeled("settings.language.label", row(lang)),
                        UiKit.text(I18n.bind("settings.language.hint"), "text-10", "c-faint")),
                section(Icons.CLOCK, "settings.autosave", swRow,
                        labeled("settings.autosave.interval", chipRow)),
                section(Icons.DOWNLOAD, "settings.updates", upVersion, upSwRow, upCheckRow,
                        UiKit.text(I18n.bind("settings.updates.hint"), "text-10", "c-faint")),
                section(Icons.FOLDER_OPEN, "settings.folders", folders));

        // il contenuto scorre se la finestra e' bassa (le impostazioni ora sono 5 sezioni)
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("clear-scroll");
        scroll.sceneProperty().addListener((o, was, sc) -> {
            if (sc != null) scroll.maxHeightProperty().bind(sc.heightProperty().subtract(170));
        });
        c.getChildren().addAll(header(Icons.GEAR, "c-blue5", I18n.bind("settings.title"), close), scroll);
        return c;
    }

    private static HBox row(ToggleButton[] tbs) {
        HBox h = new HBox();
        h.getStyleClass().add("segmented");
        h.getChildren().addAll(tbs);
        h.setMaxWidth(Region.USE_PREF_SIZE);
        return h;
    }

    private static ToggleButton[] segmented(List<String> glyphs, List<StringBinding> texts, int selected, IntConsumer onSelect) {
        ToggleGroup g = new ToggleGroup();
        ToggleButton[] out = new ToggleButton[texts.size()];
        for (int i = 0; i < out.length; i++) {
            ToggleButton tb = new ToggleButton();
            tb.setGraphic(UiKit.row(6, UiKit.icon(glyphs.get(i), 11, "c-text2"), UiKit.text(texts.get(i), "text-12", "f500", "c-text2")));
            tb.getStyleClass().add("seg-btn");
            if (i == 0) tb.getStyleClass().add("seg-first");
            if (i == out.length - 1) tb.getStyleClass().add("seg-last");
            tb.setFocusTraversable(false);
            tb.setToggleGroup(g);
            tb.setUserData(i);
            out[i] = tb;
        }
        out[Math.max(0, Math.min(selected, out.length - 1))].setSelected(true);
        g.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) {
                if (old != null) g.selectToggle(old);
                return;
            }
            onSelect.accept((Integer) now.getUserData());
        });
        return out;
    }

    private static VBox labeled(String labelKey, Node content) {
        return new VBox(6, UiKit.text(I18n.bind(labelKey), "text-11", "f500", "c-muted"), content);
    }

    private static VBox section(String glyph, String titleKey, Node... content) {
        HBox h = new HBox(8, UiKit.icon(glyph, 12, "c-blue5"), UiKit.text(I18n.bind(titleKey), "text-12", "f700", "c-text2"));
        h.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(10);
        box.getChildren().add(h);
        box.getChildren().addAll(content);
        box.getStyleClass().add("settings-section");
        return box;
    }

    private static HBox folderRow(String labelKey, Path path, SettingsActions a) {
        Label name = UiKit.text(I18n.bind(labelKey), "text-12", "f500", "c-text");
        name.setMinWidth(96);
        Label p = UiKit.text(path.toString(), "text-11", "c-muted");
        p.setMaxWidth(Double.MAX_VALUE);
        p.setTextOverrun(javafx.scene.control.OverrunStyle.CENTER_ELLIPSIS);
        HBox.setHgrow(p, Priority.ALWAYS);
        Button open = UiKit.button(UiKit.text(I18n.bind("settings.folder.open"), "text-11", "f500", "c-text"), "dlg-btn", "dlg-secondary");
        open.setOnAction(e -> a.openFolder(path));
        HBox h = new HBox(10, name, p, open);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }
}
