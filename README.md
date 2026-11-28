# ER-Maker 3.0 — applicazione desktop (Java + JavaFX)

Riscrittura in Java dell'editor di modelli Entità-Relazione `ER-Maker.html`:
stesso layout (header 56 px, barra laterale 64 px, canvas con griglia, pannello proprietà 320 px),
con in più file di progetto `.erm`, import/export, impostazioni, salvataggio automatico, tema chiaro/scuro,
italiano/inglese in tempo reale, **diagrammi UML (classi)**, installer per Windows/Linux/macOS,
versione web (`web/`) e app Android (`android/`).

---------------------------------------------------------------------------

## 1. Avvio rapido (Windows)

Prerequisito unico: **JDK 21** (non il solo JRE), es. Eclipse Temurin → https://adoptium.net
(spuntare "Set JAVA_HOME" e "Add to PATH" durante l'installazione). Serve internet la prima volta.

| Cosa vuoi fare | Comando (doppio click) |
|---|---|
| Provare l'app subito | `run-dev.bat` |
| Verificare la logica (senza interfaccia) | `run-tests.bat` |
| Creare `ER-Maker.exe` + installer | `build-installer.bat` |
| Creare lo zip da distribuire (con disinstallatore) | `build-zip-windows.bat` |

`build-installer.bat`:
1. controlla il JDK (≥ 17, con `jpackage`);
2. scarica **Gradle 8.10.2** in `.tools\` (una sola volta; non serve installare Gradle);
3. compila, crea il runtime Java ridotto (jlink) e `build\jpackage\ER-Maker\ER-Maker.exe`
   → **app portabile già funzionante**, senza Java installato sul PC di destinazione;
4. se trova **Inno Setup 6** (gratuito, https://jrsoftware.org/isdl.php) crea
   `dist\ER-Maker-Setup-3.0.0.exe`: procedura guidata IT/EN, scorciatoie, associazione file `.erm`,
   **disinstallatore**: chiede una sola conferma (predefinito *Sì*) e poi elimina **tutto**: la cartella del
   programma, `%APPDATA%\ER-Maker` e `Documenti\ER-Maker` (impostazioni, salvataggi automatici, **progetti ed
   esportazioni**: non sono recuperabili). Con `/SILENT` o `/VERYSILENT` cancella senza chiedere.
   In alternativa usa **WiX 3.x** via `jpackage`.

Su Linux/macOS: `./run-dev.sh`, `./run-tests.sh`, `./build-installer-linux.sh`, `./build-installer-mac.sh` (vedi sezione 8).
Il pacchetto `.exe` si costruisce solo su Windows, quelli Linux/macOS solo sul rispettivo sistema.

### Zip da distribuire al pubblico (uno per sistema operativo)

Ogni sistema ha il suo zip, con **un'unica cartella `ER-Maker`** dentro: app pronta (runtime Java incluso, nessuna installazione),
file di disinstallazione e `LEGGIMI.txt`. La pagina web (`web/`) fa scegliere all'utente tra i 4.

| Sistema | Si crea con (sul sistema indicato) | File in `dist/` | Dentro la cartella `ER-Maker` |
|---|---|---|---|
| Windows | `build-zip-windows.bat` (Windows) | `ER-Maker-Windows.zip` | `ER-Maker.exe`, `Disinstalla-ER-Maker.bat` |
| Linux | `./build-zip-linux.sh` (Linux) | `ER-Maker-Linux.zip` | `bin/ER-Maker`, `Disinstalla-ER-Maker.sh` |
| macOS | `./build-zip-mac.sh` (Mac) | `ER-Maker-macOS.zip` | `ER-Maker.app`, `Disinstalla ER-Maker.command` |
| Android | `build-zip-android.bat` / `./build-zip-android.sh` (serve l'Android SDK) | `ER-Maker-Android.zip` | `ER-Maker.apk`, `LEGGIMI.txt` |

Windows, Linux e macOS vanno costruiti **ciascuno sul proprio sistema** (il runtime Java e JavaFX sono specifici della piattaforma;
Intel e Apple Silicon richiedono due Mac diversi). Poi `make-downloads.bat/.sh` copia gli zip in `web/downloads/` per il sito.

**Senza avere Linux, Mac o l'Android SDK**: il workflow `.github/workflows/build-zips.yml` costruisce gli zip su GitHub (macchine Windows,
Linux, macOS Intel e Apple Silicon, Android). Lo avvii da *Actions → Build zip ER-Maker → Run workflow* e, nella pagina dell'esecuzione, scarichi gli artifact:
ognuno **è già lo zip finito** (`ER-Maker-Windows.zip`, `-Linux.zip`, `-macOS.zip`, `-macOS-AppleSilicon.zip`, `-Android.zip`),
senza uno zip dentro lo zip (`archive: false` di `upload-artifact` v7). Se crei un tag `v…` (es. `v3.0.1`) gli zip vengono allegati anche a una Release.
La build Apple Silicon usa l'etichetta fissa `macos-15` (arm64) e l'app viene firmata "ad-hoc" (necessario sui chip M1+). Lo zip `ER-Maker-macOS.zip`
e' la versione Intel (gira su tutti i Mac, su quelli Apple Silicon con Rosetta); la versione nativa e' `ER-Maker-macOS-AppleSilicon.zip`.

**Disinstallazione** (doppio click sul file dentro la cartella `ER-Maker`): mostra cosa verra' eliminato, chiede **una** conferma
(predefinito *Sì*) e poi cancella la cartella intera del programma e le cartelle dei dati. Senza domande: `/yes` (Windows) o `--yes` (Linux/macOS).

| Sistema | Cartelle eliminate oltre alla cartella del programma |
|---|---|
| Windows | `%APPDATA%\ER-Maker` (salvataggi automatici e impostazioni), `Documenti\ER-Maker` (progetti ed esportazioni) |
| Linux | `~/.config/er-maker`, `~/Documents/ER-Maker` |
| macOS | `~/Library/Application Support/ER-Maker` (+ `Caches`, `Logs`), `~/Documents/ER-Maker`, `ER-Maker.app` in Applicazioni |
| Android | nessun file: si disinstalla dalle Impostazioni di Android, che toglie anche i dati interni dell'app |

I progetti in `Documenti\ER-Maker` **non sono recuperabili** dopo la disinstallazione. Per sicurezza il disinstallatore non cancella nulla
se non si trova nella cartella di ER-Maker (controlla `ER-Maker.exe` / `bin/ER-Maker` / `ER-Maker.app`) e rifiuta Desktop, Documenti e Download.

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
├─ run-dev.bat  run-tests.bat  build-installer.bat      script Windows (.sh equivalenti per Linux/macOS)
├─ build-installer-linux.sh  build-installer-mac.sh  build-apk.bat/.sh  make-downloads.bat/.sh
├─ build-zip-windows.bat  build-zip-linux.sh  build-zip-mac.sh  build-zip-android.bat/.sh   zip da distribuire
├─ .github/workflows/build-zips.yml   costruisce i 4 zip su GitHub Actions
├─ tools/            check-jdk  ensure-gradle  (.bat e .sh)
├─ packaging/        ER-Maker.iss (installer Windows), er-maker.ico, LICENSE.txt, erm-association.properties
│                    linux/ (install.sh uninstall.sh make-run.sh Disinstalla-ER-Maker.sh)   mac/ (uninstall-mac.command, Disinstalla ER-Maker.command)
│                    windows/ (Disinstalla-ER-Maker.bat)   android/   make-zip.sh   (LEGGIMI.txt in ogni cartella)
├─ web/              index.html (versione web/PWA), manifest, service worker, downloads/
├─ android/          progetto Android (WebView che mostra web/index.html)
├─ tests/            SelfTest.java  XmlTest.java  UmlTest.java   test della logica (senza JavaFX)
└─ src/main/
   ├─ java/module-info.java
   ├─ java/com/ermaker/
   │   ├─ Launcher.java  App.java
   │   ├─ model/    NodeType LinkKind UmlText ErAttribute ErEdge ErNode Project
   │   ├─ layout/   LayoutEngine NodeLayout Palette FontRole TextMeasurer UmlShapes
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

Verificato automaticamente (in un ambiente Linux senza schermo, senza Windows/macOS, senza Android SDK, senza internet):

* **compilazione dell'intero progetto contro le API JavaFX reali** (jar JavaFX 21.0.5 incluse in `build/jlinkbase`):
  nessun errore; chiavi di traduzione IT/EN presenti; classi CSS e variabili di tema presenti in entrambi i temi;
* logica dell'editor, undo/redo, copia/incolla, collegamenti ER e UML, classi con variabili e metodi,
  formato `.erm` (anche file vecchi senza UML e file della versione web), `settings`, esportazioni **SVG e XML**
  → `run-tests.bat` / `run-tests.sh`: 31 controlli storici + 41 sulla parte UML, tutti superati;
* disegno delle classi UML e di tutti i tipi di collegamento: controllato guardando l'SVG esportato
  (la geometria è la stessa usata a schermo);
* **versione web** provata in un browser (Chromium headless): apre il file `.erm` creato dall'app Java e viceversa,
  crea entità/relazioni/classi e collegamenti, undo/redo, salva `.erm`, esporta SVG e PNG, schermo da telefono, service worker;
* installer **Linux** `.run` (installazione, icona, associazione `.erm`, disinstallazione che toglie programma, impostazioni
  e `Documenti/ER-Maker` lasciando gli altri file) provato in una cartella home di prova, con un finto programma.

**NON** verificato (qui non era possibile): l'avvio reale della finestra JavaFX e l'aspetto pixel per pixel delle novità UML
a schermo; la build Gradle/jlink/jpackage; l'installer **Windows** (Inno Setup, incluso il nuovo codice di disinstallazione);
la creazione di `.deb`/`.rpm`/`.dmg`; la compilazione dell'app **Android** e dell'`.apk`; il funzionamento su Mac e su telefoni reali.
Al primo avvio potrebbe quindi comparire un errore residuo: copia il testo completo dell'errore (finestra del terminale di
`run-dev.bat` e il file `%APPDATA%\ER-Maker\logs\error.log`) e lo correggo.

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

## 7. Diagrammi UML (classi)

* Barra laterale: **Classe** (rettangolo giallo, come nell'esempio) e **UML** (menu con il tipo di collegamento).
* La classe ha tre parti: nome (grassetto), **variabili** (segno `-` automatico) e **metodi** (segno `+` automatico).
  Si scrivono nel pannello a destra, es. `height : double` e `getType()`. Per un altro segno lo scrivi tu: `+ id : int`, `# x`, `~ y`.
* Collegamenti UML (solo fra classi): associazione, ereditarietà (triangolo vuoto sull'arrivo), realizzazione
  (tratteggiata + triangolo), aggregazione (rombo vuoto sulla partenza), composizione (rombo pieno), dipendenza
  (tratteggiata + freccia). Si sceglie il tipo dal menu **UML** e si cliccano due classi (prima la partenza, poi l'arrivo).
  Cliccando la piccola etichetta del collegamento si può cambiare tipo, scegliere la molteplicità (`1`, `0..1`, `*`, `1..*`, `0..*`),
  scrivere un testo libero, **invertire la direzione** o eliminarlo. Entità/relazioni ER restano collegabili solo fra loro.
* Il formato `.erm` ha due campi nuovi (`methods` nei nodi di tipo `class`, `kind` negli edge): i file vecchi si aprono come prima.
  Anche XML (`<class>`, `<method>`, `kind=`) e SVG li supportano.

---------------------------------------------------------------------------

## 8. Linux, macOS, versione web e Android

**Linux** — `./build-installer-linux.sh` (da Linux; serve JDK 21, internet la prima volta, `binutils`) crea
`dist/ER-Maker-Setup-3.0.0-linux-x64.run` (+ `.deb` / `.rpm` se ci sono `dpkg-deb`+`fakeroot` / `rpmbuild`).
Installa con `sh ER-Maker-Setup-…run` (solo per te, senza sudo; con `sudo … --system` per tutti): menu applicazioni,
icona, comando `er-maker`, associazione `.erm`. **Disinstalla** con `sh ER-Maker-Setup-…run --uninstall --yes`
(oppure `~/.local/share/ER-Maker/uninstall.sh`): elimina programma, `~/.config/er-maker` e `~/Documents/ER-Maker`.
Per un `.deb` installato con apt: `sudo apt remove er-maker` e poi `packaging/linux/uninstall.sh --data-only --yes`.

**macOS** — `./build-installer-mac.sh` (da un Mac; Intel e Apple Silicon vanno costruiti ciascuno sul proprio tipo di Mac)
crea `dist/ER-Maker-3.0.0.dmg` (+ `.pkg` con `ERM_PKG=1`) e `Disinstalla ER-Maker.command`, che elimina app,
`~/Library/Application Support/ER-Maker` e `~/Documents/ER-Maker`. L'app non è firmata/notarizzata: al primo avvio
clic destro → Apri, oppure `xattr -dr com.apple.quarantine /Applications/ER-Maker.app`. Per firmarla serve un account Apple Developer.

**Web** — `web/index.html` è l'editor completo in un solo file (funzioni principali: entità, relazioni, classi UML, collegamenti,
rinomina, attributi/variabili/metodi, trascinamento, zoom con rotella o pizzico a due dita, undo/redo, salvataggio automatico nel
browser, apri/salva `.erm` compatibile con l'app desktop, export SVG/PNG). Non ha: temi scuri del disegno, import/export XML e JPG,
ridimensionamento manuale, copia/incolla. Si pubblica su qualsiasi hosting statico (GitHub Pages, Netlify…): copia l'intera cartella `web/`.
Con HTTPS diventa installabile come app (PWA) da Chrome/Safari e funziona offline. Il pulsante **Scarica app** propone i 4 zip
(`web/downloads/ER-Maker-Windows.zip`, `-macOS.zip`, `-macOS-AppleSilicon.zip`, `-Linux.zip`, `-Android.zip`), mettendo per primo il sistema rilevato:
i file si creano con i `build-zip-*` (vedi sezione 1) e si copiano nel sito con `make-downloads.bat/.sh`.

**Android (.apk)** — `build-apk.bat` / `./build-apk.sh` creano `dist/ER-Maker.apk` dal progetto `android/` (WebView che mostra
`web/index.html`, copiata a ogni build, con salvataggio/apertura file tramite il selettore di Android). L'interfaccia è la
stessa dell'app desktop (barra in alto, barra laterale, pannello proprietà, tema chiaro/scuro); le Impostazioni contengono solo
**lingua** e **tema chiaro/scuro**. Servono JDK 17+,
Android SDK (piattaforma 34 + build-tools) e internet. L'apk è firmato con la chiave di debug: va bene per installarlo a mano
(consenti "app sconosciute"); per il Play Store serve una build *release* firmata con la tua chiave. Senza Android SDK:
pubblica `web/` su HTTPS e genera l'apk gratis con https://www.pwabuilder.com. L'app JavaFX non può girare su Android.

---------------------------------------------------------------------------

## 9. Prossimi passi consigliati

1. Eseguire `run-dev.bat` e confrontare a video con `ER-Maker.html`; annotare le differenze di spaziatura
   (si regolano in `base.css` e in `LayoutEngine`).
2. Aggiungere test JUnit 5 (in `src/test/java`) sopra a quelli in `tests/`.
3. Firmare `ER-Maker.exe` e l'installer (certificato Authenticode) per evitare gli avvisi SmartScreen.
4. Sostituire `packaging/LICENSE.txt` con la tua licenza.
5. Facoltativo: istanza singola (apertura file in finestra già aperta), auto-aggiornamento, layout automatico del diagramma.

Licenze di terze parti: vedi `THIRD-PARTY-NOTICES.txt` (JavaFX/OpenJDK GPL+CE, Inter OFL, Font Awesome Free).
