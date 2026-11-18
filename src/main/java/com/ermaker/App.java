package com.ermaker;

import com.ermaker.service.AppLog;
import com.ermaker.service.AppPaths;
import com.ermaker.service.I18n;
import com.ermaker.service.Settings;
import com.ermaker.ui.Fonts;
import com.ermaker.ui.MainView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Applicazione JavaFX ER-Maker. */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> AppLog.error("Errore non gestito nel thread " + t.getName(), ex));

        AppPaths.ensureAll();
        Fonts.load();
        Settings settings = Settings.loadDefault();
        I18n.setLanguage(settings.getLanguage());

        MainView view = new MainView(stage, getHostServices(), settings);
        Scene scene = view.createScene();
        stage.setScene(scene);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        
        // --- MODIFICA APPLICATA QUI ---
        stage.setMaximized(true);
        // -----------------------------

        try (InputStream in = App.class.getResourceAsStream("/icons/er-maker.png")) {
            if (in != null) stage.getIcons().add(new Image(in));
        } catch (Exception ex) {
            AppLog.error("Icona non caricata", ex);
        }
        stage.show();

        // file passato dalla riga di comando / associazione file .erm (doppio click in Esplora risorse)
        Path toOpen = null;
        List<String> args = getParameters().getUnnamed();
        if (!args.isEmpty()) {
            try {
                Path p = Path.of(args.get(0));
                if (Files.isRegularFile(p)) toOpen = p;
            } catch (RuntimeException ignored) {
                // argomento non valido: si ignora
            }
        }
        final Path open = toOpen;
        Platform.runLater(() -> view.afterShow(open));
    }
}