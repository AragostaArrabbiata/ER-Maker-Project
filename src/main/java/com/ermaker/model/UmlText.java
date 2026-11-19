package com.ermaker.model;

/** Testo mostrato per variabili e metodi di una classe: il segno di visibilita' viene aggiunto da solo. */
public final class UmlText {
    private UmlText() {}

    /** Segni di visibilita' UML riconosciuti se l'utente li scrive da se': + pubblico, - privato, # protetto, ~ package. */
    private static boolean isSign(char c) { return c == '+' || c == '-' || c == '#' || c == '~'; }

    /**
     * @param text   testo digitato (es. "height : double" oppure "+ id : int")
     * @param method true per i metodi (segno predefinito "+"), false per le variabili (segno predefinito "-")
     */
    public static String display(String text, boolean method) {
        String t = text == null ? "" : text.trim();
        if (!t.isEmpty() && isSign(t.charAt(0))) return t.charAt(0) + " " + t.substring(1).trim();
        return (method ? "+ " : "- ") + t;
    }
}
