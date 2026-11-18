package com.ermaker.util;

import java.util.concurrent.atomic.AtomicLong;

/** Generatore di identificatori univoci. */
public final class Ids {
    private Ids() {}

    private static final AtomicLong SEQ = new AtomicLong();

    public static String next(String prefix) {
        return prefix + "_" + Long.toString(System.currentTimeMillis(), 36)
                + "_" + Long.toString(SEQ.incrementAndGet(), 36);
    }
}
