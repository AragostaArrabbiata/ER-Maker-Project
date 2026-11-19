package com.ermaker.ui;

import com.ermaker.core.EditorModel;
import com.ermaker.core.Naming;
import com.ermaker.io.FileIO;
import com.ermaker.io.ProjectCodec;
import com.ermaker.io.SvgExporter;
import com.ermaker.io.XmlExporter;
import com.ermaker.io.XmlImporter;
import com.ermaker.model.ErEdge;
import com.ermaker.model.LinkKind;
import com.ermaker.model.Project;
import com.ermaker.service.AppLog;
import com.ermaker.service.AppPaths;
import com.ermaker.service.I18n;
import com.ermaker.service.Settings;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Finestra principale: stessa disposizione della pagina web (header, barra laterale, canvas, pannello). */
public final class MainView {
    public static final String VERSION = "3.0.0";

    private final Stage stage;
    private final HostServices hostServices;
    private final Settings settings;
    private final EditorModel model = new EditorModel();
    private final ModalHost modals = new ModalHost();

    private EditorCanvas canvas;
    private PropertiesPanel panel;
    private BorderPane layout;
    private boolean panelOpen = true;
    private Scene scene;

    private Button toolSelect, toolPan, connectBtn;
    private Label zoomText;
    private VBox hint;
    private HBox banner;

    private final FloatingMenu objectMenu = new FloatingMenu(176);
    private final FloatingMenu canvasMenu = new FloatingMenu(176);
    private final FloatingMenu fileMenu = new FloatingMenu(256);
    private final FloatingMenu umlMenu = new FloatingMenu(200);
    private final Popup cardPopup = new Popup();
    private final Popup umlPopup = new Popup();
    private final Map<LinkKind, Button> umlKindButtons = new EnumMap<>(LinkKind.class);
    private Label bannerText;
    private boolean umlConnect;
    private boolean bannerUml;
    private String cardEdgeId;
    private Timeline autosave;

    public MainView(Stage stage, HostServices hostServices, Settings settings) {
        this.stage = stage;
        this.hostServices = hostServices;
        this.settings = settings;
    }

    // ====================================================================== scena
    public Scene createScene() {
        model.setNaming(new Naming() {
            public String entity(int n) { return I18n.get("naming.entity") + "_" + n; }
            public String relation(int n) { return I18n.get("naming.relation") + "_" + n; }
            public String attribute(int n) { return I18n.get("naming.attribute") + "_" + n; }
            public String copySuffix() { return I18n.get("naming.copy"); }
            public String klass(int n) { return I18n.get("naming.class") + "_" + n; }
            public String field(int n) { return I18n.get("naming.field") + "_" + n + " : int"; }
            public String method(int n) { return I18n.get("naming.method") + "_" + n + "()"; }
        });

        canvas = new EditorCanvas(model, new CanvasHooks(), () -> I18n.get("canvas.noAttrs"));
        panel = new PropertiesPanel(model, () -> setPanelOpen(false));

        layout = new BorderPane();
        layout.setTop(buildHeader());
        layout.setLeft(buildSidebar());
        layout.setCenter(buildCenter());
        layout.setRight(panel);

        StackPane root = new StackPane(layout, modals);
        scene = new Scene(root, 1280, 800);
        ThemeManager.setDark(settings.isDark());
        ThemeManager.register(scene);
        canvas.setDark(settings.isDark());

        buildContextMenus();
        buildUmlMenu();
        buildCardinalityPopup();
        buildUmlPopup();

        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::onKey);
        model.addListener(this::onModelChanged);
        I18n.localeProperty().addListener((o, a, b) -> { updateTitle(); canvas.repaint(); });
        onModelChanged();
        updateTitle();

        stage.setOnCloseRequest(e -> { e.consume(); requestExit(); });
        restartAutosave();
        return scene;
    }

    /** Dopo la visualizzazione: apre il file passato come argomento o propone il ripristino. */
    public void afterShow(Path fileToOpen) {
        if (fileToOpen != null && Files.isRegularFile(fileToOpen)) {
            openPath(fileToOpen);
            return;
        }
        if (Files.isRegularFile(AppPaths.recoveryFile())) {
            modals.show(Dialogs.confirm(I18n.bind("recover.title"), I18n.get("recover.msg"),
                    new Dialogs.Btn(I18n.bind("recover.discard"), "secondary", () -> { deleteRecovery(); modals.hide(); }),
                    new Dialogs.Btn(I18n.bind("recover.restore"), "primary", () -> {
                        modals.hide();
                        try {
                            Project p = FileIO.readProject(AppPaths.recoveryFile());
                            model.load(p, null, true);
                            canvas.resetView();
                        } catch (IOException | IllegalArgumentException ex) {
                            AppLog.error("Ripristino non riuscito", ex);
                            showError(I18n.format("err.open", ex.getMessage()));
                        }
                    })), null);
        }
    }

    // ====================================================================== header
    private Node buildHeader() {
        Label logoIcon = UiKit.icon(Icons.PROJECT, 18, "c-white");
        StackPane logo = new StackPane(logoIcon);
        logo.getStyleClass().add("logo-box");

        Label name = UiKit.text("ER-Maker", "text-14", "f700", "c-title");
        Label badge = UiKit.text("v3.0", "text-10", "badge");
        HBox nameRow = new HBox(6, name, badge);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label sub = UiKit.text(I18n.bind("header.subtitle"), "text-10", "c-muted");
        VBox titles = new VBox(0, nameRow, sub);
        titles.setAlignment(Pos.CENTER_LEFT);
        HBox left = new HBox(12, logo, titles);
        left.setAlignment(Pos.CENTER_LEFT);

        // --- file
        Button fileBtn = UiKit.button(UiKit.row(6, UiKit.icon(Icons.FOLDER_OPEN, 13, "c-text2"),
                UiKit.text(I18n.bind("header.file"), "text-13", "f500", "c-text2"),
                UiKit.icon(Icons.CHEVRON_DOWN, 9, "c-muted")), "hdr-btn");
        UiKit.tip(fileBtn, "header.file.tip");
        fileBtn.setOnAction(e -> showFileMenu(fileBtn));
        Button saveBtn = hdrIcon(Icons.FLOPPY, "header.save.tip", this::save);

        Button undo = hdrIcon(Icons.UNDO, "header.undo.tip", model::undo);
        Button redo = hdrIcon(Icons.REDO, "header.redo.tip", model::redo);

        Button clear = UiKit.button(UiKit.row(4, UiKit.icon(Icons.NEW_FILE, 13, "c-text2"),
                UiKit.text(I18n.bind("header.clear"), "text-13", "c-text2")), "hdr-btn");
        UiKit.tip(clear, "header.clear.tip");
        clear.setOnAction(e -> confirmClear());

        Button export = UiKit.button(UiKit.row(4, UiKit.icon(Icons.DOWNLOAD, 13, "c-white"),
                UiKit.text(I18n.bind("header.export"), "text-13", "f500", "c-white")), "btn-blue");
        export.setOnAction(e -> openExportModal());

        Button panelBtn = UiKit.button(UiKit.icon(Icons.SLIDERS, 13, "c-text2"), "hdr-btn", "hdr-btn-filled");
        UiKit.tip(panelBtn, "header.panel.tip");
        panelBtn.setOnAction(e -> setPanelOpen(!panelOpen));

        Button gear = hdrIcon(Icons.GEAR, "header.settings.tip", this::openSettings);
        Button moon = UiKit.button(UiKit.icon(Icons.MOON, 13, "c-muted"), "hdr-btn");
        UiKit.tip(moon, "header.theme.tip");
        moon.setOnAction(e -> applyTheme(!settings.isDark()));

        HBox right = new HBox(8, fileBtn, saveBtn, sep(), undo, redo, sep(), clear, export, panelBtn, moon, gear);
        right.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(left, UiKit.spacer(), right);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header");
        header.setMinHeight(56);
        header.setPrefHeight(56);
        header.setMaxHeight(56);
        return header;
    }

    private Region sep() {
        Region r = new Region();
        r.getStyleClass().add("hdr-sep");
        r.setMinSize(1, 16);
        r.setPrefSize(1, 16);
        r.setMaxSize(1, 16);
        return r;
    }

    private Button hdrIcon(String glyph, String tipKey, Runnable action) {
        Button b = UiKit.button(UiKit.icon(glyph, 13, "c-text2"), "hdr-btn");
        UiKit.tip(b, tipKey);
        b.setOnAction(e -> action.run());
        return b;
    }

    // ====================================================================== sidebar
    private Node buildSidebar() {
        VBox side = new VBox(12);
        side.setAlignment(Pos.TOP_CENTER);
        side.getStyleClass().add("sidebar");
        side.setPrefWidth(64);
        side.setMinWidth(64);
        side.setMaxWidth(64);
        side.setPadding(new Insets(12, 0, 12, 0));

        toolSelect = toolButton(Icons.POINTER, "side.select", "side.select.tip", false);
        toolSelect.getStyleClass().add("tool-active");
        toolSelect.setOnAction(e -> setTool(EditorCanvas.Tool.SELECT));
        toolPan = toolButton(Icons.HAND, "side.pan", "side.pan.tip", false);
        toolPan.setOnAction(e -> setTool(EditorCanvas.Tool.PAN));

        Button entity = toolButton(Icons.SQUARE, "side.entity", "side.entity.tip", true);
        entity.getStyleClass().add("tool-entity");
        entity.setOnAction(e -> addCentered(NodeKind.ENTITY));

        Label linkIcon = UiKit.icon(Icons.LINK, 11, "c-emerald-dyn");
        linkIcon.setRotate(-45);
        Button rel = UiKit.button(linkIcon, "tool-btn", "tool-rel");
        rel.setRotate(45);
        UiKit.tip(rel, "side.rel.tip");
        rel.setOnAction(e -> addCentered(NodeKind.RELATIONSHIP));
        VBox.setMargin(rel, new Insets(4, 0, 4, 0));

        Button cls = coloredToolButton(Icons.CLASS, "side.class", "side.class.tip", "c-class-dyn");
        cls.getStyleClass().add("tool-class");
        cls.setOnAction(e -> addCentered(NodeKind.CLASS));

        connectBtn = toolButton(Icons.CONNECT, "side.connect", "side.connect.tip", false);
        connectBtn.setOnAction(e -> model.setConnectMode(!model.isConnectMode()));

        Button umlBtn = toolButton(Icons.UML_LINK, "side.uml", "side.uml.tip", false);
        umlBtn.setOnAction(e -> {
            closePopups();
            javafx.geometry.Point2D p = umlBtn.localToScreen(umlBtn.getWidth() + 4, 0);
            umlMenu.show(stage, p.getX(), p.getY());
        });

        Button zin = UiKit.button(UiKit.icon(Icons.PLUS, 12, "c-muted"), "zoom-btn");
        UiKit.tip(zin, "side.zoomin.tip");
        zin.setOnAction(e -> canvas.zoomIn());
        zoomText = UiKit.text("100%", "text-9", "f700", "c-muted");
        Button zreset = UiKit.button(zoomText, "zoom-level");
        UiKit.tip(zreset, "side.zoomreset.tip");
        zreset.setOnAction(e -> canvas.resetView());
        Button zout = UiKit.button(UiKit.icon(Icons.MINUS, 12, "c-muted"), "zoom-btn");
        UiKit.tip(zout, "side.zoomout.tip");
        zout.setOnAction(e -> canvas.zoomOut());
        VBox zoom = new VBox(4, zin, zreset, zout);
        zoom.setAlignment(Pos.CENTER);
        zoom.setPadding(new Insets(8, 0, 0, 0));
        VBox.setVgrow(zoom, javafx.scene.layout.Priority.ALWAYS);
        zoom.setAlignment(Pos.BOTTOM_CENTER);

        side.getChildren().addAll(
                UiKit.text(I18n.bindUpper("side.tools"), "text-9", "f700", "c-faint", "tracking"),
                toolSelect, toolPan, hsep(),
                UiKit.text(I18n.bindUpper("side.add"), "text-9", "f700", "c-faint", "tracking"),
                entity, rel, cls, hsep(), connectBtn, umlBtn, zoom);
        return side;
    }

    private Region hsep() {
        Region r = new Region();
        r.getStyleClass().add("side-sep");
        r.setMinSize(28, 1);
        r.setPrefSize(28, 1);
        r.setMaxSize(28, 1);
        return r;
    }

    private Button coloredToolButton(String glyph, String textKey, String tipKey, String colorClass) {
        Label ic = UiKit.icon(glyph, 13, colorClass);
        Label tx = UiKit.text(I18n.bind(textKey), "text-9", "f500", colorClass);
        VBox v = new VBox(2, ic, tx);
        v.setAlignment(Pos.CENTER);
        Button b = UiKit.button(v, "tool-btn");
        UiKit.tip(b, tipKey);
        return b;
    }

    private Button toolButton(String glyph, String textKey, String tipKey, boolean coloured) {
        Label ic = UiKit.icon(glyph, 13, coloured ? "c-entity-dyn" : "c-text2");
        Label tx = UiKit.text(I18n.bind(textKey), "text-9", "f500", coloured ? "c-entity-dyn" : "c-text2");
        VBox v = new VBox(2, ic, tx);
        v.setAlignment(Pos.CENTER);
        Button b = UiKit.button(v, "tool-btn");
        UiKit.tip(b, tipKey);
        return b;
    }

    // ====================================================================== centro
    private Node buildCenter() {
        Label tl = UiKit.icon(Icons.TABLE_LIST, 60, "c-hint");
        tl.setOpacity(0.3);
        Label t1 = UiKit.text(I18n.bind("canvas.hint.title"), "text-14", "f600", "c-hint");
        Label t2 = UiKit.text(I18n.bind("canvas.hint.desc"), "text-12", "c-hint");
        t2.setWrapText(true);
        t2.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        hint = new VBox(4, tl, t1, t2);
        hint.setAlignment(Pos.CENTER);
        hint.setPadding(new Insets(16));
        hint.setMouseTransparent(true);

        Label bl = UiKit.icon(Icons.LINK, 11, "c-white");
        Label bt = UiKit.text(I18n.bind("canvas.connect.banner"), "text-12", "f500", "c-white");
        bannerText = bt;
        Button cancel = UiKit.button(UiKit.text(I18n.bind("canvas.connect.cancel"), "text-12", "f700", "c-white", "underline"), "plain-btn");
        cancel.setOnAction(e -> model.setConnectMode(false));
        banner = new HBox(8, bl, bt, cancel);
        banner.setAlignment(Pos.CENTER);
        banner.getStyleClass().add("connect-banner");
        banner.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        banner.setVisible(false);
        StackPane.setAlignment(banner, Pos.TOP_CENTER);
        StackPane.setMargin(banner, new Insets(12, 0, 0, 0));

        StackPane center = new StackPane(canvas, hint, banner);
        center.setMinSize(0, 0);
        return center;
    }

    // ====================================================================== stato UI
    private void onModelChanged() {
        hint.setVisible(model.getProject().getNodes().isEmpty());
        if (!model.isConnectMode()) umlConnect = false;
        if (umlConnect != bannerUml) {
            bannerUml = umlConnect;
            bannerText.textProperty().unbind();
            bannerText.textProperty().bind(I18n.bind(umlConnect ? "uml.banner" : "canvas.connect.banner"));
        }
        banner.setVisible(model.isConnectMode());
        if (model.isConnectMode()) { if (!connectBtn.getStyleClass().contains("tool-amber")) connectBtn.getStyleClass().add("tool-amber"); }
        else connectBtn.getStyleClass().remove("tool-amber");
        updateTitle();
    }

    private void updateTitle() {
        Path f = model.getFile();
        String base = "ER-Maker v3.0";
        if (f == null) {
            stage.setTitle(base + (model.isDirty() ? " *" : ""));
        } else {
            stage.setTitle(base + " - " + FileIO.baseName(f) + (model.isDirty() ? " *" : ""));
        }
    }

    private String displayName() {
        Path f = model.getFile();
        return f != null ? FileIO.baseName(f) : I18n.get("untitled");
    }

    private void setTool(EditorCanvas.Tool t) {
        canvas.setTool(t);
        toolSelect.getStyleClass().remove("tool-active");
        toolPan.getStyleClass().remove("tool-active");
        (t == EditorCanvas.Tool.SELECT ? toolSelect : toolPan).getStyleClass().add("tool-active");
    }

    private void setPanelOpen(boolean open) {
        panelOpen = open;
        layout.setRight(open ? panel : null);
    }

    private enum NodeKind { ENTITY, RELATIONSHIP, CLASS }

    private void addCentered(NodeKind kind) {
        double[] c = canvas.viewCenterWorld();
        double jitter = (model.getProject().getNodes().size() % 6) * 20;
        double x = c[0] - 80 + jitter, y = c[1] - 50 + jitter;
        switch (kind) {
            case RELATIONSHIP: model.addRelationship(x, y); break;
            case CLASS: model.addClass(x, y); break;
            default: model.addEntity(x, y); break;
        }
        setPanelOpen(true);
    }

    /** Scelta del tipo di collegamento UML dal menu: attiva la modalita' "Collega". */
    private void startUmlConnect(LinkKind kind) {
        model.setUmlKind(kind);
        umlConnect = true;
        model.setConnectMode(true);
    }

    private void applyTheme(boolean dark) {
        settings.setDark(dark);
        ThemeManager.setDark(dark);
        canvas.setDark(dark);
        settings.save();
    }

    // ====================================================================== menu
    private void buildContextMenus() {
        objectMenu.addItem(Icons.EXPAND, "c-purple", I18n.bind("menu.resize"), this::openResize, false, false);
        objectMenu.addItem(Icons.CLONE, "c-blue5", I18n.bind("menu.duplicate"), model::duplicateSelected, false, false);
        objectMenu.addItem(Icons.COPY, "c-emerald5", I18n.bind("menu.copy"), model::copy, false, false);
        objectMenu.addItem(Icons.SCISSORS, "c-amber5", I18n.bind("menu.cut"), model::cut, false, false);
        objectMenu.addSeparator();
        objectMenu.addItem(Icons.TRASH, "c-red", I18n.bind("menu.delete"), model::deleteSelected, true, false);

        canvasMenu.addItem(Icons.SQUARE_PLUS, "c-blue5", I18n.bind("menu.newEntity"),
                () -> { model.addEntity(canvas.getCursorWorldX(), canvas.getCursorWorldY()); setPanelOpen(true); }, false, true);
        canvasMenu.addItem(Icons.DIAMOND, "c-emerald5", I18n.bind("menu.newRelation"),
                () -> { model.addRelationship(canvas.getCursorWorldX(), canvas.getCursorWorldY()); setPanelOpen(true); }, false, true);
        canvasMenu.addItem(Icons.CLASS, "c-amber5", I18n.bind("menu.newClass"),
                () -> { model.addClass(canvas.getCursorWorldX(), canvas.getCursorWorldY()); setPanelOpen(true); }, false, true);
        canvasMenu.addSeparator();
        canvasMenu.addItem(Icons.PASTE, "c-indigo", I18n.bind("menu.paste"),
                () -> model.paste(canvas.getCursorWorldX(), canvas.getCursorWorldY()), false, true);
    }

    private void buildUmlMenu() {
        umlMenu.clear();
        for (LinkKind k : LinkKind.umlKinds()) {
            umlMenu.addItem(Icons.LINK, "c-amber5", I18n.bind("uml." + k.key()), () -> startUmlConnect(k), false, false);
        }
    }

    private void showFileMenu(Node anchor) {
        fileMenu.clear();
        fileMenu.addItem(Icons.NEW_FILE, "c-blue5", I18n.bind("file.new"), this::newProject, false, false);
        fileMenu.addItem(Icons.FOLDER_OPEN, "c-amber5", I18n.bind("file.open"), this::openDialog, false, false);
        int shown = 0;
        for (String r : settings.getRecent()) {
            Path p = Path.of(r);
            if (!Files.isRegularFile(p)) continue;
            if (shown == 0) fileMenu.addSeparator();
            fileMenu.addPlain("   " + p.getFileName(), () -> confirmDiscardThen(() -> openPath(p)));
            if (++shown >= 5) break;
        }
        fileMenu.addSeparator();
        fileMenu.addItem(Icons.FLOPPY, "c-emerald5", I18n.bind("file.save"), this::save, false, false);
        fileMenu.addItem(Icons.FLOPPY, "c-text2", I18n.bind("file.saveAs"), this::saveAs, false, false);
        fileMenu.addSeparator();
        fileMenu.addItem(Icons.EXPORT, "c-blue5", I18n.bind("file.export"), this::openExportModal, false, false);
        fileMenu.addSeparator();
        fileMenu.addItem(Icons.GEAR, "c-text2", I18n.bind("file.settings"), this::openSettings, false, false);
        fileMenu.addItem(Icons.XMARK, "c-red", I18n.bind("file.exit"), this::requestExit, true, false);
        javafx.geometry.Point2D p = anchor.localToScreen(0, anchor.getLayoutBounds().getHeight() + 4);
        fileMenu.show(stage, p.getX(), p.getY());
    }

    private void buildCardinalityPopup() {
        Label t = UiKit.text(I18n.bindUpper("card.title"), "text-11", "f700", "c-muted");
        Button x = UiKit.iconButton(Icons.XMARK, 11, "c-faint", "plain-btn");
        x.setOnAction(e -> cardPopup.hide());
        HBox head = new HBox(t, UiKit.spacer(), x);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("card-head");

        GridPane grid = new GridPane();
        grid.setHgap(6);
        grid.setVgap(6);
        String[] vals = {"[0,1]", "[1,1]", "[0,N]", "[1,N]"};
        for (int i = 0; i < vals.length; i++) {
            final String v = vals[i];
            Button b = new Button(v);
            b.getStyleClass().add("card-btn");
            b.setFocusTraversable(false);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> {
                if (cardEdgeId != null) model.setCardinality(cardEdgeId, v);
                cardPopup.hide();
            });
            GridPane.setHgrow(b, javafx.scene.layout.Priority.ALWAYS);
            grid.add(b, i % 2, i / 2);
        }
        javafx.scene.layout.ColumnConstraints cc = new javafx.scene.layout.ColumnConstraints();
        cc.setPercentWidth(50);
        grid.getColumnConstraints().addAll(cc, cc);

        Button del = UiKit.button(UiKit.row(6, UiKit.icon(Icons.TRASH, 10, "c-red"),
                UiKit.text(I18n.bind("card.delete"), "text-11", "f500", "c-red")), "plain-btn", "card-del");
        del.setOnAction(e -> {
            if (cardEdgeId != null) model.deleteEdge(cardEdgeId);
            cardPopup.hide();
        });

        VBox box = new VBox(10, head, grid, del);
        box.getStyleClass().add("card-popover");
        box.setPrefWidth(192);
        box.setMinWidth(192);
        box.setMaxWidth(192);
        ThemeManager.register(box);
        cardPopup.getContent().add(box);
        cardPopup.setAutoHide(true);
        cardPopup.setConsumeAutoHidingEvents(false);
    }

    private void buildUmlPopup() {
        Label t = UiKit.text(I18n.bindUpper("card.uml.title"), "text-11", "f700", "c-muted");
        Button x = UiKit.iconButton(Icons.XMARK, 11, "c-faint", "plain-btn");
        x.setOnAction(e -> umlPopup.hide());
        HBox head = new HBox(t, UiKit.spacer(), x);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("card-head");

        VBox kinds = new VBox(2);
        for (LinkKind k : LinkKind.umlKinds()) {
            Label tx = UiKit.text(I18n.bind("uml." + k.key()), "text-12", "f500", "c-text2");
            Button b = UiKit.button(tx, "uml-kind-btn");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> {
                if (cardEdgeId != null) model.setEdgeKind(cardEdgeId, k);
                umlPopup.hide();
            });
            umlKindButtons.put(k, b);
            kinds.getChildren().add(b);
        }

        Button custom = UiKit.button(UiKit.row(6, UiKit.icon(Icons.UML_LINK, 10, "c-blue5"),
                UiKit.text(I18n.bind("card.uml.custom"), "text-11", "f500", "c-text2")), "plain-btn", "card-del");
        custom.setOnAction(e -> {
            String id = cardEdgeId;
            umlPopup.hide();
            ErEdge ed = id == null ? null : model.getProject().findEdge(id);
            if (ed == null) return;
            modals.show(Dialogs.editLabel(ed.getCardinality(), v -> model.setCardinality(id, v), modals::hide), modals::hide);
        });
        Button reverse = UiKit.button(UiKit.row(6, UiKit.icon(Icons.SWAP, 10, "c-purple"),
                UiKit.text(I18n.bind("card.uml.reverse"), "text-11", "f500", "c-text2")), "plain-btn", "card-del");
        reverse.setOnAction(e -> {
            if (cardEdgeId != null) model.reverseEdge(cardEdgeId);
            umlPopup.hide();
        });
        Button del = UiKit.button(UiKit.row(6, UiKit.icon(Icons.TRASH, 10, "c-red"),
                UiKit.text(I18n.bind("card.delete"), "text-11", "f500", "c-red")), "plain-btn", "card-del");
        del.setOnAction(e -> {
            if (cardEdgeId != null) model.deleteEdge(cardEdgeId);
            umlPopup.hide();
        });

        VBox box = new VBox(10, head, kinds, custom, reverse, del);
        box.getStyleClass().add("card-popover");
        box.setPrefWidth(220);
        box.setMinWidth(220);
        box.setMaxWidth(220);
        ThemeManager.register(box);
        umlPopup.getContent().add(box);
        umlPopup.setAutoHide(true);
        umlPopup.setConsumeAutoHidingEvents(false);
    }

    /** Evidenzia nel popover il tipo di collegamento attuale. */
    private void refreshUmlPopup(ErEdge e) {
        for (Map.Entry<LinkKind, Button> en : umlKindButtons.entrySet()) {
            en.getValue().getStyleClass().remove("uml-kind-on");
            if (en.getKey() == e.getKind()) en.getValue().getStyleClass().add("uml-kind-on");
        }
    }

    private void closePopups() {
        objectMenu.hide();
        canvasMenu.hide();
        fileMenu.hide();
        umlMenu.hide();
        cardPopup.hide();
        umlPopup.hide();
    }

    private final class CanvasHooks implements EditorCanvas.Hooks {
        public void closePopups() { MainView.this.closePopups(); }
        public void showObjectMenu(double x, double y) { objectMenu.show(stage, x, y); }
        public void showCanvasMenu(double x, double y) { canvasMenu.show(stage, x, y); }
        public void showCardinality(String edgeId, double x, double y) {
            cardEdgeId = edgeId;
            ErEdge ed = model.getProject().findEdge(edgeId);
            if (ed != null && ed.isUml()) {
                refreshUmlPopup(ed);
                umlPopup.show(stage, x + 8, y + 8);
            } else {
                cardPopup.show(stage, x + 8, y + 8);
            }
        }
        public void selectionFinished() {
            if (model.singleSelectedId() != null) setPanelOpen(true);
        }
        public void viewChanged() { zoomText.setText(Math.round(canvas.getZoom() * 100) + "%"); }
    }

    // ====================================================================== tastiera
    private void onKey(KeyEvent e) {
        KeyCode c = e.getCode();
        if (modals.isShowing()) {
            if (c == KeyCode.ESCAPE && modals.handleEscape()) e.consume();
            return;
        }
        boolean inText = scene.getFocusOwner() instanceof TextInputControl;

        if (e.isShortcutDown()) {
            switch (c) {
                case S: if (e.isShiftDown()) saveAs(); else save(); e.consume(); return;
                case O: openDialog(); e.consume(); return;
                case N: newProject(); e.consume(); return;
                case E: openExportModal(); e.consume(); return;
                case COMMA: openSettings(); e.consume(); return;
                default: break;
            }
            if (inText) return;
            switch (c) {
                case Z: if (e.isShiftDown()) model.redo(); else model.undo(); e.consume(); break;
                case Y: model.redo(); e.consume(); break;
                case C: model.copy(); e.consume(); break;
                case X: model.cut(); e.consume(); break;
                case V: model.paste(canvas.getCursorWorldX(), canvas.getCursorWorldY()); e.consume(); break;
                case D: model.duplicateSelected(); e.consume(); break;
                default: break;
            }
            return;
        }
        if (c == KeyCode.ESCAPE) {
            setPanelOpen(false);
            closePopups();
            model.setConnectMode(false);
            e.consume();
            return;
        }
        if (inText) return;
        if (c == KeyCode.DELETE || c == KeyCode.BACK_SPACE) { model.deleteSelected(); e.consume(); }
        else if (c == KeyCode.LEFT) { model.undo(); e.consume(); }
        else if (c == KeyCode.RIGHT) { model.redo(); e.consume(); }
    }

    // ====================================================================== file
    private void confirmDiscardThen(Runnable proceed) {
        if (!model.isDirty()) { proceed.run(); return; }
        modals.show(Dialogs.confirm(I18n.bind("dirty.title"), I18n.format("dirty.msg", displayName()),
                new Dialogs.Btn(I18n.bind("dirty.cancel"), "secondary", modals::hide),
                new Dialogs.Btn(I18n.bind("dirty.discard"), "danger", () -> { modals.hide(); proceed.run(); }),
                new Dialogs.Btn(I18n.bind("dirty.save"), "primary", () -> {
                    modals.hide();
                    if (save()) proceed.run();
                })), modals::hide);
    }

    private void newProject() {
        confirmDiscardThen(() -> {
            model.newProject();
            canvas.resetView();
            deleteRecovery();
        });
    }

    private void confirmClear() {
        modals.show(Dialogs.confirm(I18n.bind("clear.title"), I18n.get("clear.msg"),
                new Dialogs.Btn(I18n.bind("common.cancel"), "secondary", modals::hide),
                new Dialogs.Btn(I18n.bind("clear.confirm"), "danger", () -> { modals.hide(); model.clearAll(); })), modals::hide);
    }

    private Path startDir(String saved, Path fallback) {
        if (saved != null && !saved.isEmpty() && Files.isDirectory(Path.of(saved))) return Path.of(saved);
        try { Files.createDirectories(fallback); } catch (IOException ignored) { /* si usa la cartella predefinita del sistema */ }
        return Files.isDirectory(fallback) ? fallback : null;
    }

    private FileChooser chooser(String titleKey, Path dir) {
        FileChooser fc = new FileChooser();
        fc.setTitle(I18n.get(titleKey));
        if (dir != null) fc.setInitialDirectory(dir.toFile());
        return fc;
    }

    private void openDialog() {
        confirmDiscardThen(() -> {
            FileChooser fc = chooser("dlg.open", startDir(settings.getLastOpenDir(), AppPaths.projectsDir()));
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter(I18n.get("filter.all"), "*.erm", "*.json", "*.xml"),
                    new FileChooser.ExtensionFilter(I18n.get("filter.erm"), "*.erm"),
                    new FileChooser.ExtensionFilter("JSON", "*.json"),
                    new FileChooser.ExtensionFilter("XML", "*.xml"));
            File f = fc.showOpenDialog(stage);
            if (f != null) openPath(f.toPath());
        });
    }

    private void openPath(Path p) {
        try {
            String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
            Project proj;
            boolean native_ = name.endsWith("." + AppPaths.PROJECT_EXT);
            if (name.endsWith(".xml")) proj = XmlImporter.fromXml(Files.readString(p));
            else proj = FileIO.readProject(p);
            proj.setName(FileIO.baseName(p));
            // json/xml sono formati di importazione: il progetto resta "non salvato" finche' non lo si salva come .erm
            model.load(proj, native_ ? p : null, !native_);
            canvas.resetView();
            if (native_) {
                settings.addRecent(p);
                settings.setLastOpenDir(p.toAbsolutePath().getParent().toString());
                settings.save();
            }
            if (!native_) modals.toast(I18n.format("toast.imported", p.getFileName()));
        } catch (IOException | IllegalArgumentException ex) {
            AppLog.error("Apertura non riuscita: " + p, ex);
            showError(I18n.format("err.open", ex.getMessage()));
        }
    }

    /** @return true se il progetto e' stato salvato */
    private boolean save() {
        Path f = model.getFile();
        if (f == null) return saveAs();
        return writeProject(f);
    }

    private boolean saveAs() {
        FileChooser fc = chooser("dlg.saveAs", startDir(settings.getLastOpenDir(), AppPaths.projectsDir()));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(I18n.get("filter.erm"), "*.erm"));
        fc.setInitialFileName(FileIO.safeFileName(model.getFile() != null ? displayName()
                : (model.getProject().getName().isEmpty() ? I18n.get("untitled") : model.getProject().getName())) + ".erm");
        File f = fc.showSaveDialog(stage);
        if (f == null) return false;
        return writeProject(withExt(f.toPath(), "erm"));
    }

    private boolean writeProject(Path p) {
        try {
            model.getProject().setName(FileIO.baseName(p));
            FileIO.writeProject(p, model.getProject());
            model.setFile(p);
            model.markClean();
            settings.addRecent(p);
            settings.setLastOpenDir(p.toAbsolutePath().getParent().toString());
            settings.save();
            deleteRecovery();
            modals.toast(I18n.format("toast.saved", p.getFileName()));
            return true;
        } catch (IOException ex) {
            AppLog.error("Salvataggio non riuscito: " + p, ex);
            showError(I18n.format("err.save", ex.getMessage()));
            return false;
        }
    }

    private static Path withExt(Path p, String ext) {
        String n = p.getFileName().toString();
        if (n.toLowerCase(Locale.ROOT).endsWith("." + ext)) return p;
        return p.resolveSibling(n + "." + ext);
    }

    private void deleteRecovery() {
        try { Files.deleteIfExists(AppPaths.recoveryFile()); } catch (IOException ignored) { /* nessun problema */ }
    }

    // ---------------------------------------------------------------- esporta
    private void openExportModal() {
        Dialogs.ExportActions a = new Dialogs.ExportActions() {
            public void jpg() { doExport("jpg"); }
            public void png() { doExport("png"); }
            public void svg() { doExport("svg"); }
            public void json() { doExport("json"); }
            public void xml() { doExport("xml"); }
            public void project() { doExport("erm"); }
        };
        modals.show(Dialogs.export(a, modals::hide), modals::hide);
    }

    private void doExport(String kind) {
        boolean image = kind.equals("jpg") || kind.equals("png") || kind.equals("svg");
        if (image && model.getProject().getNodes().isEmpty()) {
            modals.hide();
            showError(I18n.get("err.emptyDiagram"));
            return;
        }
        modals.hide();
        FileChooser fc = chooser("dlg.export", startDir(settings.getLastExportDir(), AppPaths.exportsDir()));
        String ext = kind;
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(kind.toUpperCase(Locale.ROOT), "*." + ext));
        String base = model.getFile() != null ? displayName()
                : (model.getProject().getName().isEmpty() ? I18n.get("untitled") : model.getProject().getName());
        fc.setInitialFileName(FileIO.safeFileName(base) + "." + ext);
        File f = fc.showSaveDialog(stage);
        if (f == null) return;
        Path p = withExt(f.toPath(), ext);
        try {
            Project pr = model.getProject();
            String empty = I18n.get("canvas.noAttrs");
            switch (kind) {
                case "jpg": ImageExporter.export(pr, empty, p, true); break;
                case "png": ImageExporter.export(pr, empty, p, false); break;
                case "svg": FileIO.writeText(p, SvgExporter.export(pr, FxTextMeasurer.INSTANCE, empty)); break;
                case "json": FileIO.writeText(p, ProjectCodec.toJson(pr)); break;
                case "xml": FileIO.writeText(p, XmlExporter.export(pr)); break;
                default: FileIO.writeProject(p, pr); break;
            }
            settings.setLastExportDir(p.toAbsolutePath().getParent().toString());
            settings.save();
            modals.toast(I18n.format("toast.exported", p.getFileName()));
        } catch (IOException | RuntimeException ex) {
            AppLog.error("Esportazione non riuscita: " + p, ex);
            showError(I18n.format("err.export", ex.getMessage()));
        }
    }

    // ====================================================================== dialoghi
    private void openResize() {
        String id = model.singleSelectedId();
        if (id == null) return;
        modals.show(Dialogs.resize(model, canvas, id, modals::hide), modals::hide);
    }

    private void openSettings() {
        Dialogs.SettingsActions a = new Dialogs.SettingsActions() {
            public void theme(boolean dark) { applyTheme(dark); }
            public void language(String code) {
                settings.setLanguage(code);
                I18n.setLanguage(code);
                settings.save();
            }
            public void autosaveChanged() { settings.save(); restartAutosave(); }
            public void openFolder(Path p) { MainView.this.openFolder(p); }
        };
        modals.show(Dialogs.settings(settings, a, modals::hide), modals::hide);
    }

    private void openFolder(Path p) {
        try {
            Files.createDirectories(p);
            hostServices.showDocument(p.toUri().toString());
        } catch (IOException | RuntimeException ex) {
            AppLog.error("Impossibile aprire la cartella " + p, ex);
            showError(I18n.format("err.folder", p.toString()));
        }
    }

    private void showError(String msg) {
        modals.show(Dialogs.confirm(I18n.bind("common.error"), msg,
                new Dialogs.Btn(I18n.bind("common.ok"), "primary", modals::hide)), modals::hide);
    }

    // ====================================================================== autosave / uscita
    private void restartAutosave() {
        if (autosave != null) autosave.stop();
        autosave = null;
        if (!settings.isAutosaveEnabled()) return;
        autosave = new Timeline(new KeyFrame(Duration.minutes(settings.getAutosaveMinutes()), e -> autosaveTick()));
        autosave.setCycleCount(Animation.INDEFINITE);
        autosave.play();
    }

    private void autosaveTick() {
        if (!model.isDirty()) return;
        try {
            Path f = model.getFile();
            if (f != null) {
                FileIO.writeProject(f, model.getProject());
                model.markClean();
            } else {
                Files.createDirectories(AppPaths.autosaveDir());
                FileIO.writeProject(AppPaths.recoveryFile(), model.getProject());
            }
            modals.toast(I18n.get("toast.autosaved"));
        } catch (IOException ex) {
            AppLog.error("Salvataggio automatico non riuscito", ex);
        }
    }

    private void requestExit() {
        confirmDiscardThen(() -> {
            deleteRecovery();
            settings.save();
            Platform.exit();
        });
    }
}
