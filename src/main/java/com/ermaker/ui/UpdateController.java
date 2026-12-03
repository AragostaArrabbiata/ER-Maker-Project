package com.ermaker.ui;

import com.ermaker.service.AppLog;
import com.ermaker.service.I18n;
import com.ermaker.service.Settings;
import com.ermaker.update.AppInfo;
import com.ermaker.update.DesktopUpdater;
import com.ermaker.update.ReleaseInfo;
import com.ermaker.update.UpdateChecker;
import com.ermaker.update.Version;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.util.Duration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Collega il sistema di aggiornamento (pacchetto com.ermaker.update) all'interfaccia:
 * controllo all'avvio e ogni poche ore, pulsante nell'header, finestra con le note di rilascio, download e riavvio.
 */
final class UpdateController {
    /** Pausa minima tra due controlli automatici (il controllo manuale la ignora). */
    private static final long MIN_INTERVAL_MS = 30 * 60 * 1000L;

    private final Settings settings;
    private final ModalHost modals;
    private final HostServices host;
    private final Supplier<Path> openFile;
    private final Consumer<Runnable> confirmDiscard;
    private final Runnable exitApp;

    private final UpdateChecker checker = new UpdateChecker();
    private final Version current = Version.tryParse(AppInfo.version());
    private final Button pill;
    private Timeline periodic;

    private ReleaseInfo available;
    private UpdateDialog dialog;
    private DesktopUpdater.Prepared prepared;
    private final AtomicBoolean cancel = new AtomicBoolean();
    private boolean busy;
    private boolean checking;

    /**
     * @param confirmDiscard esegue l'azione dopo aver chiesto di salvare le modifiche (stesso comportamento di "Esci")
     * @param exitApp        chiude l'app (pulisce il file di ripristino, salva le impostazioni, esce)
     */
    UpdateController(Settings settings, ModalHost modals, HostServices host, Supplier<Path> openFile,
                     Consumer<Runnable> confirmDiscard, Runnable exitApp) {
        this.settings = settings;
        this.modals = modals;
        this.host = host;
        this.openFile = openFile;
        this.confirmDiscard = confirmDiscard;
        this.exitApp = exitApp;
        this.pill = UiKit.button(UiKit.row(6, UiKit.icon(Icons.DOWNLOAD, 12, "c-white"),
                UiKit.text(I18n.bind("update.now"), "text-12", "f500", "c-white")), "btn-blue-small");
        pill.setVisible(false);
        pill.setManaged(false);
        pill.setOnAction(e -> showDialog());
    }

    Button pillButton() { return pill; }

    // ================================================================== avvio
    /** Da chiamare dopo che la finestra e' visibile. */
    void start() {
        // pulizia di cartelle/file di un aggiornamento precedente + messaggio "aggiornato alla versione X"
        Thread t = new Thread(() -> DesktopUpdater.cleanupLeftovers(DesktopUpdater.locate()), "update-cleanup");
        t.setDaemon(true);
        t.start();
        announceIfJustUpdated();

        if (AppInfo.isDevBuild() || current == null) return;
        if (settings.isUpdateAuto()) {
            PauseTransition delay = new PauseTransition(Duration.seconds(4));      // dopo che l'app si e' assestata
            delay.setOnFinished(e -> runCheck(false, null));      // all'avvio SEMPRE: niente pausa minima (vedi checkInBackground)
            delay.play();
        }
        periodic = new Timeline(new KeyFrame(Duration.hours(2), e -> { if (settings.isUpdateAuto()) checkInBackground(); }));
        periodic.setCycleCount(Animation.INDEFINITE);
        periodic.play();
    }

    private void announceIfJustUpdated() {
        String now = AppInfo.version();
        String last = settings.getLastRunVersion();
        if (!last.equals(now)) {
            Version a = Version.tryParse(last), b = Version.tryParse(now);
            if (!last.isEmpty() && a != null && b != null && b.isNewerThan(a)) {
                PauseTransition p = new PauseTransition(Duration.seconds(1));
                p.setOnFinished(e -> modals.toast(I18n.format("update.toast.updated", now)));
                p.play();
            }
            settings.setLastRunVersion(now);
            settings.save();
        }
    }

    // ================================================================== controllo
    /** Controllo richiesto dall'utente (Impostazioni > Controlla ora): risponde sempre con un messaggio. */
    void checkNow(Consumer<String> status) {
        if (AppInfo.isDevBuild() || current == null) { status.accept(I18n.get("update.toast.dev")); return; }
        runCheck(true, status);
    }

    /**
     * Controllo periodico (ogni 6 ore mentre l'app resta aperta). La pausa minima vale solo qui: se valesse anche all'avvio,
     * chi riapre ER-Maker meno di 30 minuti dopo l'ultimo controllo (tipico: pubblichi una release e provi subito l'app)
     * non vedrebbe mai l'avviso della versione appena uscita.
     */
    private void checkInBackground() {
        if (System.currentTimeMillis() - settings.getUpdateLastCheck() < MIN_INTERVAL_MS && available == null) return;
        runCheck(false, null);
    }

    private void runCheck(boolean manual, Consumer<String> status) {
        if (checking) { if (status != null) status.accept(I18n.get("settings.updates.checking")); return; }
        checking = true;
        Thread t = new Thread(() -> {
            Optional<ReleaseInfo> found = Optional.empty();
            Exception error = null;
            try {
                found = checker.newerThan(current);
            } catch (IOException | RuntimeException ex) {
                error = ex;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                error = ex;
            }
            final Optional<ReleaseInfo> result = found;
            final Exception err = error;
            Platform.runLater(() -> {
                checking = false;
                if (err == null) {
                    settings.setUpdateLastCheck(System.currentTimeMillis());
                    settings.save();
                } else {
                    AppLog.error("Controllo aggiornamenti non riuscito", err);
                }
                if (err != null) {
                    if (status != null) status.accept(I18n.get("update.toast.checkfail"));     // all'avvio: silenzio
                } else if (result.isPresent()) {
                    onAvailable(result.get(), manual);
                    if (status != null) status.accept(I18n.format("update.toast.available", result.get().version().toString()));
                } else if (status != null) {
                    status.accept(I18n.format("update.toast.uptodate", AppInfo.version()));
                }
            });
        }, "update-check");
        t.setDaemon(true);
        t.start();
    }

    private void onAvailable(ReleaseInfo r, boolean manual) {
        boolean isNew = available == null || !available.tag().equals(r.tag());
        available = r;
        pill.setVisible(true);
        pill.setManaged(true);
        UiKit.tip(pill, I18n.bindFormat("update.pill.tip", r.version().toString()));
        if (manual || !isNew) return;           // controllo manuale: l'esito e' gia' scritto nelle Impostazioni
        // Subito dopo l'avvio si apre la finestra con le note; piu' tardi (controllo periodico, mentre l'utente disegna)
        // niente finestra in faccia: solo una notifica discreta e il pulsante nell'header
        if (!modals.isShowing() && !busy && dialog == null && isStartupWindow()) showDialog();
        else modals.toast(I18n.format("update.toast.available", r.version().toString()));
    }

    private long startedAt = System.currentTimeMillis();

    private boolean isStartupWindow() { return System.currentTimeMillis() - startedAt < 2 * 60 * 1000L; }

    // ================================================================== finestra
    private void showDialog() {
        if (available == null || busy) return;
        DesktopUpdater.Install inst = DesktopUpdater.locate();
        DesktopUpdater.Support sup = DesktopUpdater.support(inst);
        String manualKey = switch (sup) {
            case OK -> null;
            case TRANSLOCATED -> "update.manual.mac";
            case NOT_WRITABLE -> "update.manual.writable";
            case DEV_RUN -> "update.manual.dev";
            case UNSUPPORTED_PLATFORM -> "update.manual.platform";
        };
        dialog = new UpdateDialog(available, AppInfo.version(), manualKey, new UpdateDialog.Actions() {
            public void install() { startInstall(); }
            public void cancelDownload() { cancel.set(true); }
            public void openPage() { openReleasePage(); }
            public void close() { closeDialog(); }
        });
        modals.show(dialog.node(), () -> { if (!busy) closeDialog(); });
    }

    private void closeDialog() {
        if (busy) return;
        dialog = null;
        modals.hide();
    }

    private void openReleasePage() {
        try {
            host.showDocument(available != null ? available.pageUrl() : AppInfo.releasesPageUrl());
        } catch (RuntimeException ex) {
            AppLog.error("Impossibile aprire la pagina delle release", ex);
        }
    }

    // ================================================================== installazione
    private void startInstall() {
        if (available == null || busy || dialog == null) return;
        if (prepared != null && prepared.release().tag().equals(available.tag())) { finishInstall(prepared); return; }
        DesktopUpdater.Install inst = DesktopUpdater.locate();
        if (DesktopUpdater.support(inst) != DesktopUpdater.Support.OK) { openReleasePage(); return; }
        busy = true;
        cancel.set(false);
        dialog.showProgress();
        final ReleaseInfo rel = available;
        final UpdateDialog dlg = dialog;
        Thread t = new Thread(() -> {
            try {
                DesktopUpdater.Prepared p = DesktopUpdater.prepare(checker, rel, inst,
                        (done, total) -> Platform.runLater(() -> dlg.setProgress(done, total)), cancel::get);
                Platform.runLater(() -> { busy = false; prepared = p; finishInstall(p); });
            } catch (CancellationException ex) {
                Platform.runLater(() -> { busy = false; closeDialog(); });
            } catch (IOException | RuntimeException ex) {
                AppLog.error("Aggiornamento non riuscito", ex);
                Platform.runLater(() -> { busy = false; dlg.showError(String.valueOf(ex.getMessage())); });
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                Platform.runLater(() -> { busy = false; closeDialog(); });
            }
        }, "update-download");
        t.setDaemon(true);
        t.start();
    }

    /** Aggiornamento scaricato: se ci sono modifiche non salvate le si chiede (come per "Esci"), poi si sostituisce e si riavvia. */
    private void finishInstall(DesktopUpdater.Prepared p) {
        if (dialog != null) dialog.showInstalling();
        confirmDiscard.accept(() -> {
            try {
                DesktopUpdater.applyAndRestart(p, openFile.get());
            } catch (IOException | RuntimeException ex) {
                AppLog.error("Avvio dell'installazione non riuscito", ex);
                modals.show((dialog = new UpdateDialog(available, AppInfo.version(), null, new UpdateDialog.Actions() {
                    public void install() { startInstall(); }
                    public void cancelDownload() { }
                    public void openPage() { openReleasePage(); }
                    public void close() { closeDialog(); }
                })).node(), this::closeDialog);
                dialog.showError(String.valueOf(ex.getMessage()));
                return;
            }
            exitApp.run();
        });
    }
}
