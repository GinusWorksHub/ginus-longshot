package it.ginusworks.longshot;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * "Condividi link": apre la pagina in un browser interno e la fotografa a pezzi,
 * scorrendo via JavaScript (funziona anche con le chat che scorrono dentro un riquadro).
 */
public class WebCaptureActivity extends Activity {

    private WebView web;
    private TextView status;
    private final Handler h = new Handler(Looper.getMainLooper());
    private RawStore raw;
    private boolean started, stopped;
    private int frames;
    private Prefs prefs;
    private String url;

    private static final String JS_INIT =
            "(function(){function best(){var se=document.scrollingElement||document.documentElement;" +
            "var cand=se,area=(se.scrollHeight>se.clientHeight+5)?se.clientWidth*se.clientHeight:0;" +
            "var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var e=all[i];" +
            "if(e.scrollHeight>e.clientHeight+20&&e.clientHeight>100){var o=getComputedStyle(e).overflowY;" +
            "if(o=='auto'||o=='scroll'||o=='overlay'){var a=e.clientWidth*e.clientHeight;if(a>area){area=a;cand=e;}}}}return cand;}" +
            "window.__ls=best();window.__ls.scrollTop=0;" +
            "return JSON.stringify({ch:window.__ls.clientHeight,dpr:window.devicePixelRatio});})()";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        url = extractUrl(getIntent());
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.round(0xEE0F1420, Ui.dp(this, 18)));
        int p = Ui.dp(this, 10);
        bar.setPadding(Ui.dp(this, 14), p, p, p);
        status = Ui.text(this, "Carico la pagina…", 14, Ui.TEXT, true);
        bar.addView(status, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button go = Ui.button(this, "▶ Cattura ora", Ui.ACCENT, 0xFF06221D);
        go.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { begin(); } });
        bar.addView(go);
        Button stop = Ui.button(this, "■", Ui.CARD2, Ui.TEXT);
        stop.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { stopped = true; if (!started) finish(); } });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.leftMargin = Ui.dp(this, 6);
        bar.addView(stop, sl);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bl.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 12));
        root.addView(bar, bl);
        setContentView(root);

        if (url == null) { Ui.toast(this, "Nessun link trovato nel testo condiviso"); finish(); return; }

        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return false; }
            @Override public void onPageFinished(WebView v, String u) {
                if (started) return;
                status.setText("Pagina caricata: avvio fra poco (o premi Cattura ora)");
                h.postDelayed(new Runnable() { public void run() { begin(); } }, 3500);
            }
        });
        web.loadUrl(url);
    }

    private static String extractUrl(Intent i) {
        String t = null;
        if (i != null) {
            t = i.getStringExtra("url");
            if (t == null) t = i.getStringExtra(Intent.EXTRA_TEXT);
            if (t == null && i.getData() != null) t = i.getData().toString();
        }
        if (t == null) return null;
        Matcher m = Pattern.compile("https?://\\S+").matcher(t);
        return m.find() ? m.group() : null;
    }

    private void begin() {
        if (started || stopped || isFinishing()) return;
        started = true;
        status.setText("Preparo…");
        web.evaluateJavascript(JS_INIT, new ValueCallback<String>() {
            public void onReceiveValue(String v) {
                raw = RawStore.create(WebCaptureActivity.this, web.getWidth(), web.getHeight(), 0, 0, url);
                h.postDelayed(new Runnable() { public void run() { step(-1); } }, 700);
            }
        });
    }

    private int[] snapshot() {
        int w = web.getWidth(), hh = web.getHeight();
        Bitmap bm = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.translate(-web.getScrollX(), -web.getScrollY());
        web.draw(c);
        int[] px = new int[w * hh];
        bm.getPixels(px, 0, w, 0, 0, w, hh);
        bm.recycle();
        return px;
    }

    private void step(int expected) {
        if (isFinishing()) return;
        try {
            raw.add(snapshot(), expected);
        } catch (Throwable t) { Ui.toast(this, "Errore: " + t.getMessage()); finish(); return; }
        frames++;
        status.setText("Catturo… " + frames + " pezzi");
        if (stopped || frames > 400) { done(); return; }
        final int stepCss = (int) (web.getHeight() / getResources().getDisplayMetrics().density * 0.6f);
        web.evaluateJavascript("(function(){var s=window.__ls;var b=s.scrollTop;s.scrollTop=b+" + stepCss +
                ";return s.scrollTop-b;})()", new ValueCallback<String>() {
            public void onReceiveValue(String v) {
                float delta = 0;
                try { delta = Float.parseFloat(v.replace("\"", "")); } catch (Exception ignored) { }
                if (delta <= 0.5f) { done(); return; }
                final int exp = Math.round(delta * getResources().getDisplayMetrics().density);
                h.postDelayed(new Runnable() { public void run() { step(exp); } }, Math.max(400, prefs.settleMs()));
            }
        });
    }

    private void done() {
        if (raw == null) { finish(); return; }
        status.setText("Unisco…");
        new Thread(new Runnable() { public void run() {
            String err = null;
            try {
                raw.close();
                RawStore.compose(WebCaptureActivity.this, new it.ginusworks.longshot.core.Composer.Progress() {
                    public void on(final String m) { Ui.post(new Runnable() { public void run() { status.setText(m); } }); }
                });
            } catch (Throwable t) { err = t.getMessage(); }
            final String e = err;
            Ui.post(new Runnable() { public void run() {
                if (e != null) Ui.toast(WebCaptureActivity.this, "Unione non riuscita: " + e);
                else startActivity(new Intent(WebCaptureActivity.this, PreviewActivity.class));
                finish();
            } });
        } }).start();
    }

    @Override protected void onDestroy() {
        if (web != null) { web.stopLoading(); web.destroy(); }
        super.onDestroy();
    }
}
