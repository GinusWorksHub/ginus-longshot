package it.ginusworks.longshot;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Anteprima con ritaglio, salvataggio JPG/PDF e condivisione. */
public class PreviewActivity extends Activity {

    private Session s;
    private LongPreviewView pv;
    private long cropTop, cropBottom;
    private TextView stats, cropInfo;
    private AlertDialog busy;
    private TextView busyText;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);

        TextView info = Ui.iconButton(this, "ⓘ");
        info.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startActivity(new Intent(PreviewActivity.this, InfoActivity.class)); } });
        root.addView(Ui.topBar(this, "Anteprima", info));

        stats = Ui.text(this, "Carico…", 13, Ui.SUB, false);
        stats.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 6));
        root.addView(stats);

        final ScrollView sv = new ScrollView(this);
        pv = new LongPreviewView(this);
        sv.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            public void onScrollChange(View v, int x, int y, int ox, int oy) {
                pv.setViewport(y - pv.getTop(), y + sv.getHeight() - pv.getTop());
            }
        });
        LinearLayout frame = new LinearLayout(this);
        frame.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 10));
        frame.addView(pv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(frame);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout panel = Ui.card(this);
        cropInfo = Ui.text(this, "Ritaglio: nessuno", 13, Ui.SUB, false);
        panel.addView(cropInfo);
        final SeekBar top = seek(), bot = seek();
        panel.addView(label("Taglia in alto"));
        panel.addView(top);
        panel.addView(label("Taglia in basso"));
        panel.addView(bot);
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                if (s == null) return;
                cropTop = s.total * top.getProgress() / 2000;
                cropBottom = s.total * bot.getProgress() / 2000;
                pv.setCrop(cropTop, cropBottom);
                cropInfo.setText("Ritaglio: in alto " + Ui.fmt(cropTop) + " px · in basso " + Ui.fmt(cropBottom) + " px");
            }
            public void onStartTrackingTouch(SeekBar sb) { }
            public void onStopTrackingTouch(SeekBar sb) { }
        };
        top.setOnSeekBarChangeListener(l); bot.setOnSeekBarChangeListener(l);

        LinearLayout r1 = Ui.row(this);
        Button jpg = Ui.button(this, "🖼 Salva JPG", Ui.CARD2, Ui.TEXT);
        Button pdf = Ui.button(this, "📄 Salva PDF", Ui.CARD2, Ui.TEXT);
        r1.addView(jpg, Ui.lpWeight(this, 4)); r1.addView(pdf, Ui.lpWeight(this, 4));
        panel.addView(r1, Ui.lpMatch(this, 10));
        LinearLayout r2 = Ui.row(this);
        Button share = Ui.button(this, "↗ Condividi", Ui.ACCENT, 0xFF06221D);
        Button again = Ui.button(this, "＋ Nuova", Ui.CARD2, Ui.TEXT);
        r2.addView(share, Ui.lpWeight(this, 4)); r2.addView(again, Ui.lpWeight(this, 4));
        panel.addView(r2, Ui.lpMatch(this, 8));
        LinearLayout r3 = Ui.row(this);
        TextView recalc = smallLink("⟳ Ricalcola giunzioni");
        TextView rawz = smallLink("⬇ Esporta catture grezze");
        r3.addView(recalc, Ui.lpWeight(this, 0)); r3.addView(rawz, Ui.lpWeight(this, 0));
        panel.addView(r3, Ui.lpMatch(this, 8));
        recalc.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { recompose(); } });
        rawz.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { exportRaw(); } });
        if (!RawStore.exists(this)) { recalc.setVisibility(View.GONE); rawz.setVisibility(View.GONE); }
        LinearLayout.LayoutParams plp = Ui.lpMatch(this, 0);
        plp.leftMargin = plp.rightMargin = Ui.dp(this, 10); plp.bottomMargin = Ui.dp(this, 10);
        root.addView(panel, plp);
        setContentView(root);

        jpg.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { export("jpg", false); } });
        pdf.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { export("pdf", false); } });
        share.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { export(new Prefs(PreviewActivity.this).format(), true); } });
        again.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            startActivity(new Intent(PreviewActivity.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        } });

        load();
    }

    private void load() {
        stats.setText("Carico…");
        new Thread(new Runnable() { public void run() {
            try {
                final Session ss = Session.load(PreviewActivity.this);
                Ui.post(new Runnable() { public void run() { show(ss); } });
            } catch (final Exception e) {
                Ui.post(new Runnable() { public void run() { stats.setText("Nessuna cattura disponibile (" + e.getMessage() + ")"); } });
            }
        } }).start();
    }

    private void show(Session ss) {
        s = ss;
        pv.setData(ss);
        stats.setText(Ui.fmt(ss.width) + " × " + Ui.fmt(ss.total) + " px · " + ss.frames + " catture · "
                + (ss.total > Exporter.JPG_MAX ? "JPG in più parti" : "JPG unico"));
    }

    private TextView smallLink(String t) {
        TextView v = Ui.text(this, t, 13, Ui.ACCENT, true);
        v.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 4));
        v.setGravity(android.view.Gravity.CENTER);
        return v;
    }

    /** Rifà la cucitura dalle catture grezze con le impostazioni attuali. */
    private void recompose() {
        showBusy("Ricalcolo le giunzioni…");
        new Thread(new Runnable() { public void run() {
            String err = null; Session ns = null;
            try {
                ns = RawStore.compose(PreviewActivity.this, new it.ginusworks.longshot.core.Composer.Progress() {
                    public void on(final String m) { Ui.post(new Runnable() { public void run() { if (busyText != null) busyText.setText(m); } }); }
                });
            } catch (Throwable t) { err = t.getMessage(); }
            final String e = err; final Session fs = ns;
            Ui.post(new Runnable() { public void run() {
                if (busy != null) busy.dismiss();
                if (e != null) { Ui.toast(PreviewActivity.this, "Errore: " + e); return; }
                show(fs);
                Ui.toast(PreviewActivity.this, "Giunzioni ricalcolate");
            } });
        } }).start();
    }

    private void exportRaw() {
        showBusy("Preparo lo zip delle catture…");
        new Thread(new Runnable() { public void run() {
            String err = null;
            try { RawStore.exportZip(PreviewActivity.this); } catch (Throwable t) { err = t.getMessage(); }
            final String e = err;
            Ui.post(new Runnable() { public void run() {
                if (busy != null) busy.dismiss();
                Ui.toast(PreviewActivity.this, e != null ? "Errore: " + e : "Zip salvato in Download/GinusLongShot");
            } });
        } }).start();
    }

    private TextView label(String t) {
        TextView v = Ui.text(this, t, 13, Ui.TEXT, true);
        v.setPadding(0, Ui.dp(this, 8), 0, 0);
        return v;
    }

    private SeekBar seek() {
        SeekBar sb = new SeekBar(this);
        sb.setMax(1000);
        return sb;
    }

    private void showBusy(String msg) {
        LinearLayout l = Ui.row(this);
        int p = Ui.dp(this, 20);
        l.setPadding(p, p, p, p);
        ProgressBar pb = new ProgressBar(this);
        l.addView(pb);
        busyText = Ui.text(this, msg, 15, Ui.TEXT, false);
        busyText.setPadding(Ui.dp(this, 16), 0, 0, 0);
        l.addView(busyText);
        busy = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setView(l).setCancelable(false).show();
    }

    private void export(final String fmt, final boolean thenShare) {
        if (s == null) return;
        final int a = (int) cropTop, b = (int) (s.total - cropBottom);
        if (b - a < 10) { Ui.toast(this, "Ritaglio troppo grande"); return; }
        showBusy("Preparo il file…");
        new Thread(new Runnable() { public void run() {
            final List<Uri> uris = new ArrayList<>();
            String err = null;
            Exporter.Progress pr = new Exporter.Progress() {
                public void on(final String m) { Ui.post(new Runnable() { public void run() { if (busyText != null) busyText.setText(m); } }); }
            };
            try {
                Exporter ex = new Exporter(PreviewActivity.this, s);
                if ("jpg".equals(fmt)) uris.addAll(ex.exportJpg(a, b, pr));
                else uris.add(ex.exportPdf(a, b, pr));
            } catch (Throwable t) { err = t.getMessage(); }
            final String e = err;
            Ui.post(new Runnable() { public void run() {
                if (busy != null) busy.dismiss();
                if (e != null) { Ui.toast(PreviewActivity.this, "Errore: " + e); return; }
                String where = "jpg".equals(fmt) ? "Immagini/GinusLongShot" : "Documenti/GinusLongShot";
                if (thenShare) share(uris, fmt);
                else Ui.toast(PreviewActivity.this, "Salvato in " + where + (uris.size() > 1 ? " (" + uris.size() + " parti)" : ""));
            } });
        } }).start();
    }

    private void share(List<Uri> uris, String fmt) {
        Intent i;
        String mime = "jpg".equals(fmt) ? "image/jpeg" : "application/pdf";
        if (uris.size() == 1) {
            i = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uris.get(0));
            i.setClipData(ClipData.newRawUri("", uris.get(0)));
        } else {
            i = new Intent(Intent.ACTION_SEND_MULTIPLE).setType(mime).putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(uris));
            ClipData cd = ClipData.newRawUri("", uris.get(0));
            for (int k = 1; k < uris.size(); k++) cd.addItem(new ClipData.Item(uris.get(k)));
            i.setClipData(cd);
        }
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, "Condividi cattura"));
    }

    @Override protected void onDestroy() { pv.recycle(); super.onDestroy(); }
}
