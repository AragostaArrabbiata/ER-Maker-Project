package com.ermaker.ui;

import com.ermaker.service.I18n;
import com.ermaker.update.ReleaseInfo;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.Locale;

/** Finestra "Aggiornamento disponibile": note di rilascio, pulsante "Aggiorna ora", avanzamento del download, errori. */
final class UpdateDialog {

    interface Actions {
        void install();
        void cancelDownload();
        void openPage();
        void close();
    }

    private final VBox card = Dialogs.card(480);
    private final VBox body = new VBox(14);
    private final ReleaseInfo release;
    private final String currentVersion;
    private final String manualHintKey;      // null = aggiornamento automatico possibile
    private final Actions act;

    private ProgressBar bar;
    private Label progressText;

    UpdateDialog(ReleaseInfo release, String currentVersion, String manualHintKey, Actions act) {
        this.release = release;
        this.currentVersion = currentVersion;
        this.manualHintKey = manualHintKey;
        this.act = act;
        card.getChildren().addAll(Dialogs.header(Icons.DOWNLOAD, "c-blue5", I18n.bind("update.title"), act::close), body);
        showInfo();
    }

    Node node() { return card; }

    // ------------------------------------------------------------------ schermate
    void showInfo() {
        Label versions = UiKit.text(I18n.format("update.versions", currentVersion, release.version().toString()), "text-12", "f600", "c-text");
        versions.setWrapText(true);

        Label notes = new Label(cleanNotes(release.notes()));
        notes.getStyleClass().addAll("text-12", "c-text2");
        notes.setWrapText(true);
        notes.setMaxWidth(Double.MAX_VALUE);
        ScrollPane sp = new ScrollPane(notes);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.getStyleClass().add("clear-scroll");
        sp.setPrefViewportHeight(150);
        sp.setMaxHeight(190);
        VBox notesBox = new VBox(6, UiKit.text(I18n.bind("update.notes"), "text-11", "f500", "c-muted"), sp);
        notesBox.getStyleClass().add("update-notes");

        Label hint = UiKit.text(I18n.bind(manualHintKey == null ? "update.restart.note" : manualHintKey), "text-11", "c-muted");
        hint.setWrapText(true);
        hint.setMaxWidth(Double.MAX_VALUE);

        // link alla pagina della Release su GitHub sempre disponibile (se l'aggiornamento e' solo manuale c'e' gia' "Apri la pagina di download")
        HBox buttons = manualHintKey == null
                ? buttons(new Dialogs.Btn(I18n.bind("update.github"), "secondary", act::openPage),
                        new Dialogs.Btn(I18n.bind("update.later"), "secondary", act::close),
                        new Dialogs.Btn(I18n.bind("update.now"), "primary", act::install))
                : buttons(new Dialogs.Btn(I18n.bind("update.later"), "secondary", act::close),
                        new Dialogs.Btn(I18n.bind("update.open"), "primary", act::openPage));
        body.getChildren().setAll(versions, notesBox, hint, buttons);
    }

    void showProgress() {
        bar = new ProgressBar(ProgressIndicator.INDETERMINATE_PROGRESS);
        bar.setMaxWidth(Double.MAX_VALUE);
        progressText = UiKit.text(I18n.bind("update.downloading"), "text-12", "c-text2");
        body.getChildren().setAll(progressText, bar,
                buttons(new Dialogs.Btn(I18n.bind("common.cancel"), "secondary", act::cancelDownload)));
    }

    /** @param total byte totali, -1 se non noti */
    void setProgress(long done, long total) {
        if (bar == null) return;
        if (total > 0) {
            bar.setProgress(Math.min(1.0, (double) done / total));
            progressText.textProperty().unbind();
            progressText.setText(I18n.get("update.downloading") + "  " + mb(done) + " / " + mb(total));
        } else {
            progressText.textProperty().unbind();
            progressText.setText(I18n.get("update.downloading") + "  " + mb(done));
        }
    }

    void showInstalling() {
        bar = new ProgressBar(ProgressIndicator.INDETERMINATE_PROGRESS);
        bar.setMaxWidth(Double.MAX_VALUE);
        body.getChildren().setAll(UiKit.text(I18n.bind("update.installing"), "text-12", "c-text2"), bar);
    }

    void showError(String message) {
        Label msg = UiKit.text(I18n.format("update.error", message), "text-12", "c-red");
        msg.setWrapText(true);
        msg.setMaxWidth(Double.MAX_VALUE);
        body.getChildren().setAll(msg, buttons(
                new Dialogs.Btn(I18n.bind("common.cancel"), "secondary", act::close),
                new Dialogs.Btn(I18n.bind("update.open"), "secondary", act::openPage),
                new Dialogs.Btn(I18n.bind("update.retry"), "primary", act::install)));
    }

    // ------------------------------------------------------------------ utilita'
    private static HBox buttons(Dialogs.Btn... btns) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_RIGHT);
        for (Dialogs.Btn b : btns) row.getChildren().add(Dialogs.styled(b));
        return row;
    }

    private static String mb(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
    }

    /** Le note di GitHub sono in Markdown: si tolgono i simboli piu' vistosi per mostrarle come testo semplice. */
    static String cleanNotes(String md) {
        if (md == null || md.isBlank()) return I18n.get("update.notes.none");
        StringBuilder sb = new StringBuilder();
        for (String line : md.replace("\r", "").split("\n")) {
            String l = line.strip();
            if (l.startsWith("<!--") || l.matches("^[-_*]{3,}$")) continue;
            l = l.replaceFirst("^#{1,6}\\s*", "");
            l = l.replaceFirst("^[*-]\\s+", "\u2022 ");
            l = l.replaceAll("\\[([^\\]]+)]\\([^)]*\\)", "$1");       // [testo](indirizzo) -> testo
            l = l.replace("**", "").replace("__", "").replace("`", "");
            sb.append(l).append('\n');
        }
        String out = sb.toString().strip().replaceAll("\n{3,}", "\n\n");
        if (out.length() > 4000) out = out.substring(0, 4000) + "\u2026";
        return out.isEmpty() ? I18n.get("update.notes.none") : out;
    }

}
