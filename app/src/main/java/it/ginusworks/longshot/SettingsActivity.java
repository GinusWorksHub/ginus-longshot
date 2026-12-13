package it.ginusworks.longshot;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Impostazioni. */
public class SettingsActivity extends Activity {

    private Prefs p;
    private LinearLayout root;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = new Prefs(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFitsSystemWindows(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 14);
        root.setPadding(pad, 0, pad, pad);
        sv.addView(root);
        LinearLayout bar = Ui.topBar(this, "Impostazioni");
        bar.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, Ui.dp(this, 8));
        root.addView(bar);

        LinearLayout c1 = Ui.card(this);
        c1.addView(title("Formato per «Condividi»"));
        c1.addView(radio(new String[]{"PDF", "JPG"}, new String[]{"pdf", "jpg"}, p.format(), "format"));
        c1.addView(title("PDF"));
        c1.addView(radio(new String[]{"Pagina unica lunga", "Pagine A4 (tagli puliti)"}, new String[]{"long", "a4"}, p.pdfMode(), "pdf_mode"));
        c1.addView(slider("Qualità JPG", "jpg_q", 60, 100, p.jpgQuality(), "%"));
        root.addView(c1, Ui.lpMatch(this, 6));

        LinearLayout c2 = Ui.card(this);
        c2.addView(title("Scroll automatico"));
        c2.addView(radio(new String[]{"Precisa (si ferma per ogni foto)", "Speed (scorrimento continuo)"}, new String[]{"precise", "fast"}, p.autoMode(), "auto_mode"));
        c2.addView(slider("Velocità di scorrimento", "fast_speed", 1, 5, p.fastSpeed(), " / 5"));
        c2.addView(note("Precisa: usa passo e attesa qui sotto. Speed: 2-3 volte più rapida e regolabile con lo slider qui sopra, ma più a rischio con pagine che caricano mentre scorri."));
        c2.addView(slider("Passo di scorrimento (Precisa)", "step_area", 25, 80, p.stepPct(), "% dell'area che scorre"));
        c2.addView(slider("Attesa prima di ogni cattura", "settle", 200, 2000, p.settleMs(), " ms"));
        c2.addView(note("L'area che scorre è la parte di schermo fra intestazione e box in basso: l'app la misura da sola. All'80% resta il 20% in comune fra due foto, il minimo per un aggancio sicuro. Se le giunzioni vengono imprecise (pagine che caricano mentre scorri), aumenta l'attesa o riduci il passo."));
        root.addView(c2, Ui.lpMatch(this, 12));

        LinearLayout c3 = Ui.card(this);
        c3.addView(title("Parti fisse della pagina"));
        c3.addView(sw("Includi l'intestazione in cima", "header", p.includeHeader()));
        c3.addView(sw("Includi la barra in basso alla fine (es. box della chat)", "footer", p.includeFooter()));
        root.addView(c3, Ui.lpMatch(this, 12));

        android.widget.Button reset = Ui.button(this, "↺ Ripristina impostazioni predefinite", Ui.CARD2, Ui.ORANGE);
        reset.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            new android.app.AlertDialog.Builder(SettingsActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Ripristinare le impostazioni?")
                    .setMessage("Tutte le impostazioni tornano ai valori iniziali:\nPDF a pagina unica · qualità JPG 90% · Auto Precisa · passo 65% · attesa 500 ms · velocità Speed 3 · intestazione inclusa · barra in basso esclusa.")
                    .setPositiveButton("Ripristina", new android.content.DialogInterface.OnClickListener() {
                        public void onClick(android.content.DialogInterface d, int w) {
                            p.reset();
                            Ui.toast(SettingsActivity.this, "Impostazioni ripristinate");
                            recreate();
                        }
                    })
                    .setNegativeButton("Annulla", null).show();
        } });
        root.addView(reset, Ui.lpMatch(this, 16));

        setContentView(sv);
    }

    private TextView title(String t) {
        TextView v = Ui.text(this, t, 15, Ui.TEXT, true);
        v.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        return v;
    }

    private TextView note(String t) {
        TextView v = Ui.text(this, t, 12, Ui.SUB, false);
        v.setPadding(0, Ui.dp(this, 6), 0, 0);
        return v;
    }

    private View radio(String[] labels, final String[] vals, String cur, final String key) {
        RadioGroup g = new RadioGroup(this);
        for (int i = 0; i < labels.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setText(labels[i]); r.setTextColor(Ui.TEXT); r.setId(View.generateViewId());
            r.setButtonTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            g.addView(r);
            final String v = vals[i];
            if (v.equals(cur)) r.setChecked(true);
            r.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton b, boolean on) { if (on) p.set(key, v); }
            });
        }
        return g;
    }

    private View slider(final String label, final String key, final int min, int max, int cur, final String unit) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(0, Ui.dp(this, 8), 0, 0);
        final TextView t = Ui.text(this, label + ": " + cur + unit, 14, Ui.TEXT, false);
        l.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(cur - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) { t.setText(label + ": " + (v + min) + unit); p.set(key, v + min); }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        l.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return l;
    }

    private View sw(String label, final String key, boolean cur) {
        Switch s = new Switch(this);
        s.setText(label); s.setTextColor(Ui.TEXT); s.setChecked(cur);
        s.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) { p.set(key, on); }
        });
        return s;
    }
}
