package it.ginusworks.longshot;

import android.app.Activity;
import android.os.Bundle;
import android.text.Html;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Guida (tasto ⓘ). */
public class InfoActivity extends Activity {

    private static final String GUIDE =
            "<h3>Cos'è</h3>" +
            "Ginus LongShot cattura una pagina intera che non sta in uno schermo (chat IA, articoli, conversazioni) " +
            "e la salva come <b>JPG lungo</b> o <b>PDF</b>. Supera il limite dello screenshot nativo, che si ferma a 3-4 pagine." +

            "<h3>Primo avvio</h3>" +
            "1. Tocca <b>Attiva</b> e abilita l'Accessibilità per Ginus LongShot.<br>" +
            "2. Serve solo per fare gli swipe e mostrare il pannellino: l'app <b>non legge</b> i contenuti delle altre app.<br>" +
            "3. Su Android 13+ con app installate da APK, se l'opzione è grigia: Impostazioni → App → Ginus LongShot → ⋮ → <i>Consenti impostazioni con restrizioni</i>." +

            "<h3>Cattura dallo schermo</h3>" +
            "1. Tocca <b>Avvia cattura</b> e conferma «Avvia ora» (è la registrazione schermo di Android: niente audio, nulla esce dal telefono).<br>" +
            "2. Apri la pagina e portala al punto da cui vuoi partire.<br>" +
            "3. Sul pannellino scegli:<br>" +
            "• <b>⬇ Auto</b>: l'app scorre da sola e si ferma a fine pagina (o quando premi ■ Stop). A fine cattura il telefono fa una doppia vibrazione.<br>" +
            "&nbsp;&nbsp;– <b>Precisa</b> (predefinita): si ferma un attimo per ogni foto, massima affidabilità.<br>" +
            "&nbsp;&nbsp;– <b>Speed</b> (Impostazioni ⚙): scorrimento continuo con foto al volo, 2-3 volte più rapida, con velocità regolabile da 1 a 5; il pannellino diventa un piccolo ■ in alto a destra. Si ferma da sola solo quando per due trascinamenti di fila la pagina non si muove più. Con pagine che caricano immagini mentre scorri è meglio la Precisa.<br>" +
            "• <b>✋ Manuale</b>: scorri tu verso il basso, di mezzo schermo alla volta, e fermati un attimo: ogni volta che ti fermi l'app cattura. Se vibra, sei andato troppo avanti: torna un po' su. Alla fine premi <b>✓ Fine</b>.<br>" +
            "4. Il pannellino si trascina dai puntini ⋮⋮ e sparisce da solo durante ogni scatto, quindi non finisce nell'immagine.<br>" +
            "5. Durante lo scroll l'app fa solo le foto; alla fine le <b>unisce</b> tutte insieme (sul pannellino vedi «Unisco…»).<br>" +
            "6. Si apre l'<b>Anteprima</b> a piena qualità: puoi tagliare sopra/sotto, salvare in JPG o PDF, condividere." +

            "<h3>Come vengono fatte le giunzioni</h3>" +
            "Guardando tutte le catture insieme, l'app riconosce le parti che restano ferme mentre il testo scorre: intestazione, box «scrivi» e anche i <b>pulsanti flottanti</b> (come la freccia ↓ delle chat). " +
            "Le cuciture vengono messe nello spazio vuoto fra una riga di testo e l'altra, lontano da questi elementi, così non finiscono nell'immagine.<br>" +
            "• <b>⟳ Ricalcola giunzioni</b> (nell'Anteprima): rifà l'unione con le impostazioni attuali, senza ricatturare. Utile se cambi «Includi intestazione / barra in basso».<br>" +
            "• <b>⬇ Esporta catture grezze</b>: salva in Download/GinusLongShot uno zip con le foto originali, utile per la diagnostica." +

            "<h3>Cattura da link</h3>" +
            "Dal browser: <b>Condividi → LongShot</b>, oppure incolla il link nella schermata principale. " +
            "La pagina viene aperta in un browser interno e fotografata a pezzi, scorrendo da sola. " +
            "Funziona con pagine pubbliche e con i <b>link di condivisione</b> delle chat IA. " +
            "Non funziona con pagine che richiedono il login (il browser interno non ha le tue sessioni). " +
            "Se la pagina non parte da sola, premi <b>▶ Cattura ora</b>." +

            "<h3>Dove finiscono i file</h3>" +
            "• JPG: <b>Immagini/GinusLongShot</b>. Un JPG non può superare 65.535 px di altezza: le catture più lunghe vengono divise in più parti, tagliando in punti vuoti.<br>" +
            "• PDF: <b>Documenti/GinusLongShot</b>. Di default una pagina unica lunga; in Impostazioni puoi scegliere pagine A4 con tagli puliti." +

            "<h3>Consigli per giunzioni perfette</h3>" +
            "• Aspetta che la risposta della chat IA sia completa prima di catturare.<br>" +
            "• Video, GIF, pubblicità animate e caroselli possono disturbare l'aggancio.<br>" +
            "• Il <b>passo</b> (Impostazioni) è una percentuale dell'<b>area che scorre</b>, cioè lo schermo meno intestazione e box in basso: l'app la misura da sola. Predefinito 65%, massimo 80% (resta il 20% in comune fra due foto).<br>" +
            "• Se le pagine caricano mentre scorri: in Impostazioni aumenta l'<b>attesa</b> o riduci il <b>passo</b>.<br>" +
            "• In Impostazioni trovi anche <b>↺ Ripristina impostazioni predefinite</b>.<br>" +
            "• Intestazioni e barre fisse (es. il box «scrivi» della chat) vengono riconosciute ed escluse in automatico.<br>" +
            "• Tieni il telefono in verticale durante la cattura." +

            "<h3>Limiti</h3>" +
            "• Le app con schermo protetto (banche, Netflix, alcune app aziendali) danno una cattura nera: Android non lo permette.<br>" +
            "• Su sfondi uniformi con pochissimo testo l'aggancio è più difficile: lì il modo Auto è più affidabile del Manuale." +

            "<h3>Privacy</h3>" +
            "Tutto resta sul telefono. L'app non ha server, non invia dati e non legge i contenuti delle altre app." +

            "<br><br><i>GinusWorks · Ginus LongShot</i>";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        root.setPadding(p, 0, p, p);
        sv.addView(root);
        LinearLayout bar = Ui.topBar(this, "Guida");
        bar.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, Ui.dp(this, 8));
        root.addView(bar);
        LinearLayout card = Ui.card(this);
        TextView t = Ui.text(this, "", 14, Ui.TEXT, false);
        t.setLineSpacing(0, 1.2f);
        t.setLinkTextColor(Ui.ACCENT);
        t.setText(Html.fromHtml(GUIDE, Html.FROM_HTML_MODE_COMPACT));
        card.addView(t);
        root.addView(card);
        setContentView(sv);
    }
}
