package it.ginusworks.longshot;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Piccoli aiuti grafici: tutta la UI e' costruita in codice, con lo stesso stile. */
public final class Ui {
    public static final int BG = 0xFF0F1420, CARD = 0xFF1A2233, CARD2 = 0xFF222C42,
            ACCENT = 0xFF22C3A6, ORANGE = 0xFFFF8A3D, TEXT = 0xFFE8ECF3, SUB = 0xFF9AA6B8,
            RED = 0xFFE5484D, GREEN = 0xFF3DD68C;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void post(Runnable r) { MAIN.post(r); }
    public static void postDelayed(Runnable r, long ms) { MAIN.postDelayed(r, ms); }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static void toast(final Context c, final String s) {
        post(new Runnable() { public void run() { Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_LONG).show(); } });
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(radiusPx);
        return g;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static Button button(Context c, String s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextColor(fg); b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = round(bg, dp(c, 14));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null));
        b.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        b.setStateListAnimator(null);
        return b;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, dp(c, 18)));
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static LinearLayout.LayoutParams lpMatch(Context c, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topMarginDp);
        return lp;
    }

    public static LinearLayout.LayoutParams lpWeight(Context c, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(c, marginDp); lp.rightMargin = dp(c, marginDp);
        return lp;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Barra in alto con titolo e pulsanti a destra. */
    public static LinearLayout topBar(Context c, String title, View... right) {
        LinearLayout bar = row(c);
        int p = dp(c, 12);
        bar.setPadding(dp(c, 18), p, p, p);
        TextView t = text(c, title, 21, TEXT, true);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        for (View v : right) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44));
            lp.leftMargin = dp(c, 6);
            bar.addView(v, lp);
        }
        return bar;
    }

    public static TextView iconButton(Context c, String glyph) {
        TextView t = text(c, glyph, 20, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(CARD2, dp(c, 22)), null));
        return t;
    }

    public static String fmt(long n) {
        return String.format(java.util.Locale.ITALY, "%,d", n);
    }

    public static int color(String hex) { return Color.parseColor(hex); }
}
