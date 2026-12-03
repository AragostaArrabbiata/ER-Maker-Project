# Aggiornamenti di ER-Maker (GitHub Releases)

Tutto parte da un'unica cosa: **il tag di versione** (`v3.0.1`) che crei su GitHub. Il workflow
`.github/workflows/build-zips.yml` costruisce ogni versione dell'app con quel numero, li pubblica nella **Release** e le app
controllano la Release per sapere se esiste una versione più nuova.

```
«Run workflow» con la versione 3.0.1   (oppure: git tag v3.0.1 + git push)
                         │
        GitHub Actions: prepare (legge la versione dal tag)
                         │
   ┌──────────┬──────────┼───────────┬───────────┐
 Windows     Linux    macOS ×2     Android      (ognuno: costruisce + PROVA l'app impacchettata)
   └──────────┴──────────┼───────────┴───────────┘
                         ▼
          Release v3.0.1  = 4 zip desktop + ER-Maker-Android.zip + ER-Maker-Android.apk + SHA256SUMS.txt
                         │                       (+ note di rilascio)
        ┌────────────────┼──────────────────────────┐
        ▼                ▼                          ▼
   App desktop      App Android              Sito web (GitHub Pages, cartella docs/)
   «Aggiorna ora»   «Aggiorna ora»           job «Sito web»: docs/downloads/ + version.json + sw.js + index.html
                                             con la nuova versione, commit automatico sul ramo principale
```

## Come fare una release (tutto da GitHub, senza comandi sul tuo PC)

1. **Modifica il codice** direttamente su github.com (apri il file e premi la matita, oppure premi il tasto `.` nella pagina del repository per
   aprire l'editor completo) e salva con *Commit changes* su `main`. Se preferisci puoi lavorare in locale e fare `git push`: è uguale.
2. *(facoltativo)* crea il file `release-notes/v3.0.2.md` (con il numero della versione nuova): è il testo che le app mostrano nella finestra
   «Aggiornamento disponibile». Se non c'è, GitHub genera l'elenco delle modifiche da solo.
3. Vai su **Actions → Build e Release ER-Maker → Run workflow**, scrivi la **versione** (es. `3.0.2`) e premi *Run workflow*.
4. Aspetta circa 30 minuti. Il workflow, nell'ordine: prova il codice (test) → costruisce Windows, Linux, macOS ×2 e Android in parallelo →
   prova le app costruite → **crea da solo il tag `v3.0.2` e la Release** con tutti i file.
5. Fine: le app installate si accorgono della versione nuova (**ad ogni avvio**, quando si torna nell'app dopo mezz'ora e comunque ogni poche ore)
   e propongono **Aggiorna ora**. Subito dopo il job **Sito web** aggiorna da solo il sito (vedi sotto): niente da caricare a mano.

* **Solo prova:** *Run workflow* con la versione **vuota** costruisce e controlla tutto ma **non pubblica nulla**. Conviene farlo dopo modifiche grosse.
* **Con i comandi git** (alternativa): `git tag v3.0.2` e `git push origin v3.0.2` fanno la stessa cosa.
* Formato: `MAJOR.MINOR.PATCH` (minor e patch < 1000): `3.0.2`, `3.1.0`, `4.0.0`. Con suffisso (`3.1.0-beta.1`) è una *pre-release*:
  GitHub non la considera «latest» e **le app non la propongono**.
* Il numero deve essere **sempre nuovo**: il workflow rifiuta una versione il cui tag esiste già. Se sbagli, cancella tag e Release su GitHub e rifai.
* Quanto cambiare il numero: `3.0.1` → correzioni piccole · `3.1.0` → funzioni nuove · `4.0.0` → cambiamenti grandi.

## Se un job diventa rosso

Apri l'esecuzione in *Actions*, clicca il job rosso e leggi l'ultimo messaggio. I casi più frequenti:

| Messaggio | Cosa fare |
|---|---|
| **«The job was not acquired by Runner of type hosted even after multiple attempts»** (di solito *macOS Apple Silicon*) | **Non è un errore del progetto**: GitHub non ha runner Mac Apple Silicon liberi (capienza). Il workflow riprova da solo su un altro gruppo di runner (`macos-26`). Se anche quello fallisce: nella pagina dell'esecuzione premi **Re-run failed jobs** (rifà solo i job rossi, i file già costruiti restano). Se hai fretta: *Run workflow* con la spunta **Salta Apple Silicon**; la release esce senza lo zip Apple Silicon e la completi dopo con *Run workflow* scegliendo come ramo il **tag** della release (versione vuota). |
| *Test* rosso | Un test della logica è fallito: nessuna build parte. Apri il job per vedere quale. |
| *Android*: «Manca la chiave di firma» | Mancano i Secrets (sezione «Chiave di firma»). |
| «Prova versione e collegamento» rosso | L'app impacchettata non si collega a GitHub: controlla `jdk.crypto.ec` in `build.gradle`. |
| «Il tag v… esiste già» | Usa una versione nuova. |

Note: `macos-14` è stato dismesso il 2 novembre 2026: i runner Apple Silicon validi sono `macos-15` e `macos-26` (`macos-latest` = `macos-26`).

## File della Release (nomi fissi, usati dagli aggiornamenti)

| File | Chi lo usa |
|---|---|
| `ER-Maker-Windows.zip` | app Windows: scaricato dall'aggiornamento automatico |
| `ER-Maker-Linux.zip` | app Linux (x64) |
| `ER-Maker-macOS.zip` | app macOS Intel |
| `ER-Maker-macOS-AppleSilicon.zip` | app macOS Apple Silicon (M1+) |
| `ER-Maker-Android.apk` | app Android: scaricato dall'aggiornamento automatico |
| `ER-Maker-Android.zip` | apk + istruzioni, per chi scarica a mano |
| `SHA256SUMS.txt` | impronte SHA-256: le app le controllano prima di installare |

## Come si comporta ogni versione

### Desktop (Windows, macOS, Linux)

* **Quando controlla:** 4 secondi dopo l'avvio e poi ogni 6 ore (non più di una volta ogni 30 minuti). Si disattiva in
  *Impostazioni → Aggiornamenti*, dove c'è anche **Controlla ora**.
* **Cosa controlla:** `GET api.github.com/repos/<repo>/releases/latest` e confronta `tag_name` con la versione in uso
  (regole semver: `3.10.0 > 3.9.9`, `3.0.0-beta < 3.0.0`).
  Se l'API risponde «troppe richieste» (limite di 60/ora per IP: succede in scuole e uffici dove molti PC escono con lo stesso IP) l'app
  ripiega sulla pagina `github.com/<repo>/releases/latest`, che indica lo stesso tag senza quel limite.
* **Se c'è una versione nuova:** subito dopo l'avvio si apre la finestra con le **note di rilascio** e i pulsanti *Più tardi* / **Aggiorna ora**.
  Più tardi (mentre lavori) non si apre nulla di invadente: compare solo il pulsante **Aggiorna ora** nella barra in alto e una notifica.
* **«Aggiorna ora»:**
  1. scarica lo zip della propria piattaforma (barra di avanzamento, si può annullare);
  2. controlla l'impronta **SHA-256** (da GitHub o da `SHA256SUMS.txt`) e che dentro ci sia davvero un'app ER-Maker;
  3. lo estrae accanto all'app in `ER-Maker.update` (stesso disco), conservando i permessi di esecuzione;
  4. se ci sono modifiche non salvate chiede *Salva / Non salvare / Annulla* (come «Esci»): **non si perde mai lavoro**;
  5. avvia un piccolo script indipendente e chiude l'app. Lo script aspetta che l'app sia terminata (su Windows i file in uso non si
     possono spostare), sposta la cartella vecchia in `ER-Maker.old`, mette al suo posto la nuova, cancella la vecchia e
     **riapre ER-Maker con il progetto che era aperto**. Se qualcosa fallisce rimette a posto la versione precedente.
* **Dati:** impostazioni, salvataggi automatici e progetti stanno fuori dalla cartella dell'app: l'aggiornamento non li tocca.
* **Quando NON può aggiornarsi da solo** (l'app lo dice e propone «Apri la pagina di download»): avviata da IDE/Gradle, cartella non
  scrivibile (es. *Programmi*, `/opt`), macOS che la avvia da una copia temporanea (sposta `ER-Maker.app` in *Applicazioni*), computer
  senza uno zip dedicato (Linux ARM, Windows ARM).
* **Se il PC è offline** non succede nulla (nessun errore all'avvio); *Controlla ora* in Impostazioni lo segnala.
* **Windows:** durante la sostituzione compare per qualche secondo una finestra scura ridotta a icona («ER-Maker aggiornamento»).
  Il registro dell'operazione è in `%APPDATA%\ER-Maker\updates\update.log` (Linux/macOS: `updates/update.log` nella cartella dati).

### Web (browser / PWA)

Obiettivo: **mai perdere il lavoro** per un ricaricamento a sorpresa.

* Dopo la Release il job **Sito web** del workflow: scarica dalla Release gli stessi file (4 zip + apk) e li mette in `docs/downloads/`
  (al posto dei vecchi), scrive la versione in `docs/index.html`, `docs/sw.js` e `docs/version.json` (`scripts/stamp-web.sh`) e fa un commit
  automatico («Sito web: versione X») sul ramo principale. GitHub Pages ripubblica il sito da solo in 1-2 minuti.
  Se il sito è già a una versione più recente (rifai una release vecchia) non lo cambia.
* Il **service worker** (`sw.js`) cambia a ogni release: il browser lo scarica da solo e prepara la nuova versione **in background**.
  Non ricarica mai la pagina (nessun `controllerchange → reload`) e non toglie la cache a chi sta lavorando.
* La pagina (anche installata come app) controlla `version.json` (senza cache) dopo 4 secondi, poi ogni 30 minuti, quando si torna sulla scheda
  e quando torna la rete. Se è più nuovo compare il messaggio **«Nuovo aggiornamento — È disponibile la nuova versione X»** con il pulsante **OK**.
  **OK** conferma il campo in modifica, **salva il disegno in `localStorage`** (la stessa chiave dell'autosalvataggio) e ricarica con la versione nuova.
  Se chiudi il messaggio senza premere OK resta in basso a sinistra un promemoria («Aggiorna · Più tardi»).
  Chi non fa nulla riceve la versione nuova **da solo al prossimo caricamento** della pagina (le navigazioni vanno prima in rete).
* Offline funziona con l'ultima versione già vista.
* Il pulsante **Scarica app** offre i file di `docs/downloads/` (quelli elencati in `version.json`, quindi sempre quelli dell'ultima release);
  se `version.json` non c'è (prove in locale) usa `releases/latest/download/<file>` di GitHub. In fondo c'è il link a tutte le versioni su GitHub.
* Ogni release aggiunge in git circa 130 MB (gli zip nuovi; i vecchi restano nella storia). Un file non può superare 100 MB (limite di GitHub) e il
  sito pubblicato 1 GB. Se il repository diventa troppo grande: *Settings → Pages → Source = GitHub Actions* e dimmelo, passo il sito a una
  pubblicazione che non salva gli zip nel repository.

### Android (APK da GitHub)

* All'avvio (3,5 s dopo), ogni volta che si **torna nell'app** dopo almeno 30 minuti e comunque ogni ora mentre è aperta, il codice nativo legge l'ultima Release e
  confronta `versionName`.
* Se c'è una versione nuova: **popup «Aggiornamento disponibile»** con versione installata → nuova, note, **link «Vedi su GitHub»** e **Aggiorna ora**.
  Con *Più tardi* resta un promemoria in basso; il popup completo ricompare per ogni versione nuova.
* **Aggiorna ora:** se Android non ha ancora consentito a ER-Maker di «installare app sconosciute», apre la schermata giusta (una volta sola) e
  chiede di riprovare. Poi scarica `ER-Maker-Android.apk` **in background** con avanzamento, controlla **SHA-256, nome del pacchetto, versionCode e firma**,
  e avvia l'**installer di sistema**. Android sostituisce l'app **mantenendo i dati** (progetto salvato nel `localStorage` compreso; il lavoro viene
  comunque salvato un attimo prima).
* Dopo l'installazione Android non riapre l'app da solo: nell'installer basta toccare **Apri**.
* Il browser interno (WebView) apre solo la pagina dell'app; ogni altro indirizzo va nel browser del telefono.

## Configurazione da fare UNA volta

### 1. Chiave di firma Android (obbligatoria per le release)

Android aggiorna un'app **solo** se il nuovo apk è firmato con la **stessa chiave** di quello installato. Una build «debug» crea una chiave
diversa su ogni computer (e su ogni esecuzione di GitHub Actions): gli utenti non potrebbero mai aggiornarsi. Serve una chiave tua, **sempre la stessa**.

```
keytool -genkeypair -v -keystore er-maker-release.jks -alias ermaker -keyalg RSA -keysize 2048 -validity 10000
```

Poi su GitHub: *Settings → Secrets and variables → Actions → New repository secret*:

| Secret | Valore |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | contenuto del file in base64: Linux/Mac `base64 -w0 er-maker-release.jks` · Windows PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("er-maker-release.jks"))` |
| `ANDROID_KEYSTORE_PASSWORD` | password del keystore |
| `ANDROID_KEY_ALIAS` | `ermaker` (l'alias scelto) |
| `ANDROID_KEY_PASSWORD` | password della chiave (se è la stessa del keystore si può omettere) |

**Conserva `er-maker-release.jks` e le password in un posto sicuro (anche fuori dal repository: è già escluso da `.gitignore`).
Se la perdi non potrai più pubblicare aggiornamenti che Android accetta sopra le installazioni esistenti.**
Per i tag il workflow si ferma con un messaggio chiaro se i Secrets mancano, invece di pubblicare un apk che nessuno potrebbe aggiornare.

> **Prima volta:** chi ha già installato un apk costruito in precedenza (firmato con un'altra chiave, tipicamente quella di debug del tuo PC)
> non potrà aggiornarlo: deve **esportare i progetti, disinstallare ER-Maker e installare** la prima versione firmata con la chiave nuova.
> Da quel momento in poi gli aggiornamenti funzionano. (Se vuoi evitarlo per le installazioni fatte con l'apk costruito sul tuo PC,
> puoi usare come keystore proprio il tuo `~/.android/debug.keystore`: alias `androiddebugkey`, password `android`.)

### 2. Sito web su GitHub Pages

*Settings → Pages → Source = Deploy from a branch → ramo `main`, cartella `/docs`* (se il sito già funziona è già così). Non serve altro: ogni release
stabile aggiorna il sito da sola (job «Sito web»). Condizioni:

* il ramo principale deve accettare i commit del workflow (se è protetto: *Settings → Branches →* regola → *Allow specified actors to bypass* → bot di GitHub Actions);
* per **non** aggiornare il sito a ogni release: *Settings → Secrets and variables → Actions → Variables → New* `DEPLOY_WEB` = `false`;
* le pre-release (`3.1.0-beta.1`) non toccano il sito.

Se il sito sta altrove (Netlify, ecc.): dopo ogni release esegui `sh scripts/stamp-web.sh 3.0.1 utente/repo ER-Maker-Windows.zip ...` su una copia della cartella `docs/` e pubblicala.

## Verifiche automatiche (cosa ti protegge)

* **Il workflow prova l'app già impacchettata** (Windows, Linux, macOS): esegue `ER-Maker --update-selftest` e pretende che riporti la versione del
  tag e riesca a collegarsi a GitHub in HTTPS. Serve perché il runtime ridotto di jlink **non include** `jdk.crypto.ec` se non glielo si chiede
  (è nelle opzioni di jlink in `build.gradle`): senza, ogni aggiornamento fallirebbe in silenzio.
* Controllo del tag (formato), dei sei file attesi e dell'apk (`versionName`, firma con `apksigner` e presenza di `assets/index.html`) prima di pubblicare.
* Gradle (`syncWeb`) **fallisce** se manca `docs/index.html`: prima la build Android finiva lo stesso e l'apk partiva con «net::ERR_FILE_NOT_FOUND».
* `run-tests.bat` / `run-tests.sh`: `UpdateTest` verifica confronto versioni, lettura della Release (anche col limite dell'API), download,
  SHA-256, annullamento, estrazione zip (permessi, collegamenti simbolici, zip-slip) e lo script di sostituzione (percorsi con spazi e accenti, ripristino in caso di errore).

## Sicurezza

* Si scarica solo da `github.com` / `*.githubusercontent.com` in HTTPS (anche dopo i redirect).
* Impronta SHA-256 controllata; zip estratto con protezione «zip slip»; si sostituisce solo una cartella che contiene davvero un'app ER-Maker
  (ER-Maker.exe + `app/ER-Maker.cfg`, oppure `bin/ER-Maker`, oppure `ER-Maker.app`).
* Android: pacchetto, versionCode e **firma** devono coincidere prima di aprire l'installer.
* Limite onesto: chi controlla il repository controlla anche le Release. Per proteggersi da un account compromesso servirebbe una firma
  digitale delle release con una chiave tenuta fuori da GitHub (non inclusa).

## Problemi comuni

| Sintomo | Causa e rimedio |
|---|---|
| Il workflow Android si ferma: «Manca la chiave di firma» | Mancano i Secrets (sezione 1). |
| Android: «L'app non è stata installata» / «firma diversa» | L'apk installato è firmato con un'altra chiave: disinstalla e reinstalla una volta. |
| Android non mostra il popup | La versione installata è già l'ultima, o la Release non ha `ER-Maker-Android.apk`, o è una pre-release. |
| Desktop: «Aggiorna ora» diventa «Apri la pagina di download» | Cartella non scrivibile, macOS «translocata», avvio da IDE: vedi sopra. |
| Il workflow fallisce a «Prova versione e collegamento» | L'app impacchettata non si collega a GitHub: controlla `jdk.crypto.ec` in `build.gradle`. |
| Nessun aggiornamento proposto su un PC | Sei offline, hai disattivato il controllo, o l'ultima Release è una pre-release / ha lo stesso numero. |
| Diagnostica | `ER-Maker --update-selftest` stampa versione, sistema, zip scelto, supporto all'auto-aggiornamento ed esito del collegamento. |
