package com.ermaker.update;

import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Estrae uno zip conservando permessi di esecuzione e collegamenti simbolici (necessari su Linux e macOS: senza il bit "x"
 * il programma non parte). La libreria standard di Java non legge i permessi, quindi si leggono a mano dalla directory
 * centrale dello zip. Protegge da "zip slip" (voci con percorsi tipo ../../).
 */
public final class ZipExtractor {
    private ZipExtractor() {}

    private static final int S_IFMT = 0170000, S_IFLNK = 0120000, S_IFDIR = 0040000;

    public static void extract(Path zip, Path destDir) throws IOException {
        Files.createDirectories(destDir);
        Path root = destDir.toAbsolutePath().normalize();
        Map<String, Integer> modes = readUnixModes(zip);
        boolean posix = FileSystems.getDefault().supportedFileAttributeViews().contains("posix");

        try (ZipFile zf = new ZipFile(zip.toFile(), StandardCharsets.UTF_8)) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (name.contains("\\") || name.startsWith("/") || name.matches("^[A-Za-z]:.*"))
                    throw new IOException("Voce non valida nello zip: " + name);
                Path out = root.resolve(name).normalize();
                if (!out.startsWith(root) || out.equals(root)) {
                    if (e.isDirectory() && out.equals(root)) continue;
                    throw new IOException("Voce non valida nello zip (percorso fuori dalla cartella): " + name);
                }
                int mode = modes.getOrDefault(name, 0);
                boolean isLink = (mode & S_IFMT) == S_IFLNK;
                boolean isDir = e.isDirectory() || (mode & S_IFMT) == S_IFDIR;

                if (isDir) {
                    Files.createDirectories(out);
                    continue;
                }
                Path parent = out.getParent();
                Files.createDirectories(parent);
                // nessuna scrittura "attraverso" un collegamento simbolico creato da una voce precedente
                if (!parent.toRealPath().startsWith(root.toRealPath()))
                    throw new IOException("Voce non valida nello zip (collegamento simbolico): " + name);

                if (isLink && posix) {
                    String target;
                    try (InputStream in = zf.getInputStream(e)) {
                        target = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    }
                    Files.deleteIfExists(out);
                    Files.createSymbolicLink(out, Path.of(target));
                    continue;
                }
                try (InputStream in = zf.getInputStream(e)) {
                    Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                }
                if (posix && mode != 0) {
                    try {
                        Files.setPosixFilePermissions(out, toPerms(mode));
                    } catch (UnsupportedOperationException | IOException ignored) {
                        // file system senza permessi (es. FAT): si lascia il valore predefinito
                    }
                }
            }
        }
    }

    private static Set<PosixFilePermission> toPerms(int mode) {
        Set<PosixFilePermission> s = new LinkedHashSet<>();
        PosixFilePermission[] all = {
                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE,
                PosixFilePermission.GROUP_READ, PosixFilePermission.GROUP_WRITE, PosixFilePermission.GROUP_EXECUTE,
                PosixFilePermission.OTHERS_READ, PosixFilePermission.OTHERS_WRITE, PosixFilePermission.OTHERS_EXECUTE};
        for (int i = 0; i < 9; i++) if ((mode & (1 << (8 - i))) != 0) s.add(all[i]);
        s.add(PosixFilePermission.OWNER_READ);       // il proprietario deve sempre poter leggere
        s.add(PosixFilePermission.OWNER_WRITE);      // e scrivere (serve per cancellare/aggiornare in seguito)
        return s;
    }

    /**
     * Legge dalla "central directory" lo stato Unix (st_mode) di ogni voce. Restituisce una mappa vuota se lo zip non
     * e' stato creato su Unix o usa Zip64: in quel caso i file restano senza bit di esecuzione.
     */
    static Map<String, Integer> readUnixModes(Path zip) throws IOException {
        Map<String, Integer> modes = new HashMap<>();
        try (RandomAccessFile f = new RandomAccessFile(zip.toFile(), "r")) {
            long len = f.length();
            int tail = (int) Math.min(len, 65_557);
            byte[] t = new byte[tail];
            f.seek(len - tail);
            f.readFully(t);
            int eocd = -1;
            for (int i = tail - 22; i >= 0; i--) {
                if (t[i] == 0x50 && t[i + 1] == 0x4b && t[i + 2] == 0x05 && t[i + 3] == 0x06) { eocd = i; break; }
            }
            if (eocd < 0) return modes;
            ByteBuffer e = ByteBuffer.wrap(t, eocd, tail - eocd).order(ByteOrder.LITTLE_ENDIAN);
            int count = Short.toUnsignedInt(e.getShort(eocd + 10));
            long cdSize = Integer.toUnsignedLong(e.getInt(eocd + 12));
            long cdOff = Integer.toUnsignedLong(e.getInt(eocd + 16));
            if (count == 0xFFFF || cdSize == 0xFFFFFFFFL || cdOff == 0xFFFFFFFFL) return modes;   // Zip64
            if (cdOff + cdSize > len || cdSize > 64L * 1024 * 1024) return modes;
            byte[] cd = new byte[(int) cdSize];
            f.seek(cdOff);
            f.readFully(cd);
            ByteBuffer b = ByteBuffer.wrap(cd).order(ByteOrder.LITTLE_ENDIAN);
            int p = 0;
            for (int i = 0; i < count && p + 46 <= cd.length; i++) {
                if (b.getInt(p) != 0x02014b50) break;
                int madeBy = Short.toUnsignedInt(b.getShort(p + 4));
                int nameLen = Short.toUnsignedInt(b.getShort(p + 28));
                int extraLen = Short.toUnsignedInt(b.getShort(p + 30));
                int commentLen = Short.toUnsignedInt(b.getShort(p + 32));
                long ext = Integer.toUnsignedLong(b.getInt(p + 38));
                if (p + 46 + nameLen > cd.length) break;
                String name = new String(cd, p + 46, nameLen, StandardCharsets.UTF_8);
                if ((madeBy >> 8) == 3) {                       // 3 = creato su Unix: i 16 bit alti sono st_mode
                    int mode = (int) (ext >>> 16) & 0xFFFF;
                    if (mode != 0) modes.put(name, mode);
                }
                p += 46 + nameLen + extraLen + commentLen;
            }
        }
        return modes;
    }
}
