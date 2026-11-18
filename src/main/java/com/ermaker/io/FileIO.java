package com.ermaker.io;

import com.ermaker.model.Project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Lettura/scrittura file di progetto e di testo (scrittura sicura: file temporaneo + rinomina). */
public final class FileIO {
    private FileIO() {}

    public static Project readProject(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        return ProjectCodec.fromJson(text);
    }

    public static void writeProject(Path file, Project p) throws IOException {
        writeText(file, ProjectCodec.toJson(p));
    }

    public static void writeText(Path file, String content) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Nome file senza estensione. */
    public static String baseName(Path f) {
        String n = f.getFileName().toString();
        int i = n.lastIndexOf('.');
        return i > 0 ? n.substring(0, i) : n;
    }

    /** Rimuove i caratteri non validi nei nomi file di Windows. */
    public static String safeFileName(String s) {
        String r = s == null ? "" : s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return r.isEmpty() ? "progetto" : r;
    }
}
