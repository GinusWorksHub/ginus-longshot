# Manuale

La stessa guida è dentro l'app, nel pulsante **ⓘ Info e guida**.

## Primo avvio

### 1. La schermata principale

<img src="img/01_home.png" width="280" alt="Schermata principale con Accessibilità non attiva">

Ci sono tre blocchi: **Permessi**, **Cattura dallo schermo** e **Cattura da link**. In alto a destra trovi ⚙ Impostazioni e ⓘ Info. Al primo avvio l'Accessibilità non è attiva: tocca **Attiva**.

### 2. Le istruzioni dell'app

<img src="img/02_attiva_accessibilita.png" width="280" alt="Finestra con le istruzioni per attivare l'Accessibilità">

L'app spiega cosa fare nella schermata di Android. Tocca **Apri impostazioni**.

### 3. Il servizio nelle impostazioni di Android

<img src="img/03_accessibilita_android.png" width="280" alt="Impostazioni di Accessibilità di Android con Ginus LongShot nei servizi scaricati">

In *Accessibilità*, sotto **Servizi scaricati** (o «App installate»), tocca **Ginus LongShot**.

### 4. Attiva il servizio

<img src="img/04_servizio_longshot.png" width="280" alt="Interruttore Utilizza servizio">

Attiva **Utilizza servizio**. La descrizione ricorda che l'app non legge i contenuti delle altre app.

> Su Android 13 e successivi l'interruttore può essere grigio: vai in *Impostazioni → App → Ginus LongShot → ⋮ → Consenti impostazioni con restrizioni* e riprova.

### 5. Conferma

<img src="img/05_conferma_servizio.png" width="280" alt="Conferma di Android per il servizio di Accessibilità">

Android elenca cosa potrà fare il servizio. A LongShot servono solo i **gesti**, per scorrere da solo, e la sovrapposizione del pannellino. Tocca **OK**.

### 6. Pronto

<img src="img/06_pronto.png" width="280" alt="Schermata principale con Accessibilità attiva">

Tornando nell'app vedi **✔ Accessibilità attiva**. Questi passi si fanno una volta sola.

## Cattura dallo schermo

### Avvio

<img src="img/07_avvio_cattura.png" width="280" alt="Richiesta di Android per acquisire lo schermo">

1. Tocca **Avvia cattura** e conferma **Avvia adesso**. È la registrazione dello schermo di Android: niente audio, e nulla esce dal telefono.
2. Apri la pagina da catturare e portala al punto da cui vuoi partire.
3. Sul pannellino flottante scegli il modo.

### ⬇ Auto

L'app scorre da sola e si ferma a fine pagina, oppure quando premi **■ Stop**. A fine cattura il telefono fa una doppia vibrazione.

- **Precisa** (predefinita): si ferma un attimo per ogni foto. È la più affidabile.
- **Speed**: scorrimento continuo con foto al volo, 2-3 volte più rapida. Il pannellino diventa un piccolo ■ in alto a destra. Si ferma da sola quando per due trascinamenti di fila la pagina non si muove più. Con pagine che caricano immagini mentre scorri, meglio la Precisa.

### ✋ Manuale

Scorri tu verso il basso, circa mezzo schermo alla volta, e fermati un attimo: ogni volta che ti fermi l'app scatta. Se il telefono vibra sei andato troppo avanti: torna un po' su. Alla fine premi **✓ Fine**.

### Durante e dopo

- Il pannellino si sposta trascinandolo dai puntini **⋮⋮**. Sparisce da solo a ogni scatto, quindi non finisce nell'immagine.
- Durante lo scroll l'app fa solo le foto. Alla fine le unisce tutte insieme: sul pannellino vedi «Unisco…».
- Si apre l'**Anteprima** a piena qualità: puoi tagliare sopra e sotto, salvare in JPG o PDF e condividere.
- **⟳ Ricalcola giunzioni** rifà l'unione con le impostazioni attuali, senza ricatturare. È utile se cambi «Includi intestazione / barra in basso».
- **⬇ Esporta catture grezze** salva in *Download/GinusLongShot* uno zip con le foto originali, per la diagnostica.

## Cattura da link

Dal browser usa **Condividi → LongShot**, oppure tocca **Incolla un link** nella schermata principale. La pagina si apre in un browser interno e viene fotografata a pezzi, scorrendo da sola. Se non parte, premi **▶ Cattura ora**.

Funziona con le pagine pubbliche e con i **link di condivisione** delle chat IA. Non funziona con le pagine che richiedono il login, perché il browser interno non ha le tue sessioni.

## Impostazioni

<img src="img/08_impostazioni.png" width="280" alt="Schermata Impostazioni">

| Voce | Cosa fa |
| --- | --- |
| **Formato per «Condividi»** | PDF o JPG |
| **PDF** | Pagina unica lunga, oppure pagine A4 con tagli puliti fra le righe |
| **Qualità JPG** | Predefinita 90% |
| **Scroll automatico** | Precisa o Speed, con velocità da 1 a 5 per la Speed |
| **Passo di scorrimento** | Percentuale dell'*area che scorre* (lo schermo meno intestazione e barra in basso), dal 25 all'80%, predefinito 65% |
| **Attesa prima di ogni cattura** | Predefinita 500 ms: aumentala per le pagine che caricano mentre scorri |
| **Includi l'intestazione in cima** | Tiene l'intestazione della pagina una volta, all'inizio |
| **Includi la barra in basso alla fine** | Per esempio il box della chat, una volta, alla fine |
| **↺ Ripristina impostazioni predefinite** | Torna ai valori di fabbrica |

## Dove finiscono i file

- **JPG** in *Immagini/GinusLongShot*. Un JPG non può superare 65.535 px di altezza: le catture più lunghe vengono divise in più parti, tagliando nei punti vuoti.
- **PDF** in *Documenti/GinusLongShot*.

## Consigli per giunzioni perfette

- Aspetta che la risposta della chat IA sia completa prima di catturare.
- Video, GIF, pubblicità animate e caroselli possono disturbare l'aggancio.
- Se le giunzioni vengono imprecise, aumenta l'**attesa** o riduci il **passo**.
- Tieni il telefono in verticale durante la cattura.
