package com.ermaker.ui;

import com.ermaker.core.EditorModel;
import com.ermaker.model.ErAttribute;
import com.ermaker.model.ErNode;
import com.ermaker.model.NodeType;
import com.ermaker.service.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.HashMap;
import java.util.Map;

/** Pannello "Proprieta' Elemento" (320 px, a destra). */
public final class PropertiesPanel extends VBox {
    private final EditorModel model;

    private final VBox noSelection = new VBox(8);
    private final VBox form = new VBox(16);
    private final TextField typeField = new TextField();
    private final TextField nameField = new TextField();
    private final Label attrTitle = new Label();
    private final VBox attrList = new VBox(8);
    private final Label addText = new Label();
    private final Label legend = new Label();
    private final Label methodTitle = new Label();
    private final VBox methodList = new VBox(8);
    private final VBox methodSection = new VBox(12);
    private final Map<String, TextField> attrFields = new HashMap<>();
    private String methodSignature = "";

    private String shownNodeId;
    private String attrSignature = "";
    private boolean updating;
    private String nameAtFocus = "";
    private boolean forceRebuild;

    public PropertiesPanel(EditorModel model, Runnable onClose) {
        this.model = model;
        getStyleClass().add("props-panel");
        setPrefWidth(320);
        setMinWidth(320);
        setMaxWidth(320);

        // ---- intestazione
        Label sliders = UiKit.icon(Icons.SLIDERS, 14, "c-blue5");
        Label title = UiKit.text(I18n.bind("panel.title"), "props-title");
        Button close = UiKit.iconButton(Icons.XMARK, 16, "c-faint", "plain-btn", "close-btn");
        close.setOnAction(e -> onClose.run());
        UiKit.tip(close, "panel.close.tip");
        HBox header = new HBox(8, sliders, title, UiKit.spacer(), close);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("props-header");

        // ---- nessuna selezione
        Label hand = UiKit.icon(Icons.HAND_POINTER, 30, "c-faint");
        hand.setOpacity(0.5);
        Label msg = UiKit.text(I18n.bind("panel.empty"), "text-12", "c-faint");
        msg.setWrapText(true);
        msg.setTextAlignment(TextAlignment.CENTER);
        msg.setAlignment(Pos.CENTER);
        noSelection.setAlignment(Pos.TOP_CENTER);
        noSelection.setPadding(new Insets(48, 0, 48, 0));
        noSelection.getChildren().addAll(hand, msg);

        // ---- form
        typeField.setEditable(false);
        typeField.setFocusTraversable(false);
        typeField.getStyleClass().addAll("er-input", "er-input-readonly");
        VBox typeBox = new VBox(4, UiKit.text(I18n.bind("panel.type"), "text-11", "f500", "c-muted"), typeField);

        nameField.getStyleClass().add("er-input");
        VBox nameBox = new VBox(4, UiKit.text(I18n.bind("panel.name"), "text-12", "f500", "c-text2"), nameField);

        addText.getStyleClass().addAll("text-11", "f500", "c-white");
        addText.textProperty().bind(I18n.bind("panel.addAttr"));
        Button add = UiKit.button(UiKit.row(4, UiKit.icon(Icons.PLUS, 10, "c-white"), addText), "btn-blue-small");
        attrTitle.getStyleClass().addAll("text-12", "f700", "c-text2");
        HBox attrHeader = new HBox(attrTitle, UiKit.spacer(), add);
        attrHeader.setAlignment(Pos.CENTER_LEFT);
        legend.getStyleClass().addAll("text-10", "c-faint");
        legend.textProperty().bind(I18n.bind("panel.legend"));
        legend.setWrapText(true);
        legend.setMaxWidth(Double.MAX_VALUE);

        ScrollPane attrScroll = new ScrollPane(attrList);
        attrScroll.setFitToWidth(true);
        attrScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        attrScroll.setMaxHeight(256);
        attrScroll.getStyleClass().add("clear-scroll");
        attrScroll.setFocusTraversable(false);
        attrList.setPadding(new Insets(0, 4, 0, 0));

        VBox attrSection = new VBox(12, attrHeader, legend, attrScroll);
        attrSection.getStyleClass().add("props-section");

        // ---- metodi (solo classi UML)
        methodTitle.getStyleClass().addAll("text-12", "f700", "c-text2");
        methodTitle.textProperty().bind(I18n.bind("panel.methods"));
        Button addMeth = UiKit.button(UiKit.row(4, UiKit.icon(Icons.PLUS, 10, "c-white"),
                UiKit.text(I18n.bind("panel.addMethod"), "text-11", "f500", "c-white")), "btn-blue-small");
        HBox methHeader = new HBox(methodTitle, UiKit.spacer(), addMeth);
        methHeader.setAlignment(Pos.CENTER_LEFT);
        ScrollPane methScroll = new ScrollPane(methodList);
        methScroll.setFitToWidth(true);
        methScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        methScroll.setMaxHeight(256);
        methScroll.getStyleClass().add("clear-scroll");
        methScroll.setFocusTraversable(false);
        methodList.setPadding(new Insets(0, 4, 0, 0));
        methodSection.getChildren().addAll(methHeader, methScroll);
        methodSection.getStyleClass().add("props-section");

        Button del = UiKit.button(UiKit.row(8, UiKit.icon(Icons.TRASH_CAN, 12, "c-red"),
                UiKit.text(I18n.bind("panel.delete"), "text-12", "f600", "c-red")), "btn-danger-wide");
        del.setMaxWidth(Double.MAX_VALUE);
        del.getGraphic().setMouseTransparent(true);
        VBox delBox = new VBox(del);
        delBox.getStyleClass().add("props-section-top");
        delBox.setPadding(new Insets(16, 0, 0, 0));

        form.getChildren().addAll(typeBox, nameBox, attrSection, methodSection, delBox);

        VBox content = new VBox(16, noSelection, form);
        content.setPadding(new Insets(16));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("clear-scroll");
        scroll.setFocusTraversable(false);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(header, scroll);

        // ---- azioni
        add.setOnAction(e -> { if (shownNodeId != null) model.addAttribute(shownNodeId); });
        addMeth.setOnAction(e -> { if (shownNodeId != null) model.addMethod(shownNodeId); });
        del.setOnAction(e -> model.deleteSelected());

        nameField.textProperty().addListener((o, a, b) -> {
            if (!updating && shownNodeId != null) model.renameNode(shownNodeId, b, false);
        });
        nameField.focusedProperty().addListener((o, was, now) -> {
            if (now) nameAtFocus = nameField.getText();
            else if (shownNodeId != null && !nameField.getText().equals(nameAtFocus)) model.commitChange();
        });
        nameField.setOnAction(e -> {
            if (shownNodeId != null && !nameField.getText().equals(nameAtFocus)) {
                model.commitChange();
                nameAtFocus = nameField.getText();
            }
        });

        model.addListener(this::refresh);
        I18n.localeProperty().addListener((o, a, b) -> { forceRebuild = true; refresh(); });
        refresh();
    }

    // ------------------------------------------------------------- refresh
    private void refresh() {
        ErNode n = model.singleSelectedNode();
        boolean has = n != null;
        noSelection.setVisible(!has);
        noSelection.setManaged(!has);
        form.setVisible(has);
        form.setManaged(has);
        if (!has) {
            shownNodeId = null;
            attrSignature = "";
            methodSignature = "";
            return;
        }
        boolean cls = n.getType() == NodeType.CLASS;
        String typeKey = cls ? "panel.type.class" : (n.getType() == NodeType.ENTITY ? "panel.type.entity" : "panel.type.relationship");
        typeField.setText(I18n.get(typeKey).toUpperCase(I18n.localeProperty().get()));
        attrTitle.setText(I18n.get(cls ? "panel.fields"
                : (n.getType() == NodeType.ENTITY ? "panel.attrs.entity" : "panel.attrs.relationship")));
        addText.textProperty().unbind();
        addText.textProperty().bind(I18n.bind(cls ? "panel.addField" : "panel.addAttr"));
        legend.textProperty().unbind();
        legend.textProperty().bind(I18n.bind(cls ? "panel.legend.class" : "panel.legend"));
        methodSection.setVisible(cls);
        methodSection.setManaged(cls);

        if (forceRebuild || !n.getId().equals(shownNodeId)) {
            shownNodeId = n.getId();
            updating = true;
            nameField.setText(n.getName());
            updating = false;
            rebuildAttributes(n);
            rebuildMethods(n);
            forceRebuild = false;
        } else {
            if (!nameField.isFocused() && !nameField.getText().equals(n.getName())) {
                updating = true;
                nameField.setText(n.getName());
                updating = false;
            }
            if (!signature(n).equals(attrSignature)) {
                rebuildAttributes(n);
            } else {
                syncFields(n.getAttributes());
            }
            if (!methodsSignature(n).equals(methodSignature)) {
                rebuildMethods(n);
            } else {
                syncFields(n.getMethods());
            }
        }
    }

    private void syncFields(java.util.List<ErAttribute> list) {
        for (ErAttribute a : list) {
            TextField tf = attrFields.get(a.getId());
            if (tf != null && !tf.isFocused() && !tf.getText().equals(a.getName())) tf.setText(a.getName());
        }
    }

    private static String methodsSignature(ErNode n) {
        StringBuilder sb = new StringBuilder(n.getId());
        for (ErAttribute a : n.getMethods()) sb.append('|').append(a.getId());
        return sb.toString();
    }

    private static boolean isMethodId(ErNode n, String id) {
        for (ErAttribute m : n.getMethods()) if (m.getId().equals(id)) return true;
        return false;
    }

    private void rebuildMethods(ErNode n) {
        methodSignature = methodsSignature(n);
        methodList.getChildren().clear();
        if (n.getMethods().isEmpty()) {
            methodList.getChildren().add(UiKit.text(I18n.get("panel.noMethods"), "text-11", "c-faint", "italic"));
            return;
        }
        for (ErAttribute a : n.getMethods()) methodList.getChildren().add(memberRow(n.getId(), a, false));
    }

    /** Riga di una variabile/metodo di classe: campo di testo + pulsante elimina (niente PK). */
    private HBox memberRow(String nodeId, ErAttribute a, boolean withPk) {
        final String attrId = a.getId();
        TextField tf = new TextField(a.getName());
        tf.getStyleClass().add("attr-input");
        HBox.setHgrow(tf, Priority.ALWAYS);
        tf.setOnAction(e -> model.renameAttribute(nodeId, attrId, tf.getText()));
        tf.focusedProperty().addListener((o, was, now) -> {
            if (!now) model.renameAttribute(nodeId, attrId, tf.getText());
        });
        attrFields.put(attrId, tf);
        Button rm = UiKit.iconButton(Icons.XMARK, 12, "c-red5", "plain-btn", "pk-btn");
        rm.setOnAction(e -> model.removeAttribute(nodeId, attrId));
        HBox row = new HBox(4, tf, rm);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("attr-row");
        return row;
    }

    private static String signature(ErNode n) {
        StringBuilder sb = new StringBuilder(n.getId());
        for (ErAttribute a : n.getAttributes()) sb.append('|').append(a.getId()).append(a.isPk() ? 'P' : 'n');
        return sb.toString();
    }

    private void rebuildAttributes(ErNode n) {
        attrSignature = signature(n);
        attrList.getChildren().clear();
        attrFields.keySet().removeIf(k -> !isMethodId(n, k));
        if (n.getAttributes().isEmpty()) {
            attrList.getChildren().add(UiKit.text(I18n.get(n.getType() == NodeType.CLASS ? "panel.noFields" : "panel.noAttrs"),
                    "text-11", "c-faint", "italic"));
            return;
        }
        if (n.getType() == NodeType.CLASS) {
            for (ErAttribute a : n.getAttributes()) attrList.getChildren().add(memberRow(n.getId(), a, false));
            return;
        }
        final String nodeId = n.getId();
        for (ErAttribute a : n.getAttributes()) {
            final String attrId = a.getId();
            Label dot = a.isPk() ? UiKit.icon(Icons.CIRCLE, 12, "c-pk") : UiKit.iconRegular(Icons.CIRCLE, 12, "c-faint");
            Button pk = UiKit.button(dot, "plain-btn", "pk-btn");
            UiKit.tip(pk, "panel.pk.tip");
            pk.setOnAction(e -> model.toggleAttributePk(nodeId, attrId));

            TextField tf = new TextField(a.getName());
            tf.getStyleClass().add("attr-input");
            HBox.setHgrow(tf, Priority.ALWAYS);
            tf.setOnAction(e -> model.renameAttribute(nodeId, attrId, tf.getText()));
            tf.focusedProperty().addListener((o, was, now) -> {
                if (!now) model.renameAttribute(nodeId, attrId, tf.getText());
            });
            attrFields.put(attrId, tf);

            Button rm = UiKit.iconButton(Icons.XMARK, 12, "c-red5", "plain-btn", "pk-btn");
            rm.setOnAction(e -> model.removeAttribute(nodeId, attrId));

            HBox row = new HBox(4, pk, tf, rm);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("attr-row");
            attrList.getChildren().add(row);
        }
    }

    /** Sposta il focus sul campo nome (utile dopo la creazione di un elemento). */
    public void focusName() { nameField.requestFocus(); nameField.selectAll(); }

    public Region asRegion() { return this; }
}
