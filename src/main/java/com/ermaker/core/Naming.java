package com.ermaker.core;

/** Nomi predefiniti dei nuovi elementi (dipendono dalla lingua dell'interfaccia). */
public interface Naming {
    String entity(int n);
    String relation(int n);
    String attribute(int n);
    String copySuffix();

    /** Nome predefinito di una nuova classe UML. */
    default String klass(int n) { return "Classe_" + n; }
    /** Testo predefinito di una nuova variabile di classe (il segno "-" lo aggiunge il disegno). */
    default String field(int n) { return "variabile_" + n + " : int"; }
    /** Testo predefinito di un nuovo metodo di classe (il segno "+" lo aggiunge il disegno). */
    default String method(int n) { return "metodo_" + n + "()"; }

    Naming DEFAULT = new Naming() {
        public String entity(int n) { return "Entita_" + n; }
        public String relation(int n) { return "Relazione_" + n; }
        public String attribute(int n) { return "attributo_" + n; }
        public String copySuffix() { return "_copia"; }
    };
}
