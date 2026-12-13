# Storia del progetto

## L'idea

Lo screenshot a scorrimento di Android si ferma dopo 3-4 schermate. Dentro le chat IA spesso non funziona proprio, perché la conversazione scorre in un riquadro e non nella pagina. Serviva un modo per conservare intere conversazioni e articoli lunghi in un solo file, da rileggere, stampare o condividere.

Il problema sembra semplice: «scorri e fotografa». Il difficile è **unire bene le foto**. Fra due catture la pagina si è spostata di una quantità che non si conosce, e alcune parti dello schermo invece non si muovono affatto: l'intestazione, il box «scrivi», il pulsante ↓.

## Le scelte tecniche e i motivi

### Accessibilità + MediaProjection, senza root

- La **registrazione dello schermo** (MediaProjection) è l'unico modo ufficiale per fotografare le altre app.
- Il **servizio di Accessibilità** è l'unico modo ufficiale per fare swipe nelle altre app. Il suo overlay serve anche a mostrare il pannellino, senza chiedere il permesso «mostra sopra altre app».
- Il pannellino si nasconde a ogni scatto, così non finisce nell'immagine.

### Lo swipe «lento con pausa»

Uno swipe normale dà slancio alla pagina (fling), e lo spostamento diventa imprevedibile. LongShot fa uno swipe lento seguito da una breve pausa a dito fermo: la pagina si muove di quanto ci si aspetta.

### L'«impronta» di ogni riga

Confrontare due immagini da 1080×2400 pixel per pixel è troppo lento su un telefono. Ogni riga viene riassunta in poche medie di luminosità, più una misura di quanto è «disegnata» (`FrameFeat`). Lo spostamento fra due catture si cerca confrontando le impronte (`Stitcher`).

### Cucire alla fine, non durante

Fino alla 1.0 la cucitura avveniva cattura per cattura. Dalla **1.1** durante lo scroll si fanno solo le foto, e l'unione si fa alla fine guardando **tutte le catture insieme** (`Composer`). Così si capisce che cosa resta fermo, intestazione, barra in basso e pulsanti flottanti, e lo si esclude dal calcolo dello spostamento.

### Tagliare nel vuoto

Le cuciture e i tagli delle pagine A4 vanno nello spazio vuoto fra due righe di testo (`CutPlanner`), mai a metà di una lettera e mai dentro un elemento flottante.

### Encoder JPEG e PDF scritti a mano

Una cattura può essere alta decine di migliaia di pixel, e Android non riesce a tenerla in memoria come un'unica `Bitmap`. Per questo:

- l'immagine resta a **strisce** nella cache (`Session`);
- `JpegEncoder` scrive il JPEG **a flusso**, una riga alla volta, fino al limite del formato di 65.535 px, con croma 4:4:4 perché il testo resti nitido;
- `PdfWriter` scrive un PDF minimale in cui le pagine condividono le stesse strisce JPEG, quindi il file resta compatto. Per le pagine più alte del limite di Acrobat usa `/UserUnit`.

### Java puro nel `core/`

Tutta la logica di cucitura non usa `android.*`, quindi si prova **sul PC** con immagini vere (`test/`), senza installare l'app a ogni modifica.

### Niente Gradle, niente AndroidX

L'interfaccia è costruita interamente nel codice (`Ui`) e si compila con `build.sh` (aapt2, javac, dx, zipalign, apksigner). Il progetto resta minuscolo: l'APK pesa circa 77 KB. Si compila anche su una macchina senza Android Studio, e per chi studia è chiaro cosa succede a ogni passaggio.

## Difficoltà incontrate e soluzioni

| Problema | Soluzione |
| --- | --- |
| Il pulsante ↓ delle chat compariva più volte nell'immagine finale | Riconoscere i «pezzi di riga fermi» mentre il resto scorre ed escluderli (1.1) |
| La cattura non si fermava a fine pagina, o si fermava troppo presto | Ignorare i pulsanti che spariscono e i cursori che lampeggiano, e confrontare almeno il 90% delle righe non vuote (1.2) |
| Lo swipe partiva sopra i pulsanti flottanti e li premeva | Partenza appena sopra il box in basso, a 1/4 della larghezza (1.3) |
| Il passo fisso andava male su schermi con intestazioni grandi | Passo calcolato sull'**area che scorre**, misurata in automatico (1.3) |
| La modalità Speed si fermava dopo 2-3 trascinamenti | Fine pagina solo dopo 2 trascinamenti di fila in cui la pagina non si muove per niente (1.3.1) |

## Le versioni

### 1.0
Prima versione: cattura a scorrimento Auto e Manuale, cucitura durante lo scroll, esportazione JPG e PDF, cattura da link.

### 1.1
- Durante lo scroll solo foto, cucitura alla fine guardando tutte le catture.
- Riconoscimento automatico degli elementi fermi: intestazione, box «scrivi», pulsanti flottanti.
- Cuciture nello spazio vuoto fra le righe di testo.
- Anteprima a piena qualità, «⟳ Ricalcola giunzioni», «⬇ Esporta catture grezze».
- Splash GinusWorks all'avvio e pulsante «ⓘ Info e guida».

### 1.2
- Stop automatico affidabile a fine pagina e doppia vibrazione finale.
- Modalità Auto «Veloce», con scorrimento continuo e velocità da 1 a 5. La «Precisa» resta la predefinita.

### 1.3
- Passo di scorrimento calcolato sull'area che scorre (25–80%, predefinito 65%).
- Swipe che parte lontano dai pulsanti flottanti.
- Pulsante «↺ Ripristina impostazioni predefinite».

### 1.3.1
- Fix della modalità Speed, che si fermava pensando di essere a fine pagina.
- «Veloce» rinominata «Speed» nel menu e nella guida.

Questa è la prima pubblicazione su GitHub. Le versioni precedenti sono raccontate qui ma non sono allegate come release.
