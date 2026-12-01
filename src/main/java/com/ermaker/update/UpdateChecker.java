package com.ermaker.update;

import com.ermaker.util.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Interroga le GitHub Releases del repository e dice qual e' l'ultima versione pubblicata.
 *
 * <p>Strada principale: API REST ({@code /repos/OWNER/REPO/releases/latest}) che da' anche note di rilascio, file allegati
 * e impronte SHA-256. Le API anonime hanno un limite (60 richieste/ora per indirizzo IP: in una scuola o in un'azienda,
 * dove molti computer escono con lo stesso IP, si puo' superare). In quel caso si passa alla strada di riserva:
 * la pagina {@code /releases/latest} risponde con un redirect verso il tag, che non e' soggetto a quel limite;
 * gli indirizzi di download dei file si ricavano dal tag.
 */
public final class UpdateChecker {
    private static final String DEFAULT_API = "https://api.github.com";
    private static final String DEFAULT_WEB = "https://github.com";

    private final String repo;
    private final String apiBase;
    private final String webBase;
    private final String userAgent;
    private final HttpClient http;
    private final HttpClient httpNoRedirect;

    /** Usa il repository e gli indirizzi predefiniti (modificabili con -Dermaker.update.api / -Dermaker.update.web per le prove). */
    public UpdateChecker() {
        this(AppInfo.repo(), AppInfo.version(),
                System.getProperty("ermaker.update.api", DEFAULT_API), System.getProperty("ermaker.update.web", DEFAULT_WEB));
    }

    public UpdateChecker(String repo, String currentVersion, String apiBase, String webBase) {
        this.repo = repo;
        this.apiBase = stripSlash(apiBase);
        this.webBase = stripSlash(webBase);
        this.userAgent = "ER-Maker/" + currentVersion;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        this.httpNoRedirect = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    private static String stripSlash(String s) { return s.endsWith("/") ? s.substring(0, s.length() - 1) : s; }

    public HttpClient httpClient() { return http; }
    public String userAgent() { return userAgent; }

    /** Solo indirizzi https di GitHub (o quelli del server di prova se anche le basi sono di prova). */
    public boolean isTrusted(URI u) {
        if (u == null || u.getHost() == null || u.getScheme() == null) return false;
        String host = u.getHost().toLowerCase(Locale.ROOT);
        boolean https = u.getScheme().equalsIgnoreCase("https");
        if (https && (host.equals("github.com") || host.endsWith(".github.com")
                || host.equals("githubusercontent.com") || host.endsWith(".githubusercontent.com"))) return true;
        // server di prova: l'host deve essere esattamente quello delle basi configurate
        for (String base : new String[]{apiBase, webBase}) {
            URI b = URI.create(base);
            if (!base.equals(DEFAULT_API) && !base.equals(DEFAULT_WEB) && host.equals(String.valueOf(b.getHost()).toLowerCase(Locale.ROOT))
                    && u.getScheme().equalsIgnoreCase(b.getScheme())) return true;
        }
        return false;
    }

    /**
     * Ultima release pubblicata (le bozze e le pre-release sono escluse da GitHub in /releases/latest).
     *
     * @return vuoto se il repository non ha ancora nessuna release
     */
    public Optional<ReleaseInfo> latest() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(apiBase + "/repos/" + repo + "/releases/latest"))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", userAgent)
                .GET().build();
        HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
        int code = r.statusCode();
        if (code == 200) return Optional.of(parseRelease(r.body()));
        if (code == 404) return Optional.empty();
        if (code == 403 || code == 429) return latestViaRedirect();      // limite di richieste raggiunto
        throw new IOException("GitHub ha risposto HTTP " + code);
    }

    /** Ultima release solo se e' piu' nuova di {@code current}. */
    public Optional<ReleaseInfo> newerThan(Version current) throws IOException, InterruptedException {
        Optional<ReleaseInfo> l = latest();
        return l.filter(rel -> rel.version().isNewerThan(current));
    }

    // ------------------------------------------------------------------ API REST
    @SuppressWarnings("unchecked")
    ReleaseInfo parseRelease(String body) throws IOException {
        Object root;
        try {
            root = Json.parse(body);
        } catch (Json.JsonException ex) {
            throw new IOException("Risposta di GitHub non valida: " + ex.getMessage(), ex);
        }
        if (!(root instanceof Map)) throw new IOException("Risposta di GitHub non valida");
        Map<String, Object> m = (Map<String, Object>) root;
        String tag = str(m.get("tag_name"));
        Version v = Version.tryParse(tag);
        if (v == null || !safeTag(tag)) throw new IOException("Tag della release non valido: " + tag);
        List<ReleaseInfo.Asset> assets = new ArrayList<>();
        Object as = m.get("assets");
        if (as instanceof List) {
            for (Object o : (List<Object>) as) {
                if (!(o instanceof Map)) continue;
                Map<String, Object> a = (Map<String, Object>) o;
                String name = str(a.get("name")), url = str(a.get("browser_download_url"));
                if (name.isEmpty() || url.isEmpty()) continue;
                long size = a.get("size") instanceof Number ? ((Number) a.get("size")).longValue() : -1;
                String digest = str(a.get("digest"));                // "sha256:<hex>" (se GitHub lo fornisce)
                String sha = digest.toLowerCase(Locale.ROOT).startsWith("sha256:") ? digest.substring(7).toLowerCase(Locale.ROOT) : null;
                if (sha != null && !sha.matches("[0-9a-f]{64}")) sha = null;
                assets.add(new ReleaseInfo.Asset(name, url, size, sha));
            }
        }
        String name = str(m.get("name"));
        String page = str(m.get("html_url"));
        if (page.isEmpty()) page = webBase + "/" + repo + "/releases/tag/" + tag;
        return new ReleaseInfo(tag, v, name.isEmpty() ? tag : name, str(m.get("body")), page, assets);
    }

    private static String str(Object o) { return o instanceof String ? (String) o : ""; }

    /** Il tag finisce in un indirizzo web: ammessi solo caratteri sicuri. */
    private static boolean safeTag(String tag) { return tag.matches("[0-9A-Za-z._-]{1,64}"); }

    // ------------------------------------------------------------------ strada di riserva
    private Optional<ReleaseInfo> latestViaRedirect() throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(webBase + "/" + repo + "/releases/latest"))
                .timeout(Duration.ofSeconds(15)).header("User-Agent", userAgent).GET().build();
        HttpResponse<Void> r = httpNoRedirect.send(req, HttpResponse.BodyHandlers.discarding());
        int code = r.statusCode();
        if (code == 404) return Optional.empty();
        String loc = r.headers().firstValue("location").orElse("");
        int i = loc.indexOf("/releases/tag/");
        if (code / 100 != 3 || i < 0) throw new IOException("GitHub ha risposto HTTP " + code + " (nessuna indicazione sulla release)");
        String tag = loc.substring(i + "/releases/tag/".length());
        int q = tag.indexOf('?');
        if (q >= 0) tag = tag.substring(0, q);
        tag = java.net.URLDecoder.decode(tag, java.nio.charset.StandardCharsets.UTF_8);
        Version v = Version.tryParse(tag);
        if (v == null || !safeTag(tag)) throw new IOException("Tag della release non valido: " + tag);
        String dl = webBase + "/" + repo + "/releases/download/" + tag + "/";
        List<ReleaseInfo.Asset> assets = new ArrayList<>();
        for (String n : new String[]{PlatformInfo.ASSET_WINDOWS, PlatformInfo.ASSET_LINUX, PlatformInfo.ASSET_MAC_INTEL,
                PlatformInfo.ASSET_MAC_ARM, PlatformInfo.ASSET_ANDROID_APK, PlatformInfo.ASSET_CHECKSUMS}) {
            assets.add(new ReleaseInfo.Asset(n, dl + n, -1, null));
        }
        return Optional.of(new ReleaseInfo(tag, v, tag, "", webBase + "/" + repo + "/releases/tag/" + tag, assets));
    }
}
