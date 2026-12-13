package it.ginusworks.longshot;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Schermata principale. */
public class MainActivity extends Activity {

    private static final int REQ_CAPTURE = 11;
    private TextView a11yState;
    private Button a11yBtn, lastBtn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(Ui.BG);

        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        root.setPadding(p, 0, p, p);
        sv.addView(root);
        outer.addView(sv);

        TextView set = Ui.iconButton(this, "⚙");
        TextView info = Ui.iconButton(this, "ⓘ");
        set.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); } });
        info.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startActivity(new Intent(MainActivity.this, InfoActivity.class)); } });
        LinearLayout bar = Ui.topBar(this, "Ginus LongShot", set, info);
        bar.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, Ui.dp(this, 4));
        root.addView(bar);
        TextView sub = Ui.text(this, "Screenshot lunghi a scorrimento → JPG o PDF", 14, Ui.SUB, false);
        sub.setPadding(Ui.dp(this, 4), 0, 0, Ui.dp(this, 8));
        root.addView(sub);

        // --- stato permessi
        LinearLayout perm = Ui.card(this);
        perm.addView(Ui.text(this, "Permessi", 16, Ui.TEXT, true));
        LinearLayout r = Ui.row(this);
        a11yState = Ui.text(this, "", 14, Ui.SUB, false);
        r.addView(a11yState, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        a11yBtn = Ui.button(this, "Attiva", Ui.ORANGE, 0xFF2A1404);
        a11yBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openA11ySettings(); } });
        r.addView(a11yBtn);
        perm.addView(r, Ui.lpMatch(this, 8));
        root.addView(perm, Ui.lpMatch(this, 6));

        // --- cattura schermo
        LinearLayout cap = Ui.card(this);
        cap.addView(Ui.text(this, "📸 Cattura dallo schermo", 16, Ui.TEXT, true));
        cap.addView(Ui.text(this, "Funziona in qualsiasi app (browser, chat…). Compare un pannellino: Auto scorre da solo, Manuale cattura ogni volta che ti fermi.", 13, Ui.SUB, false), Ui.lpMatch(this, 4));
        Button start = Ui.button(this, "Avvia cattura", Ui.ACCENT, 0xFF06221D);
        start.setTextSize(17);
        start.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startCapture(); } });
        cap.addView(start, Ui.lpMatch(this, 12));
        root.addView(cap, Ui.lpMatch(this, 12));

        // --- da link
        LinearLayout web = Ui.card(this);
        web.addView(Ui.text(this, "🌐 Cattura da link", 16, Ui.TEXT, true));
        web.addView(Ui.text(this, "Pagine pubbliche e link di condivisione delle chat IA. Dal browser: Condividi → LongShot, oppure incolla il link qui.", 13, Ui.SUB, false), Ui.lpMatch(this, 4));
        Button link = Ui.button(this, "Incolla un link", Ui.CARD2, Ui.TEXT);
        link.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { askLink(); } });
        web.addView(link, Ui.lpMatch(this, 12));
        root.addView(web, Ui.lpMatch(this, 12));

        lastBtn = Ui.button(this, "🖼 Riapri l'ultima cattura", Ui.CARD2, Ui.TEXT);
        lastBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startActivity(new Intent(MainActivity.this, PreviewActivity.class)); } });
        root.addView(lastBtn, Ui.lpMatch(this, 12));

        Button infoBig = Ui.button(this, "ⓘ  Info e guida", Ui.CARD2, Ui.TEXT);
        infoBig.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { startActivity(new Intent(MainActivity.this, InfoActivity.class)); } });
        root.addView(infoBig, Ui.lpMatch(this, 10));

        TextView sign = Ui.text(this, "GinusWorks · v" + version(), 12, Ui.SUB, false);
        sign.setGravity(Gravity.CENTER);
        root.addView(sign, Ui.lpMatch(this, 18));

        setContentView(outer);

        // splash GinusWorks a ogni avvio dell'app
        if (b == null) showSplash(outer);

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 3);
    }

    private String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }

    @Override protected void onResume() {
        super.onResume();
        boolean on = a11yEnabled();
        a11yState.setText(on ? "✅ Accessibilità attiva" : "⚠️ Accessibilità non attiva (serve per scorrere e per il pannello)");
        a11yState.setTextColor(on ? Ui.GREEN : Ui.ORANGE);
        a11yBtn.setVisibility(on ? View.GONE : View.VISIBLE);
        lastBtn.setVisibility(Session.exists(this) ? View.VISIBLE : View.GONE);
    }

    private boolean a11yEnabled() {
        if (LsA11yService.get() != null) return true;
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        String me = new ComponentName(this, LsA11yService.class).flattenToString();
        return s.contains(me);
    }

    private void openA11ySettings() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Attiva l'Accessibilità")
                .setMessage("Nella schermata che si apre:\n\n1. Tocca «App installate» (o «Servizi scaricati»)\n2. Scegli «Ginus LongShot»\n3. Attiva l'interruttore e conferma\n\nServe solo per fare gli swipe dello scroll automatico e mostrare il pannellino. L'app non legge i contenuti delle altre app.\n\nSu Android 13 e successivi, se l'opzione è grigia: Impostazioni → App → Ginus LongShot → ⋮ → «Consenti impostazioni con restrizioni».")
                .setPositiveButton("Apri impostazioni", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                })
                .setNegativeButton("Annulla", null).show();
    }

    private void startCapture() {
        if (!a11yEnabled()) { openA11ySettings(); return; }
        if (CaptureService.isRunning()) { Ui.toast(this, "Cattura già pronta: usa il pannellino"); moveTaskToBack(true); return; }
        MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
        startActivityForResult(m.createScreenCaptureIntent(), REQ_CAPTURE);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_CAPTURE) return;
        if (res != RESULT_OK || data == null) { Ui.toast(this, "Permesso di cattura negato"); return; }
        Intent i = new Intent(this, CaptureService.class).setAction(CaptureService.ACT_START)
                .putExtra(CaptureService.EX_CODE, res).putExtra(CaptureService.EX_DATA, data);
        startForegroundService(i);
        moveTaskToBack(true);
    }

    private void askLink() {
        final EditText et = new EditText(this);
        et.setHint("https://…");
        et.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        et.setTextColor(Ui.TEXT); et.setHintTextColor(Ui.SUB);
        android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
        try {
            CharSequence clip = cm.getPrimaryClip().getItemAt(0).getText();
            if (clip != null && clip.toString().startsWith("http")) et.setText(clip);
        } catch (Exception ignored) { }
        FrameLayout f = new FrameLayout(this);
        int p = Ui.dp(this, 20);
        f.setPadding(p, Ui.dp(this, 8), p, 0);
        f.addView(et);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Cattura da link").setView(f)
                .setPositiveButton("Cattura", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String u = et.getText().toString().trim();
                        if (!u.startsWith("http")) u = "https://" + u;
                        startActivity(new Intent(MainActivity.this, WebCaptureActivity.class).putExtra("url", u));
                    }
                }).setNegativeButton("Annulla", null).show();
    }

    // --------------------------------------------------------------- splash animata
    private void showSplash(final FrameLayout outer) {
        final FrameLayout sp = new FrameLayout(this);
        sp.setBackgroundColor(Ui.BG);
        sp.setClickable(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        final TextView logo = Ui.text(this, "GinusWorks", 40, Ui.TEXT, true);
        logo.setGravity(Gravity.CENTER);
        final TextView name = Ui.text(this, "LongShot", 22, Ui.ACCENT, true);
        name.setGravity(Gravity.CENTER);
        name.setLetterSpacing(0.3f);
        final TextView tag = Ui.text(this, "cattura tutta la pagina", 14, Ui.SUB, false);
        tag.setGravity(Gravity.CENTER);
        box.addView(logo); box.addView(name, Ui.lpMatch(this, 6)); box.addView(tag, Ui.lpMatch(this, 14));
        sp.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        outer.addView(sp, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        logo.post(new Runnable() { public void run() {
            logo.getPaint().setShader(new LinearGradient(0, 0, logo.getWidth(), 0, Ui.ACCENT, Ui.ORANGE, Shader.TileMode.CLAMP));
            logo.invalidate();
        } });
        logo.setAlpha(0f); logo.setScaleX(0.6f); logo.setScaleY(0.6f);
        name.setAlpha(0f); name.setTranslationY(Ui.dp(this, 30));
        tag.setAlpha(0f);
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(700).setInterpolator(new OvershootInterpolator()).start();
        name.animate().alpha(1f).translationY(0).setStartDelay(450).setDuration(500).start();
        tag.animate().alpha(1f).setStartDelay(850).setDuration(400).start();
        sp.animate().alpha(0f).setStartDelay(2100).setDuration(450).withEndAction(new Runnable() {
            public void run() { outer.removeView(sp); }
        }).start();
    }
}
