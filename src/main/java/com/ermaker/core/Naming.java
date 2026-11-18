package com.ermaker.core;

/** Nomi predefiniti dei nuovi elementi (dipendono dalla lingua dell'interfaccia). */
public interface Naming {
    String entity(int n);
    String relation(int n);
    String attribute(int n);
    String copySuffix();

    Naming DEFAULT = new Naming() {
        public String entity(int n) { return "Entita_" + n; }
        public String relation(int n) { return "Relazione_" + n; }
        public String attribute(int n) { return "attributo_" + n; }
        public String copySuffix() { return "_copia"; }
    };
}
