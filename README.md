# ER-Maker — applicazione desktop (Java + JavaFX)

Riscrittura in Java dell'editor di modelli Entità-Relazione `ER-Maker.html` (stesso layout con header, barra laterale, canvas a griglia e pannello proprietà), arricchita con file di progetto `.erm`, import/export, impostazioni, autosave, tema chiaro/scuro, lingua IT/EN in tempo reale, **diagrammi UML (classi)**, installer per Windows/Linux/macOS, versione web (`docs/`) e app Android (`android/`).

## 1. Avvio rapido e distribuzioni

Prerequisito unico: **JDK 21** (es. Eclipse Temurin con `JAVA_HOME` e `PATH` configurati) e connessione internet al primo avvio.

| Cosa vuoi fare | Comando Windows (doppio click) | Comando Linux / macOS |
|---|---|---|
| Provare l'app subito | `run-dev.bat` | `./run-dev.sh` |
| Verificare la logica (senza UI) | `run-tests.bat` | `./run-tests.sh` |
| Creare lo zip distribuibile | `scripts\build-zip-windows.bat` | `sh scripts/build-zip-linux.sh` (o `-mac.sh`) |

Gli script di `scripts/` scaricano **Gradle 8.10.2** in `.tools\`, compilano e creano un'app portabile con runtime Java ridotto (`jlink`/`jpackage`) e disinstallatore integrato. **Attenzione:** il disinstallatore elimina programma, impostazioni e `Documenti\ER-Maker` (progetti ed esportazioni non sono recuperabili).

| Sistema | Comando di build (sul rispettivo OS) | File in `dist/` | Contenuto cartella `ER-Maker` |
|---|---|---|---|
| Windows | `scripts\build-zip-windows.bat` | `ER-Maker-Windows.zip` | `ER-Maker.exe`, `Disinstalla-ER-Maker.bat` |
| Linux | `sh scripts/build-zip-linux.sh` | `ER-Maker-Linux.zip` | `bin/ER-Maker`, `Disinstalla-ER-Maker.sh` |
| macOS | `sh scripts/build-zip-mac.sh` | `ER-Maker-macOS.zip` | `ER-Maker.app`, `Disinstalla ER-Maker.command` |
| Android | `sh scripts/build-zip-android.sh` (serve SDK) | `ER-Maker-Android.zip` / `.apk` | `ER-Maker.apk`, `LEGGIMI.txt` |

## 2. Release e aggiornamenti automatici (GitHub)

Gli zip vengono compilati su GitHub tramite `.github/workflows/build-zips.yml`. Per pubblicare: **Actions → Build e Release ER-Maker → Run workflow**, inserisci la versione (es. `3.0.2`) e conferma (in alternativa pusha un tag `v3.0.2`). Il tag aggiorna automaticamente desktop, Android (`versionName`/`versionCode`) e web. Le app desktop/Android controllano all'avvio se esistono nuove Release proponendo **«Aggiorna ora»**; il sito si aggiorna in background. Dettagli e firma Android in `docs/AGGIORNAMENTI.md`.

## 3. Percorsi dati e salvataggi

| Percorso sul PC (esempio Windows) | Contenuto |
|---|---|
| `%APPDATA%\ER-Maker\settings.properties` | Tema, lingua, intervallo autosave, file recenti |
| `%APPDATA%\ER-Maker\autosave\recovery.erm` | Copia di recupero per progetti non ancora salvati |
| `%APPDATA%\ER-Maker\logs\error.log` | Log degli errori inattesi |
| `Documenti\ER-Maker\Progetti` e `Esportazioni` | Cartelle predefinite per `.erm` e file esportati |

## 4. Funzioni principali

| Formato | Import | Export | Note |
|---|---|---|---|
| `.erm` (progetto) | ✔ | ✔ | JSON UTF-8 nativo di ER-Maker (associabile al doppio click) |
| `.json` | ✔ | ✔ | Compatibile con lo stato della versione web |
| `.xml` | ✔ | ✔ | Interscambio dati (`<erModel>`) |
| `.png` / `.jpg` | – | ✔ | Sfondo bianco con griglia, scala fino a 2× (max 4096 px) |
| `.svg` | – | ✔ | Grafica vettoriale |

* **Impostazioni (`Ctrl+,`)**: tema chiaro/scuro, lingua IT/EN, autosave (1–30 min) e accesso rapido alle cartelle dati.
* **Scorciatoie**: `Ctrl+N/O/S`, `Ctrl+Shift+S` (salva con nome), `Ctrl+E` (esporta), `Ctrl+Z/Y` (undo/redo), `Ctrl+C/X/V/D`, `Canc`, `Esc`, tasto destro per menu/pan, rotella per zoom.

## 5. Fedeltà grafica rispetto alla versione web

* **Replicati**: palette colori Tailwind, font **Inter**, icone **Font Awesome 6**, proporzioni UI, griglia a punti 24 px, forme ER, anelli di selezione, menu contestuali, popover cardinalità e tema scuro.
* **Migliorie e differenze**: aggiunti pulsanti **File**, **Salva**, **Impostazioni** e **Esporta** multi-formato; l'incolla mantiene le posizioni relative degli elementi. Lievi differenze di rendering del testo e assenza di blur nei modali dipendono dal motore grafico JavaFX.

## 6. Stato della verifica

* **Verificato automaticamente**: compilazione contro API JavaFX 21.0.5; chiavi IT/EN e variabili CSS; 72 test automatici superati (`run-tests`) su undo/redo, ER, UML, `.erm`, XML e SVG; versione web testata su Chromium headless (compatibilità `.erm`, export SVG/PNG, responsive, service worker); installer e disinstallatore Linux testati in ambiente isolato.
* **Da verificare su macchine reali**: avvio finestra JavaFX pixel-perfect su schermo, build installer Windows (Inno Setup), pacchetti `.deb`/`.rpm`/`.dmg`, compilazione `.apk` e test su macOS/Android fisici. In caso di errori al primo avvio, inviare l'output del terminale e `%APPDATA%\ER-Maker\logs\error.log`.

## 7. Problemi comuni

| Messaggio / sintomo | Soluzione |
|---|---|
| `Non trovo il JDK (comando javac)` | Installa JDK 21 (non JRE) e verifica `JAVA_HOME` e `PATH` |
| `Download di Gradle non riuscito` | Controlla rete/proxy o estrai Gradle 8.10.2 in `.tools\gradle-8.10.2` |
| `Could not resolve org.openjfx…` | Serve internet alla prima build; configura eventuale proxy in `gradle.properties` |
| `jpackage … WiX` | Non serve con Inno Setup; altrimenti installa WiX Toolset **3.x** |
| `Plugin … org.beryx.jlink not found` | Verifica la connessione internet per scaricare il plugin di `build.gradle` |
| Antivirus/SmartScreen segnala l'`.exe` | Normale per eseguibili privi di certificato di firma del codice |
| Icone o font errati | Assicurati che `src/main/resources/fonts/` contenga tutti i file `.ttf` |

## 8. Diagrammi UML (classi) e multipiattaforma

* **UML**: dalla barra laterale si aggiungono **Classi** (nome, variabili con `-` automatico, metodi con `+` automatico) e collegamenti **UML** (associazione, ereditarietà, realizzazione, aggregazione, composizione, dipendenza) con molteplicità (`1`, `0..1`, `*`, `1..*`, `0..*`), etichette e inversione direzione. Supportato in `.erm`, XML e SVG.
* **Linux & macOS**: su Linux l'app salva in `~/.config/er-maker`; su macOS (`~/Library/Application Support/ER-Maker`) è firmata ad-hoc (primo avvio con *clic destro → Apri* e va spostata in *Applicazioni* per l'auto-aggiornamento).
* **Web & Android**: `docs/index.html` è una PWA autonoma pubblicabile su GitHub Pages con download automatico delle Release. L'app Android (`scripts/build-apk.sh`, richiede Android SDK 34) incapsula la web app in una WebView con accesso ai file di sistema e richiede la stessa chiave di firma per gli aggiornamenti.

## 9. Prossimi passi consigliati

1. Eseguire `run-dev.bat` per rifinire eventuali spaziature visive (`base.css` e `LayoutEngine`).
2. Integrare test JUnit 5 in `src/test/java` a complemento di `tests/`.
3. Firmare `ER-Maker.exe` con certificato Authenticode per evitare avvisi SmartScreen.
4. Valutare funzionalità extra: istanza singola all'apertura file, auto-update integrato e auto-layout dei diagrammi.

Licenze di terze parti: vedi `THIRD-PARTY-NOTICES.txt` (JavaFX/OpenJDK GPL+CE, Inter OFL, Font Awesome Free).

Created by veronesifranco08 - Licensed under GNU AGPLv3.
