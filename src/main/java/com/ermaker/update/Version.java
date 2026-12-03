package com.ermaker.update;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Numero di versione nel formato dei tag delle Release (v3.0.1, 3.1.0, v4.0.0-beta.2).
 * Il confronto segue le regole di semver: 3.0.1 > 3.0.0, e una versione "-beta" e' PIU' VECCHIA della stessa senza suffisso.
 */
public final class Version implements Comparable<Version> {
    private static final Pattern FORMAT =
            Pattern.compile("^[vV]?(\\d+(?:\\.\\d+)*)(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$");

    private final long[] nums;
    private final String pre;     // "" se non e' una pre-release
    private final String text;    // forma normalizzata, senza "v" davanti

    private Version(long[] nums, String pre, String text) {
        this.nums = nums;
        this.pre = pre;
        this.text = text;
    }

    /** @throws IllegalArgumentException se il testo non e' una versione valida */
    public static Version parse(String s) {
        Version v = tryParse(s);
        if (v == null) throw new IllegalArgumentException("Versione non valida: " + s);
        return v;
    }

    /** Come {@link #parse(String)} ma restituisce null se il testo non e' valido. */
    public static Version tryParse(String s) {
        if (s == null) return null;
        Matcher m = FORMAT.matcher(s.trim());
        if (!m.matches()) return null;
        String[] parts = m.group(1).split("\\.");
        long[] nums = new long[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) nums[i] = Long.parseLong(parts[i]);
        } catch (NumberFormatException ex) {
            return null;
        }
        String pre = m.group(2) == null ? "" : m.group(2);
        return new Version(nums, pre, m.group(1) + (pre.isEmpty() ? "" : "-" + pre));
    }

    public boolean isPreRelease() { return !pre.isEmpty(); }

    /** Parte numerica "major.minor.patch" (senza suffisso), per esempio per jpackage che accetta solo numeri. */
    public String core() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < nums.length; i++) sb.append(i == 0 ? "" : ".").append(nums[i]);
        return sb.toString();
    }

    public boolean isNewerThan(Version other) { return compareTo(other) > 0; }

    @Override
    public int compareTo(Version o) {
        int n = Math.max(nums.length, o.nums.length);
        for (int i = 0; i < n; i++) {
            long a = i < nums.length ? nums[i] : 0;
            long b = i < o.nums.length ? o.nums[i] : 0;
            if (a != b) return Long.compare(a, b);
        }
        if (pre.isEmpty() && o.pre.isEmpty()) return 0;
        if (pre.isEmpty()) return 1;       // la versione stabile e' piu' nuova della pre-release
        if (o.pre.isEmpty()) return -1;
        return comparePre(pre, o.pre);
    }

    private static int comparePre(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.min(x.length, y.length); i++) {
            boolean xn = x[i].matches("\\d+"), yn = y[i].matches("\\d+");
            int c;
            if (xn && yn) c = Long.compare(Long.parseLong(x[i]), Long.parseLong(y[i]));
            else if (xn) c = -1;           // gli identificatori numerici precedono quelli testuali
            else if (yn) c = 1;
            else c = x[i].compareTo(y[i]);
            if (c != 0) return c;
        }
        return Integer.compare(x.length, y.length);
    }

    @Override public boolean equals(Object o) { return o instanceof Version v && compareTo(v) == 0; }
    @Override public int hashCode() { return core().hashCode() * 31 + pre.hashCode(); }
    @Override public String toString() { return text; }
}
