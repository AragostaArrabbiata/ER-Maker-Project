package com.ermaker.update;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Scarica un file di una Release controllando dimensione e impronta SHA-256. */
public final class Downloader {
    private Downloader() {}

    public interface Progress {
        /** @param total byte totali, oppure -1 se non noti */
        void update(long done, long total);
    }

    /**
     * Scarica {@code uri} in {@code target} (passando da un file ".part", cosi' un download interrotto non lascia un file
     * che sembra completo).
     *
     * @param expectedSize dimensione attesa in byte (-1 se non nota)
     * @return impronta SHA-256 del file scaricato (esadecimale minuscolo)
     * @throws CancellationException se {@code cancelled} diventa vero durante il download
     */
    public static String download(UpdateChecker checker, URI uri, Path target, long expectedSize, Progress progress,
                                  BooleanSupplier cancelled) throws IOException, InterruptedException {
        if (!checker.isTrusted(uri)) throw new IOException("Indirizzo di download non consentito: " + uri.getHost());
        Files.createDirectories(target.toAbsolutePath().getParent());
        Path part = target.resolveSibling(target.getFileName() + ".part");
        HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(10))
                .header("User-Agent", checker.userAgent()).header("Accept", "application/octet-stream").GET().build();
        HttpResponse<InputStream> resp = checker.httpClient().send(req, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = resp.body()) {
            if (resp.statusCode() != 200) throw new IOException("Download non riuscito: HTTP " + resp.statusCode());
            if (!checker.isTrusted(resp.uri())) throw new IOException("Il download e' stato rimandato a un indirizzo non consentito");
            long total = resp.headers().firstValueAsLong("content-length").orElse(expectedSize);
            MessageDigest md = sha256();
            long done = 0;
            byte[] buf = new byte[64 * 1024];
            try (OutputStream out = Files.newOutputStream(part, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (cancelled.getAsBoolean()) throw new CancellationException("Download annullato");
                    out.write(buf, 0, n);
                    md.update(buf, 0, n);
                    done += n;
                    if (progress != null) progress.update(done, total);
                }
            }
            if (expectedSize > 0 && done != expectedSize)
                throw new IOException("Dimensione inattesa: scaricati " + done + " byte invece di " + expectedSize);
            if (total > 0 && done != total) throw new IOException("Download incompleto (" + done + " di " + total + " byte)");
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
            return HexFormat.of().formatHex(md.digest());
        } catch (IOException | RuntimeException ex) {
            try { Files.deleteIfExists(part); } catch (IOException ignored) { /* niente */ }
            throw ex;
        }
    }

    /** Scarica un piccolo file di testo (per esempio SHA256SUMS.txt). */
    public static String downloadText(UpdateChecker checker, URI uri) throws IOException, InterruptedException {
        if (!checker.isTrusted(uri)) throw new IOException("Indirizzo non consentito: " + uri.getHost());
        HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                .header("User-Agent", checker.userAgent()).GET().build();
        HttpResponse<byte[]> r = checker.httpClient().send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
        if (r.body().length > 1_000_000) throw new IOException("File di testo troppo grande");
        return new String(r.body(), StandardCharsets.UTF_8);
    }

    /** Cerca in un file nel formato di sha256sum ("<hash>  <nome>") l'impronta del file indicato; null se manca. */
    public static String findHash(String sums, String fileName) {
        for (String line : sums.split("\\R")) {
            String l = line.trim();
            int sp = l.indexOf(' ');
            if (sp != 64) continue;
            String name = l.substring(sp).trim();
            if (name.startsWith("*")) name = name.substring(1);
            if (name.equals(fileName)) return l.substring(0, 64).toLowerCase(Locale.ROOT);
        }
        return null;
    }

    public static String sha256(Path file) throws IOException {
        MessageDigest md = sha256();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
