package com.ermaker.service;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/** Log degli errori su file (cartella dati dell'app, sottocartella logs). */
public final class AppLog {
    private AppLog() {}

    public static synchronized void error(String message, Throwable t) {
        try {
            Files.createDirectories(AppPaths.logsDir());
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("[" + LocalDateTime.now() + "] " + message);
            if (t != null) t.printStackTrace(pw);
            pw.flush();
            Files.writeString(AppPaths.logFile(), sw.toString() + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // il log non deve mai far fallire l'app
        }
        System.err.println(message + (t != null ? ": " + t : ""));
    }
}
