package com.ermaker.ui;

import com.ermaker.layout.FontRole;
import com.ermaker.layout.TextMeasurer;
import javafx.scene.text.Text;

import java.util.HashMap;
import java.util.Map;

/** Misura il testo con JavaFX (con cache). */
public final class FxTextMeasurer implements TextMeasurer {
    public static final FxTextMeasurer INSTANCE = new FxTextMeasurer();

    private final Map<String, Double> cache = new HashMap<>();
    private final Text probe = new Text();

    private FxTextMeasurer() {}

    @Override
    public double width(String text, FontRole role) {
        if (text == null || text.isEmpty()) return 0;
        String key = role.ordinal() + "|" + text;
        Double v = cache.get(key);
        if (v != null) return v;
        probe.setFont(Fonts.forRole(role));
        probe.setText(text);
        double w = probe.getLayoutBounds().getWidth();
        if (cache.size() > 4000) cache.clear();
        cache.put(key, w);
        return w;
    }

    /** Da chiamare dopo il caricamento dei font o un cambio che ne altera le metriche. */
    public void clearCache() { cache.clear(); }
}
