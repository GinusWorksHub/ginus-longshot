package it.ginusworks.longshot;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Servizio di Accessibilita': esegue gli swipe dello scroll automatico e
 * mostra il pannellino flottante dei comandi (overlay di accessibilita',
 * quindi non serve il permesso "mostra sopra altre app").
 */
public class LsA11yService extends AccessibilityService {

    private static volatile LsA11yService instance;
    public static LsA11yService get() { return instance; }

    public static final int ST_IDLE = 0, ST_AUTO = 1, ST_MANUAL = 2, ST_BUSY = 3, ST_FAST = 4;

    private WindowManager wm;
    private LinearLayout panel;
    private WindowManager.LayoutParams lp;
    private TextView counter;
    private int state = -1;

    @Override protected void onServiceConnected() { instance = this; wm = (WindowManager) getSystemService(WINDOW_SERVICE); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(Intent i) { removePanel(); instance = null; return super.onUnbind(i); }
    @Override public void onDestroy() { removePanel(); instance = null; super.onDestroy(); }

    // ---------------------------------------------------------------- swipe
    /**
     * Swipe verticale lento seguito da una breve pausa a dito fermo,
     * cosi' la pagina non prende "slancio" (fling) e lo spostamento resta prevedibile.
     * Bloccante: da chiamare dal thread di lavoro.
     */
    public boolean swipeBlocking(final float x, final float y0, final float y1, long durMs) {
        final CountDownLatch done = new CountDownLatch(1);
        final boolean[] ok = {false};
        Path p = new Path();
        p.moveTo(x, y0);
        p.lineTo(x, y1);
        final GestureDescription.StrokeDescription s1 = new GestureDescription.StrokeDescription(p, 0, durMs, true);
        GestureDescription g = new GestureDescription.Builder().addStroke(s1).build();
        final GestureResultCallback cb2 = new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) { ok[0] = true; done.countDown(); }
            @Override public void onCancelled(GestureDescription d) { done.countDown(); }
        };
        boolean sent = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) {
                Path hold = new Path();
                hold.moveTo(x, y1);
                hold.lineTo(x, y1 - 1);
                GestureDescription.StrokeDescription s2 = s1.continueStroke(hold, 0, 280, false);
                if (!dispatchGesture(new GestureDescription.Builder().addStroke(s2).build(), cb2, null)) done.countDown();
            }
            @Override public void onCancelled(GestureDescription d) { done.countDown(); }
        }, null);
        if (!sent) return false;
        try { done.await(durMs + 3000, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { }
        return ok[0];
    }

    /** Come swipeBlocking ma non aspetta: done diventa true a fine gesto. */
    public boolean swipeAsync(final float x, final float y0, final float y1, long durMs, final java.util.concurrent.atomic.AtomicBoolean done) {
        Path p = new Path();
        p.moveTo(x, y0);
        p.lineTo(x, y1);
        final GestureDescription.StrokeDescription s1 = new GestureDescription.StrokeDescription(p, 0, durMs, true);
        final GestureResultCallback end = new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) { done.set(true); }
            @Override public void onCancelled(GestureDescription d) { done.set(true); }
        };
        return dispatchGesture(new GestureDescription.Builder().addStroke(s1).build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) {
                Path hold = new Path();
                hold.moveTo(x, y1);
                hold.lineTo(x, y1 - 1);
                GestureDescription.StrokeDescription s2 = s1.continueStroke(hold, 0, 250, false);
                if (!dispatchGesture(new GestureDescription.Builder().addStroke(s2).build(), end, null)) done.set(true);
            }
            @Override public void onCancelled(GestureDescription d) { done.set(true); }
        }, null);
    }

    // ---------------------------------------------------------------- pannello
    public interface Actions { void onAuto(); void onManual(); void onFinish(); void onCancel(); }
    private Actions actions;

    public void showPanel(final Actions a) {
        Ui.post(new Runnable() { public void run() {
            actions = a;
            if (panel == null) buildPanel();
            setState(ST_IDLE, 0);
        } });
    }

    public void removePanel() {
        Ui.post(new Runnable() { public void run() {
            if (panel != null) { try { wm.removeView(panel); } catch (Exception ignored) { } }
            panel = null; state = -1;
        } });
    }

    /** Nasconde/mostra il pannello (per non farlo finire nelle catture). */
    public void setPanelVisible(final boolean v) {
        final CountDownLatch l = new CountDownLatch(1);
        Ui.post(new Runnable() { public void run() {
            if (panel != null) panel.setVisibility(v ? View.VISIBLE : View.INVISIBLE);
            l.countDown();
        } });
        try { l.await(500, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { }
    }

    /** Rettangolo del pannello sullo schermo (escluso dal controllo "schermo fermo"). */
    public Rect panelRect() {
        LinearLayout p = panel;
        if (p == null || lp == null) return new Rect();
        return new Rect(lp.x, lp.y, lp.x + p.getWidth(), lp.y + p.getHeight());
    }

    public void setCount(final int n, final String extra) {
        Ui.post(new Runnable() { public void run() {
            if (counter != null) counter.setText("● " + n + (extra == null ? "" : " " + extra));
        } });
    }

    public void setStatus(final String s) {
        Ui.post(new Runnable() { public void run() { if (counter != null && state == ST_BUSY) counter.setText(s); } });
    }

    public void setStateAsync(final int st, final int n) {
        Ui.post(new Runnable() { public void run() { setState(st, n); } });
    }

    private void buildPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setBackground(Ui.round(0xEE0F1420, Ui.dp(this, 22)));
        int p = Ui.dp(this, 6);
        panel.setPadding(p, p, p, p);
        panel.setElevation(Ui.dp(this, 6));

        lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        lp.x = Ui.dp(this, 8);
        lp.y = (int) (dm.heightPixels * 0.30f);
        wm.addView(panel, lp);
    }

    private void setState(int st, int n) {
        if (panel == null || st == state) { if (counter != null && st != ST_IDLE) counter.setText("● " + n); return; }
        state = st;
        panel.removeAllViews();
        counter = null;
        placeFor(st);
        if (st == ST_FAST) {
            // modalita' Speed: solo contatore e ■, in alto a destra (resta visibile nelle foto,
            // il motore lo riconosce come elemento fermo e lo scarta)
            counter = Ui.text(this, "● " + n, 14, Ui.ACCENT, true);
            counter.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 4), 0);
            panel.addView(counter);
            addBtn("■", Ui.GREEN, 0xFF04210F, new View.OnClickListener() { public void onClick(View v) { if (actions != null) actions.onFinish(); } });
            return;
        }
        panel.addView(dragHandle());
        if (st == ST_IDLE) {
            addBtn("⬇ Auto", Ui.ACCENT, 0xFF06221D, new View.OnClickListener() { public void onClick(View v) { if (actions != null) actions.onAuto(); } });
            addBtn("✋ Manuale", Ui.ORANGE, 0xFF2A1404, new View.OnClickListener() { public void onClick(View v) { if (actions != null) actions.onManual(); } });
            addBtn("✕", Ui.CARD2, Ui.TEXT, new View.OnClickListener() { public void onClick(View v) { if (actions != null) actions.onCancel(); } });
        } else if (st == ST_AUTO || st == ST_MANUAL) {
            counter = Ui.text(this, "● " + n, 15, st == ST_AUTO ? Ui.ACCENT : Ui.ORANGE, true);
            int pp = Ui.dp(this, 8);
            counter.setPadding(pp, 0, pp, 0);
            panel.addView(counter);
            addBtn(st == ST_AUTO ? "■ Stop" : "✓ Fine", Ui.GREEN, 0xFF04210F, new View.OnClickListener() { public void onClick(View v) { if (actions != null) actions.onFinish(); } });
            addBtn("✕", Ui.CARD2, Ui.TEXT, new View.OnClickListener() { public void onClick(View v) { if (actions != null) actions.onCancel(); } });
        } else {
            counter = Ui.text(this, "Elaboro…", 15, Ui.TEXT, true);
            int pp = Ui.dp(this, 10);
            counter.setPadding(pp, pp, pp, pp);
            panel.addView(counter);
        }
    }

    private int savedX = -1, savedY = -1;

    private void placeFor(int st) {
        if (lp == null) return;
        if (st == ST_FAST) {
            savedX = lp.x; savedY = lp.y;
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.x = Ui.dp(this, 6);
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            lp.y = (id > 0 ? getResources().getDimensionPixelSize(id) : 0) + Ui.dp(this, 6);
        } else if (lp.gravity != (Gravity.TOP | Gravity.START)) {
            lp.gravity = Gravity.TOP | Gravity.START;
            if (savedX >= 0) { lp.x = savedX; lp.y = savedY; }
        } else return;
        try { wm.updateViewLayout(panel, lp); } catch (Exception ignored) { }
    }

    private void addBtn(String t, int bg, int fg, View.OnClickListener l) {
        Button b = Ui.button(this, t, bg, fg);
        b.setTextSize(14);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        l2.leftMargin = Ui.dp(this, 4);
        panel.addView(b, l2);
    }

    private View dragHandle() {
        TextView h = Ui.text(this, "⋮⋮", 18, Ui.SUB, true);
        h.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        h.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: sx = e.getRawX(); sy = e.getRawY(); ox = lp.x; oy = lp.y; return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = ox + (int) (e.getRawX() - sx); lp.y = oy + (int) (e.getRawY() - sy);
                        try { wm.updateViewLayout(panel, lp); } catch (Exception ignored) { }
                        return true;
                }
                return false;
            }
        });
        return h;
    }
}
