# Ginus LongShot

**Screenshot lunghi a scorrimento su Android, salvati come JPG o PDF.**

![Versione](https://img.shields.io/badge/versione-1.3.1-1fc4a8) ![Android](https://img.shields.io/badge/Android-11%2B-3ddc84) ![Licenza](https://img.shields.io/badge/licenza-MIT-blue)

## In English

Ginus LongShot is an Android app (11+) that captures a whole scrolling page — AI chats, articles, conversations — and saves it as one long JPG or PDF. It scrolls by itself (Auto mode) or follows your finger (Manual mode), then stitches all frames together, hiding fixed headers, chat boxes and floating buttons. It can also capture a public web page from a link. Everything stays on the phone: no server, no tracking. To install, download the APK from the [latest release](https://github.com/GinusWorksHub/ginus-longshot/releases/latest) and enable the app in Android's Accessibility settings. Documentation is in Italian.

## Cos'è

Lo screenshot a scorrimento di Android si ferma dopo 3-4 schermate e spesso non funziona dentro le chat. **Ginus LongShot** cattura una pagina intera, anche lunghissima, e la salva come **JPG lungo** o **PDF**.

È nato per conservare le conversazioni con le chat IA, che scorrono dentro un riquadro e hanno intestazioni, box «scrivi» e pulsanti flottanti che rovinano le giunzioni. Con il tempo è diventato uno strumento generale per qualsiasi app.

## Funzioni principali

- **⬇ Auto**: l'app scorre da sola e si ferma a fine pagina, con una doppia vibrazione.
  - **Precisa**: si ferma per ogni foto, massima affidabilità.
  - **Speed**: scorrimento continuo, 2-3 volte più rapida, velocità da 1 a 5.
- **✋ Manuale**: scorri tu, e l'app scatta ogni volta che ti fermi.
- **Giunzioni intelligenti**: riconosce intestazioni, barre in basso e pulsanti flottanti e cuce nello spazio vuoto fra le righe di testo.
- **🌐 Cattura da link**: *Condividi → LongShot* dal browser, oppure incolla un link.
- **Anteprima a piena qualità** con ritaglio, «⟳ Ricalcola giunzioni» e condivisione.
- **Esportazione** in JPG (oltre 65.535 px diviso in più parti) o PDF (pagina unica lunga o A4 con tagli puliti).
- **Privacy**: niente server, niente pubblicità, nessun dato esce dal telefono.

## Schermate

| Schermata principale | Impostazioni | Pronto per catturare |
| :---: | :---: | :---: |
| <img src="docs/img/01_home.png" width="230" alt="Schermata principale"> | <img src="docs/img/08_impostazioni.png" width="230" alt="Impostazioni"> | <img src="docs/img/06_pronto.png" width="230" alt="Accessibilità attiva"> |

Tutte le schermate, passo per passo, sono nel [manuale](docs/MANUALE.md).

## Come funziona

```mermaid
flowchart TD
    A[Avvia cattura] --> B[Android chiede il permesso<br/>di registrare lo schermo]
    B --> C{Modo}
    C -->|Auto| D[Il servizio di Accessibilità<br/>fa gli swipe]
    C -->|Manuale| E[Scorri tu e ti fermi]
    D --> F[Foto PNG + impronta di ogni cattura]
    E --> F
    F --> G[Fine pagina o ✓ Fine]
    G --> H[Composer: trova le parti fisse<br/>e lo spostamento fra le foto]
    H --> I[Cuciture nello spazio vuoto<br/>fra le righe di testo]
    I --> J[Anteprima a piena qualità]
    J --> K[JPG lungo<br/>Immagini/GinusLongShot]
    J --> L[PDF<br/>Documenti/GinusLongShot]
```

## Documentazione

- [Installazione](docs/INSTALL.md): dall'APK, permessi e perché servono, come ricompilare.
- [Manuale](docs/MANUALE.md): uso quotidiano con le schermate.
- [Storia del progetto](docs/STORIA.md): idea, scelte tecniche, difficoltà e versioni.
- [Note](docs/NOTE.md): limiti noti e sviluppi futuri.

## Struttura del codice

```text
app/src/main/java/it/ginusworks/longshot/
  MainActivity, SettingsActivity, InfoActivity, PreviewActivity   schermate
  CaptureService      cattura dello schermo (MediaProjection), modi Auto e Manuale
  LsA11yService       swipe automatici e pannellino flottante (Accessibilità)
  WebCaptureActivity  cattura da link con un browser interno
  RawStore, Session   catture grezze e strisce salvate nella cache
  Exporter            salvataggio JPG / PDF
  core/               Java puro, testabile sul PC
    Composer, Stitcher, FastSelector, FrameFeat   cucitura
    CutPlanner                                    tagli puliti
    JpegEncoder, PdfWriter                        scrittori fatti a mano
test/                 test della cucitura sul PC
build.sh              compilazione senza Gradle
```

## Crediti

Progetto di **GinusWorks**, realizzato in collaborazione con Claude (Anthropic).

Non usa librerie esterne: solo le API di Android e di Java. L'encoder JPEG e il writer PDF sono scritti da zero. Gli strumenti di compilazione sono quelli dell'SDK Android (aapt2, d8/dx, zipalign, apksigner) e il JDK.

Licenza [MIT](LICENSE).
