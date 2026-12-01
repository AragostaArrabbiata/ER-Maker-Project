package com.ermaker;

import javafx.application.Application;

/**
 * Punto di ingresso dell'applicazione (non estende Application: evita l'errore
 * "JavaFX runtime components are missing" quando si avvia da un JAR).
 */
public final class Launcher {
    private Launcher() {}

    public static void main(String[] args) {
        // diagnostica senza finestra (usata dalla build per provare il collegamento a GitHub): --update-selftest
        if (com.ermaker.update.UpdateCli.handle(args)) return;
        Application.launch(App.class, args);
    }
}
