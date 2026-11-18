# ER-Maker 3.0 — applicazione desktop (Java + JavaFX)

Riscrittura in Java dell'editor di modelli Entità-Relazione `ER-Maker.html`:
stesso layout (header 56 px, barra laterale 64 px, canvas con griglia, pannello proprietà 320 px),
con in più file di progetto `.erm`, import/export, impostazioni, salvataggio automatico, tema chiaro/scuro,
italiano/inglese in tempo reale e pacchetto Windows (`ER-Maker.exe` + installer + disinstallatore).

---------------------------------------------------------------------------

## 1. Avvio rapido (Windows)

Prerequisito unico: **JDK 21** (non il solo JRE), es. Eclipse Temurin → https://adoptium.net
(spuntare "Set JAVA_HOME" e "Add to PATH" durante l'installazione). Serve internet la prima volta.

| Cosa vuoi fare | Comando (doppio click) |
|---|---|
| Provare l'app subito | `run-dev.bat` |
| Verificare la logica (senza interfaccia) | `run-tests.bat` |
| Creare `ER-Maker.exe` + installer | `build-installer.bat` |

`build-installer.bat`:
1. controlla il JDK (≥ 17, con `jpackage`);
2. scarica **Gradle 8.10.2** in `.tools\` (una sola volta; non serve installare Gradle);
3. compila, crea il runtime Java ridotto (jlink) e `build\jpackage\ER-Maker\ER-Maker.exe`
   → **app portabile già funzionante**, senza Java installato sul PC di destinazione;
4. se trova **Inno Setup 6** (gratuito, https://jrsoftware.org/isdl.php) crea
   `dist\ER-Maker-Setup-3.0.0.exe`: procedura guidata IT/EN, scorciatoie, associazione file `.erm`,
   **disinstallatore** (chiede se cancellare anche impostazioni e salvataggi automatici;
   i progetti in *Documenti* non vengono mai toccati). In alternativa usa **WiX 3.x** via `jpackage`.

Su macOS/Linux: `gradle run` (Gradle ≥ 8.5) per sviluppare; il pacchetto `.exe` si costruisce solo su Windows.

---------------------------------------------------------------------------

## 2. Architettura

```
 ┌──────────────────────────── ui (JavaFX) ─────────────────────────────┐
 │ MainView ── EditorCanvas ── DiagramPainter   Dialogs / FloatingMenu │
 │ PropertiesPanel   ThemeManager (CSS)   Fonts   ImageExporter        │
 └──────────────┬───────────────────────────────────────────────────────┘
                │ usa
 ┌──────────────▼──────────────┐   ┌────────────────────────────────────┐
 │ core  EditorModel + History │   │ service  AppPaths  Settings  I18n  │
 │ (selezione, undo/redo,      │   │ AppLog (cartelle, preferenze,      │
 │  copia/incolla, collega…)   │   │ lingua live, log errori)           │
 └──────────────┬──────────────┘   └────────────────────────────────────┘
                │
 ┌──────────────▼──────────────┐   ┌────────────────────────────────────┐
 │ model  Project ErNode       │   │ io  ProjectCodec (.erm/.json)      │
 │        ErEdge ErAttribute   │   │     XmlExporter/Importer  SvgExporter │
 │ layout LayoutEngine Palette │   │     FileIO (scrittura atomica)     │
 └─────────────────────────────┘   └────────────────────────────────────┘
```

Scelte principali:

* **Nessuna libreria di terzi** oltre a JavaFX (JSON, XML e SVG sono scritti con il solo JDK):
  meno punti di rottura e `jlink` funziona senza configurazioni speciali.
* **Niente FXML**: l'interfaccia è costruita in codice e stilata via CSS, così non esistono file
  `.fxml` mancanti o controller non collegati (causa tipica degli errori dello zip precedente).
* **Un solo codice di disegno** (`DiagramPainter`) per lo schermo e per PNG/JPG; `SvgExporter`
  riusa lo stesso `LayoutEngine`. Il `LayoutEngine` replica le misure CSS Tailwind dell'HTML
  (padding, bordi, esagono con inset 28, ecc.) ed è Java puro, quindi testabile.
* **Temi**: `base.css` contiene *solo layout*; `light.css` / `dark.css` definiscono le stesse variabili
  `-er-*` con colori diversi. Cambiare tema = sostituire un foglio di stile, il layout non cambia.
* **Lingue**: `messages_it.properties` / `messages_en.properties`; la UI usa `I18n.bind("chiave")`,
  quindi i testi si aggiornano subito (nessun riavvio). Per aggiungere una lingua: nuovo file
  `messages_xx.properties` + voce in `Dialogs.settings`.

### Struttura delle cartelle

```
ER-Maker/
├─ build.gradle  settings.gradle  gradle.properties     build + jlink/jpackage
├─ run-dev.bat  run-tests.bat  build-installer.bat      script Windows
├─ tools/            check-jdk.bat  ensure-gradle.bat
├─ packaging/        ER-Maker.iss (installer), er-maker.ico, LICENSE.txt, erm-association.properties
├─ tests/            SelfTest.java  XmlTest.java        test della logica (senza JavaFX)
└─ src/main/
   ├─ java/module-info.java
   ├─ java/com/ermaker/
   │   ├─ Launcher.java  App.java
   │   ├─ model/    NodeType ErAttribute ErEdge ErNode Project
   │   ├─ layout/   LayoutEngine NodeLayout Palette FontRole TextMeasurer
   │   ├─ core/     EditorModel History Naming
   │   ├─ io/       ProjectCodec FileIO XmlExporter XmlImporter SvgExporter
   │   ├─ service/  AppPaths Settings I18n AppLog
   │   ├─ util/     Json Ids
   │   └─ ui/       MainView EditorCanvas DiagramPainter PropertiesPanel Dialogs
   │                FloatingMenu ModalHost ThemeManager Fonts Icons UiKit ImageExporter FxTextMeasurer
   └─ resources/    css/{base,light,dark}.css  i18n/messages_{it,en}.properties
                    fonts/ (Inter + Font Awesome 6 Free)  icons/er-maker.png
```

### Dove salva i file sul PC dell'utente

| Cartella | Contenuto |
|---|---|
| `%APPDATA%\ER-Maker\settings.properties` | tema, lingua, autosave, ultime cartelle, file recenti |
| `%APPDATA%\ER-Maker\autosave\recovery.erm` | copia di recupero di un progetto *senza nome* |
| `%APPDATA%\ER-Maker\logs\error.log` | errori inattesi (utile per l'assistenza) |
| `Documenti\ER-Maker\Progetti` | cartella proposta per salvare i progetti `.erm` |
| `Documenti\ER-Maker\Esportazioni` | cartella proposta per PNG/JPG/SVG/JSON/XML |

---------------------------------------------------------------------------

## 3. Funzioni

**File e formati** (menu *File*, pulsante *Salva* e pulsante *Esporta*)

| Formato | Import | Export | Note |
|---|---|---|---|
| `.erm` (progetto) | ✔ | ✔ | JSON UTF-8, formato proprietario di ER-Maker |
| `.json` | ✔ | ✔ | stessi campi dello stato della pagina web → compatibile con essa |
| `.xml` | ✔ | ✔ | interscambio dati (`<erModel>`) |
| `.png` / `.jpg` | – | ✔ | sfondo bianco con griglia, fino a 2× (max 4096 px) |
| `.svg` | – | ✔ | vettoriale |

JSON/XML importati restano "non salvati" finché non li salvi come `.erm`.
Doppio click su un `.erm` (se associato dall'installer) apre il progetto.

**Impostazioni** (ingranaggio in alto a destra, `Ctrl+,`): tema chiaro/scuro · lingua IT/EN ·
salvataggio automatico on/off con intervallo 1, 2, 5, 10, 15, 30 min · apertura delle cartelle dati.
Il salvataggio automatico scrive nel file del progetto se esiste, altrimenti in `recovery.erm`;
alla riapertura dopo una chiusura anomala viene proposto il ripristino.

**Scorciatoie**: `Ctrl+N/O/S` · `Ctrl+Shift+S` salva con nome · `Ctrl+E` esporta · `Ctrl+Z / Y` (o frecce ← →) ·
`Ctrl+C/X/V/D` · `Canc` · `Esc` · tasto destro: menu / trascinamento canvas · rotella: zoom.

---------------------------------------------------------------------------

## 4. Fedeltà grafica rispetto alla pagina web

Replicati: colori (palette Tailwind), font **Inter** e icone **Font Awesome 6** incorporati,
dimensioni di header/sidebar/pannello, griglia a punti 24 px, forma di entità/relazione/etichette,
anello di selezione e di "partenza" (giallo), menu contestuali, popover cardinalità, banner "Collega",
modali, tema scuro.

Differenze volute (necessarie alle nuove funzioni): nell'header ci sono in più i pulsanti **File**,
**Salva** e **Impostazioni**; il pulsante "Esporta JPG" è diventato **Esporta** (più formati);
l'incolla mantiene le posizioni relative degli elementi copiati (la pagina li sovrapponeva).

Piccole differenze inevitabili: l'antialiasing/hinting del testo di JavaFX non è identico a quello del browser,
quindi una larghezza di pochi pixel può variare; il blur dello sfondo dei modali non esiste in JavaFX.

---------------------------------------------------------------------------

## 5. Stato della verifica (leggere)

Verificato automaticamente (in un ambiente senza JavaFX né Windows):

* logica dell'editor, undo/redo (50 passi), copia/incolla, collegamenti, formato `.erm`, import del JSON
  della pagina web, `settings`, esportazioni **SVG e XML** (documenti ben formati, XXE bloccato) →
  `run-tests.bat` (tutti i test passano);
* coerenza del codice dell'interfaccia contro stub delle API JavaFX (nessun errore di compilazione dopo
  la correzione di un bug trovato in questo modo), chiavi di traduzione IT/EN complete,
  classi CSS e variabili di tema presenti in entrambi i temi.

**NON** verificato: l'avvio reale della finestra JavaFX, l'aspetto pixel per pixel, la build Gradle/jlink/jpackage
e l'installer su Windows (qui non erano disponibili). Quindi al primo avvio potrebbe comparire un errore
residuo: in tal caso copia il testo completo dell'errore (la finestra del terminale di `run-dev.bat`
e il file `%APPDATA%\ER-Maker\logs\error.log`) e lo correggo.

---------------------------------------------------------------------------

## 6. Problemi comuni

| Messaggio / sintomo | Soluzione |
|---|---|
| `Non trovo il JDK (comando javac)` | Installa JDK 21 (non JRE) e riapri il terminale / controlla `JAVA_HOME` e `PATH` |
| `Download di Gradle non riuscito` | Controlla internet/proxy, oppure estrai manualmente Gradle 8.10.2 in `.tools\gradle-8.10.2` |
| `Could not resolve org.openjfx…` | Serve internet alla prima build (Maven Central); dietro proxy imposta `systemProp.https.proxyHost` in `gradle.properties` |
| `jpackage … WiX` | Non serve se usi Inno Setup; altrimenti installa WiX Toolset **3.x** (non 4/5) |
| `Plugin … org.beryx.jlink not found` | Verifica internet; la versione del plugin è in `build.gradle` |
| Antivirus/SmartScreen segnala l'`.exe` | Normale per software non firmato: serve un certificato di firma del codice (vedi sotto) |
| Icone/lettere diverse | Verifica che `src/main/resources/fonts/` contenga i 7 file `.ttf` |

---------------------------------------------------------------------------

## 7. Prossimi passi consigliati

1. Eseguire `run-dev.bat` e confrontare a video con `ER-Maker.html`; annotare le differenze di spaziatura
   (si regolano in `base.css` e in `LayoutEngine`).
2. Aggiungere test JUnit 5 (in `src/test/java`) sopra a quelli in `tests/`.
3. Firmare `ER-Maker.exe` e l'installer (certificato Authenticode) per evitare gli avvisi SmartScreen.
4. Sostituire `packaging/LICENSE.txt` con la tua licenza.
5. Facoltativo: istanza singola (apertura file in finestra già aperta), auto-aggiornamento, layout automatico del diagramma.

Licenze di terze parti: vedi `THIRD-PARTY-NOTICES.txt` (JavaFX/OpenJDK GPL+CE, Inter OFL, Font Awesome Free).
