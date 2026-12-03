package com.ermaker.mobile;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.OutputStream;

/**
 * ER-Maker per Android: mostra la versione web (assets/index.html) in una WebView a tutto schermo,
 * collega il salvataggio dei file (.erm, .svg, .png) al selettore di file di Android e
 * gestisce gli aggiornamenti dalle GitHub Releases (vedi {@link AppUpdater}).
 */
public class MainActivity extends Activity {
    private static final int REQ_OPEN = 1;
    private static final int REQ_SAVE = 2;

    private WebView web;
    private ValueCallback<Uri[]> openCallback;
    private byte[] pendingSave;
    private AppUpdater updater;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);
        updater = new AppUpdater(this, BuildConfig.GITHUB_REPO, ev -> runOnUiThread(() -> sendToPage(ev.toString())));
        updater.cleanup();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // localStorage: salvataggio automatico del lavoro
        s.setAllowFileAccess(true);
        s.setBuiltInZoomControls(false);
        s.setSupportZoom(false);               // lo zoom lo gestisce la pagina (pizzico a due dita)
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        web.setWebViewClient(new WebViewClient() {
            // la pagina e' solo quella inclusa nell'app: ogni altro indirizzo si apre nel browser, mai dentro la WebView
            // (che espone AndroidBridge)
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if ("file".equals(u.getScheme()) && u.getPath() != null && u.getPath().startsWith("/android_asset/")) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                    // nessuna app per aprire l'indirizzo
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (openCallback != null) openCallback.onReceiveValue(null);
                openCallback = callback;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(i, "ER-Maker"), REQ_OPEN);
                } catch (Exception ex) {
                    openCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl("file:///android_asset/index.html");
        }
    }

    /** Tornando nell'app dopo ore in background la pagina controlla se e' uscita una versione nuova (vedi UPD in index.html). */
    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.ermOnResume&&window.ermOnResume()", null);
    }

    /** Indietro chiude prima la finestra aperta nella pagina (impostazioni, aggiornamento...); solo se non ce n'e' nessuna esce dall'app. */
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        web.evaluateJavascript("window.ermBack?window.ermBack():false", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }

    /** Invia un evento di aggiornamento alla pagina: window.ermUpdateEvent({type: ...}). */
    private void sendToPage(String json) {
        if (web == null) return;
        // U+2028/U+2029 non sono ammessi dentro le stringhe JavaScript delle WebView meno recenti
        String safe = json.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        web.evaluateJavascript("window.ermUpdateEvent&&window.ermUpdateEvent(" + safe + ")", null);
    }

    /** Funzioni richiamabili dalla pagina come AndroidBridge.saveFile(...). */
    private final class Bridge {
        /** Versione installata (versionName, es. "3.0.1"). */
        @JavascriptInterface
        public String getVersion() { return updater.versionName(); }

        /** Cerca una Release piu' recente; l'esito arriva come evento available / none / error. */
        @JavascriptInterface
        public void checkUpdate() { updater.check(); }

        /** Scarica l'.apk dalla Release e avvia l'installer di sistema (chiede prima il permesso "app sconosciute" se manca). */
        @JavascriptInterface
        public void startUpdate() { updater.startUpdate(); }

        @JavascriptInterface
        public void cancelUpdate() { updater.cancel(); }

        @JavascriptInterface
        public void saveFile(String name, String mime, String base64) {
            try {
                pendingSave = Base64.decode(base64, Base64.DEFAULT);
            } catch (IllegalArgumentException ex) {
                return;
            }
            // evita che Android aggiunga ".json" ai file .erm
            final String type = name.endsWith(".erm") || mime == null || mime.isEmpty() ? "application/octet-stream" : mime;
            final String title = name;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(type);
                i.putExtra(Intent.EXTRA_TITLE, title);
                try {
                    startActivityForResult(i, REQ_SAVE);
                } catch (Exception ex) {
                    Toast.makeText(MainActivity.this, ex.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_OPEN) {
            if (openCallback != null) {
                Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                openCallback.onReceiveValue(result);
                openCallback = null;
            }
        } else if (requestCode == REQ_SAVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingSave != null) {
                try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                    if (out != null) out.write(pendingSave);
                    Toast.makeText(this, "OK", Toast.LENGTH_SHORT).show();
                } catch (Exception ex) {
                    Toast.makeText(this, String.valueOf(ex.getMessage()), Toast.LENGTH_LONG).show();
                }
            }
            pendingSave = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }
}
