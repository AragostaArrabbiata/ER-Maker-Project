package com.ermaker.ui;

import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** Livello sopra la finestra per finestre di dialogo (sfondo scuro semitrasparente) e notifiche. */
public final class ModalHost extends StackPane {
    private final Region backdrop = new Region();
    private final StackPane card = new StackPane();
    private final StackPane dialogLayer = new StackPane();
    private Runnable onEscape;
    private PauseTransition toastTimer;
    private final Label toast = new Label();

    public ModalHost() {
        setPickOnBounds(false);
        backdrop.getStyleClass().add("modal-backdrop");
        dialogLayer.getChildren().addAll(backdrop, card);
        dialogLayer.setVisible(false);
        dialogLayer.setManaged(false);
        card.setPickOnBounds(false);
        card.setAlignment(Pos.CENTER);
        StackPane.setAlignment(card, Pos.CENTER);

        toast.getStyleClass().add("toast");
        toast.setVisible(false);
        toast.setMouseTransparent(true);
        StackPane.setAlignment(toast, Pos.BOTTOM_CENTER);
        StackPane.setMargin(toast, new javafx.geometry.Insets(0, 0, 28, 0));
        getChildren().addAll(dialogLayer, toast);
    }

    public boolean isShowing() { return dialogLayer.isVisible(); }

    /** @param escape azione eseguita premendo ESC (null = ESC non chiude) */
    public void show(Node content, Runnable escape) {
        card.getChildren().setAll(content);
        onEscape = escape;
        dialogLayer.setManaged(true);
        dialogLayer.setVisible(true);
        content.requestFocus();
    }

    public void hide() {
        dialogLayer.setVisible(false);
        dialogLayer.setManaged(false);
        card.getChildren().clear();
        onEscape = null;
    }

    /** Gestisce ESC; restituisce true se c'e' un dialogo aperto (l'evento va consumato). */
    public boolean handleEscape() {
        if (!isShowing()) return false;
        if (onEscape != null) onEscape.run();
        return true;
    }

    public void toast(String message) {
        toast.setText(message);
        toast.setVisible(true);
        if (toastTimer != null) toastTimer.stop();
        toastTimer = new PauseTransition(Duration.seconds(2.6));
        toastTimer.setOnFinished(e -> toast.setVisible(false));
        toastTimer.play();
    }
}
