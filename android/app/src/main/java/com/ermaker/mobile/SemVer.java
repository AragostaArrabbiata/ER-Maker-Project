package com.ermaker.mobile;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Confronto tra versioni nel formato dei tag (v3.0.1, 3.1.0, 4.0.0-beta.2). Stesse regole di com.ermaker.update.Version (desktop). */
final class SemVer implements Comparable<SemVer> {
    private static final Pattern FORMAT =
            Pattern.compile("^[vV]?(\\d+(?:\\.\\d+)*)(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$");

    private final long[] nums;
    private final String pre;
    private final String text;

    private SemVer(long[] nums, String pre, String text) {
        this.nums = nums;
        this.pre = pre;
        this.text = text;
    }

    /** @return null se il testo non e' una versione valida */
    static SemVer tryParse(String s) {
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
        return new SemVer(nums, pre, m.group(1) + (pre.isEmpty() ? "" : "-" + pre));
    }

    boolean isNewerThan(SemVer o) { return compareTo(o) > 0; }

    @Override
    public int compareTo(SemVer o) {
        int n = Math.max(nums.length, o.nums.length);
        for (int i = 0; i < n; i++) {
            long a = i < nums.length ? nums[i] : 0;
            long b = i < o.nums.length ? o.nums[i] : 0;
            if (a != b) return a < b ? -1 : 1;
        }
        if (pre.isEmpty() && o.pre.isEmpty()) return 0;
        if (pre.isEmpty()) return 1;
        if (o.pre.isEmpty()) return -1;
        String[] x = pre.split("\\."), y = o.pre.split("\\.");
        for (int i = 0; i < Math.min(x.length, y.length); i++) {
            boolean xn = x[i].matches("\\d+"), yn = y[i].matches("\\d+");
            int c;
            if (xn && yn) c = Long.compare(Long.parseLong(x[i]), Long.parseLong(y[i]));
            else if (xn) c = -1;
            else if (yn) c = 1;
            else c = x[i].compareTo(y[i]);
            if (c != 0) return c;
        }
        return Integer.compare(x.length, y.length);
    }

    @Override public String toString() { return text; }
}
