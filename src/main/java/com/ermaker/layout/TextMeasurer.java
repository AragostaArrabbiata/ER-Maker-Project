package com.ermaker.layout;

/** Misura la larghezza del testo. In app e' implementato con JavaFX, nei test con una stima. */
public interface TextMeasurer {
    double width(String text, FontRole role);
}
