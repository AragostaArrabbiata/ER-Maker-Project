package com.ermaker.mobile;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Aggiornamento di ER-Maker per Android dalle GitHub Releases.
 *
 * <ol>
 *   <li>{@link #check()}: legge l'ultima Release e la confronta con la versione installata (versionName).</li>
 *   <li>{@link #startUpdate()}: se l'utente ha consentito "Installa app sconosciute", scarica ER-Maker-Android.apk
 *       dalla Release (in background, con avanzamento), controlla impronta SHA-256, nome del pacchetto, versionCode e
 *       FIRMA, poi avvia l'installer di sistema. Android sostituisce l'app tenendo tutti i dati (localStorage compreso).</li>
 * </ol>
 * Gli esiti arrivano alla pagina come eventi JSON (vedi {@link Listener}); la pagina li mostra nel popup.
 */
final class AppUpdater {
    static final String APK_ASSET = "ER-Maker-Android.apk";
    private static final String SUMS_ASSET = "SHA256SUMS.txt";

    /** Riceve gli eventi {type: available|none|progress|installing|permission|error, ...}. Puo' essere chiamato da qualsiasi thread. */
    interface Listener { void onEvent(JSONObject event); }

    private final Context ctx;
    private final String repo;
    private final Listener listener;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private volatile boolean busy;
    private volatile JSONObject latest;     // ultima release trovata (apk, tag, ...)

    AppUpdater(Context ctx, String repo, Listener listener) {
        this.ctx = ctx.getApplicationContext();
        this.repo = repo;
        this.listener = listener;
    }

    // ------------------------------------------------------------------ versione installata
    String versionName() {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ex) {
            return "0.0.0";
        }
    }

    @SuppressWarnings("deprecation")
    private long versionCode(PackageInfo p) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? p.getLongVersionCode() : p.versionCode;
    }

    /** Toglie gli .apk scaricati in precedenza (da chiamare all'avvio: se un'installazione era in corso e' gia' finita). */
    void cleanup() {
        io.execute(() -> {
            File[] old = updatesDir().listFiles();
            if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
                f.delete();
        });
    }

    // ------------------------------------------------------------------ 1) controllo
    void check() {
        io.execute(() -> {
            try {
                JSONObject rel = fetchLatest();
                if (rel == null) { emit("none"); return; }
                SemVer remote = SemVer.tryParse(rel.getString("tag"));
                SemVer local = SemVer.tryParse(versionName());
                if (remote == null || local == null || !remote.isNewerThan(local)) { emit("none"); return; }
                if (rel.optString("apkUrl").isEmpty()) { emit("none"); return; }     // release senza .apk
                latest = rel;
                JSONObject ev = new JSONObject();
                ev.put("version", remote.toString());
                ev.put("notes", rel.optString("notes"));
                ev.put("size", rel.optLong("apkSize", -1));
                ev.put("pageUrl", rel.optString("pageUrl"));
                ev.put("current", versionName());
                emit("available", ev);
            } catch (Exception ex) {
                // all'avvio un errore di rete non deve disturbare: la pagina lo ignora (code "check")
                error("check", String.valueOf(ex.getMessage()));
            }
        });
    }

    /** Ultima Release come {tag, notes, pageUrl, apkUrl, apkSize, apkSha}; null se il repository non ha release. */
    private JSONObject fetchLatest() throws IOException, JSONException {
        HttpURLConnection c = open("https://api.github.com/repos/" + repo + "/releases/latest", true);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        int code = c.getResponseCode();
        if (code == 404) return null;
        if (code == 403 || code == 429) return fetchLatestViaRedirect();     // limite richieste dell'API raggiunto
        if (code != 200) throw new IOException("HTTP " + code);
        JSONObject r = new JSONObject(readText(c));
        String tag = r.getString("tag_name");
        JSONObject out = new JSONObject();
        out.put("tag", tag);
        out.put("notes", r.optString("body", ""));
        out.put("pageUrl", r.optString("html_url", "https://github.com/" + repo + "/releases/tag/" + tag));
        JSONArray assets = r.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String name = a.optString("name");
                if (name.equals(APK_ASSET) || (!out.has("apkUrl") && name.endsWith(".apk"))) {
                    out.put("apkName", name);
                    out.put("apkUrl", a.optString("browser_download_url"));
                    out.put("apkSize", a.optLong("size", -1));
                    String digest = a.optString("digest", "");
                    if (digest.toLowerCase(Locale.ROOT).startsWith("sha256:")) out.put("apkSha", digest.substring(7).toLowerCase(Locale.ROOT));
                    if (name.equals(APK_ASSET)) break;
                } else if (name.equals(SUMS_ASSET)) {
                    out.put("sumsUrl", a.optString("browser_download_url"));
                }
            }
        }
        return out;
    }

    private JSONObject fetchLatestViaRedirect() throws IOException, JSONException {
        HttpURLConnection c = open("https://github.com/" + repo + "/releases/latest", false);
        int code = c.getResponseCode();
        if (code == 404) return null;
        String loc = c.getHeaderField("Location");
        int i = loc == null ? -1 : loc.indexOf("/releases/tag/");
        if (code / 100 != 3 || i < 0) throw new IOException("HTTP " + code);
        String tag = Uri.decode(loc.substring(i + "/releases/tag/".length()));
        if (!tag.matches("[0-9A-Za-z._-]{1,64}")) throw new IOException("tag non valido");
        String base = "https://github.com/" + repo + "/releases/download/" + tag + "/";
        JSONObject out = new JSONObject();
        out.put("tag", tag);
        out.put("notes", "");
        out.put("pageUrl", "https://github.com/" + repo + "/releases/tag/" + tag);
        out.put("apkName", APK_ASSET);
        out.put("apkUrl", base + APK_ASSET);
        out.put("apkSize", -1);
        out.put("sumsUrl", base + SUMS_ASSET);
        return out;
    }

    // ------------------------------------------------------------------ 2) download e installazione
    /** @return true se Android permette gia' a questa app di installare .apk */
    boolean canInstall() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.getPackageManager().canRequestPackageInstalls();
    }

    /** Apre la schermata di Android dove si consente a ER-Maker di installare app (serve una sola volta). */
    void openInstallPermissionScreen() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
        } catch (RuntimeException ex) {
            // schermata non disponibile: l'utente la trova nelle impostazioni di sistema
        }
    }

    void cancel() { cancelled.set(true); }

    void startUpdate() {
        final JSONObject rel = latest;
        if (rel == null || busy) return;
        if (!canInstall()) {
            emit("permission");
            openInstallPermissionScreen();
            return;
        }
        busy = true;
        cancelled.set(false);
        io.execute(() -> {
            File apk = null;
            try {
                apk = download(rel);
                if (cancelled.get()) { emit("cancelled"); return; }
                verify(apk);
                emit("installing");
                install(apk);
            } catch (UpdateException ex) {
                error(ex.code, ex.getMessage());
                if (apk != null && ex.deleteFile) //noinspection ResultOfMethodCallIgnored
                    apk.delete();
            } catch (Exception ex) {
                error("network", String.valueOf(ex.getMessage()));
                if (apk != null) //noinspection ResultOfMethodCallIgnored
                    apk.delete();
            } finally {
                busy = false;
            }
        });
    }

    private File updatesDir() {
        File d = new File(ctx.getCacheDir(), "updates");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    private File download(JSONObject rel) throws IOException, JSONException, UpdateException {
        String url = rel.getString("apkUrl");
        long expectedSize = rel.optLong("apkSize", -1);
        String expectedSha = rel.optString("apkSha", "");
        if (expectedSha.isEmpty() && !rel.optString("sumsUrl").isEmpty()) {
            try {
                expectedSha = findHash(downloadText(rel.getString("sumsUrl")), rel.optString("apkName", APK_ASSET));
            } catch (IOException ignored) {
                expectedSha = "";       // senza SHA256SUMS.txt si prosegue: restano i controlli su pacchetto e firma
            }
        }
        File out = new File(updatesDir(), "ER-Maker-" + rel.getString("tag") + ".apk");
        File part = new File(out.getPath() + ".part");
        HttpURLConnection c = open(url, true);
        c.setRequestProperty("Accept", "application/octet-stream");
        c.setReadTimeout(30000);
        if (c.getResponseCode() != 200) throw new UpdateException("network", "HTTP " + c.getResponseCode(), false);
        if (!trustedHost(c.getURL())) throw new UpdateException("network", "indirizzo di download non consentito", false);
        long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : expectedSize;
        MessageDigest md = sha256();
        long done = 0, lastEmit = 0;
        try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(part)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancelled.get()) { //noinspection ResultOfMethodCallIgnored
                    part.delete(); return out; }
                os.write(buf, 0, n);
                md.update(buf, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (now - lastEmit > 250) {
                    lastEmit = now;
                    JSONObject ev = new JSONObject();
                    ev.put("done", done);
                    ev.put("total", total);
                    emit("progress", ev);
                }
            }
        } catch (IOException ex) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw ex;
        }
        if ((expectedSize > 0 && done != expectedSize) || (total > 0 && done != total)) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw new UpdateException("network", "download incompleto", false);
        }
        String sha = hex(md.digest());
        if (!expectedSha.isEmpty() && !expectedSha.equalsIgnoreCase(sha)) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw new UpdateException("hash", "impronta SHA-256 diversa da quella pubblicata", false);
        }
        //noinspection ResultOfMethodCallIgnored
        out.delete();
        if (!part.renameTo(out)) throw new UpdateException("storage", "impossibile salvare il file", false);
        JSONObject ev = new JSONObject();
        ev.put("done", done);
        ev.put("total", total);
        emit("progress", ev);
        return out;
    }

    /** L'.apk deve essere ER-Maker, piu' recente di quello installato e firmato con la stessa chiave: altrimenti Android lo rifiuterebbe. */
    @SuppressWarnings("deprecation")
    private void verify(File apk) throws UpdateException {
        PackageManager pm = ctx.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo neu = pm.getPackageArchiveInfo(apk.getPath(), flags);
        if (neu == null) throw new UpdateException("verify", "file .apk non valido", true);
        if (!ctx.getPackageName().equals(neu.packageName)) throw new UpdateException("verify", "pacchetto diverso: " + neu.packageName, true);
        try {
            PackageInfo cur = pm.getPackageInfo(ctx.getPackageName(), flags);
            if (versionCode(neu) <= versionCode(cur)) throw new UpdateException("verify", "versionCode non superiore a quello installato", true);
            if (!sameSigners(signers(cur), signers(neu))) throw new UpdateException("signature", "firma diversa da quella dell'app installata", true);
        } catch (PackageManager.NameNotFoundException ex) {
            throw new UpdateException("verify", "app non trovata", true);
        }
    }

    @SuppressWarnings("deprecation")
    private static Signature[] signers(PackageInfo p) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (p.signingInfo == null) return new Signature[0];
            return p.signingInfo.hasMultipleSigners() ? p.signingInfo.getApkContentsSigners() : p.signingInfo.getSigningCertificateHistory();
        }
        return p.signatures == null ? new Signature[0] : p.signatures;
    }

    /**
     * Stessa chiave se l'installata e la nuova hanno almeno un certificato in comune (con la rotazione chiavi la nuova puo'
     * averne di piu'). Se Android non riesce a leggere le firme di uno dei due non si blocca nulla: decide l'installer.
     */
    private static boolean sameSigners(Signature[] a, Signature[] b) {
        if (a.length == 0 || b.length == 0) return true;
        Set<Signature> sa = new HashSet<>(Arrays.asList(a));
        for (Signature s : b) if (sa.contains(s)) return true;
        return false;
    }

    private void install(File apk) {
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", apk);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);        // installer di sistema: l'utente conferma, Android aggiorna tenendo i dati
    }

    // ------------------------------------------------------------------ rete
    private HttpURLConnection open(String url, boolean followRedirects) throws IOException {
        URL u = new URL(url);
        if (!trustedHost(u)) throw new IOException("indirizzo non consentito: " + u.getHost());
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setInstanceFollowRedirects(followRedirects);
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "ER-Maker-Android/" + versionName());
        return c;
    }

    /** Solo https verso GitHub e il suo CDN. */
    static boolean trustedHost(URL u) {
        if (!"https".equalsIgnoreCase(u.getProtocol())) return false;
        String h = u.getHost().toLowerCase(Locale.ROOT);
        return h.equals("github.com") || h.endsWith(".github.com") || h.equals("githubusercontent.com") || h.endsWith(".githubusercontent.com");
    }

    private String downloadText(String url) throws IOException {
        HttpURLConnection c = open(url, true);
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        return readText(c);
    }

    private static String readText(HttpURLConnection c) throws IOException {
        try (InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > 2_000_000) throw new IOException("risposta troppo grande");
            }
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** Cerca in un file nel formato di sha256sum l'impronta del file indicato. */
    static String findHash(String sums, String fileName) {
        for (String line : sums.split("\\r?\\n")) {
            String l = line.trim();
            if (l.length() < 66 || l.charAt(64) != ' ') continue;
            String name = l.substring(64).trim();
            if (name.startsWith("*")) name = name.substring(1);
            if (name.equals(fileName)) return l.substring(0, 64).toLowerCase(Locale.ROOT);
        }
        return "";
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format(Locale.ROOT, "%02x", x));
        return sb.toString();
    }

    // ------------------------------------------------------------------ eventi verso la pagina
    private void emit(String type) { emit(type, new JSONObject()); }

    private void emit(String type, JSONObject ev) {
        try {
            ev.put("type", type);
        } catch (JSONException ignored) {
            // la chiave e' valida: non succede
        }
        listener.onEvent(ev);
    }

    private void error(String code, String message) {
        JSONObject ev = new JSONObject();
        try {
            ev.put("code", code);
            ev.put("message", message == null ? "" : message);
        } catch (JSONException ignored) {
            // non succede
        }
        emit("error", ev);
    }

    private static final class UpdateException extends Exception {
        final String code;
        final boolean deleteFile;

        UpdateException(String code, String message, boolean deleteFile) {
            super(message);
            this.code = code;
            this.deleteFile = deleteFile;
        }
    }
}
