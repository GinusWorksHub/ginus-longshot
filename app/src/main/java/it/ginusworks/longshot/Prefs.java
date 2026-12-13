package it.ginusworks.longshot;

import android.content.Context;
import android.content.SharedPreferences;

/** Impostazioni dell'app. */
public final class Prefs {
    private final SharedPreferences sp;

    public Prefs(Context c) { sp = c.getSharedPreferences("longshot", Context.MODE_PRIVATE); }

    public String format() { return sp.getString("format", "pdf"); }          // pdf | jpg
    public String pdfMode() { return sp.getString("pdf_mode", "long"); }      // long | a4
    public int jpgQuality() { return sp.getInt("jpg_q", 90); }
    public int stepPct() { return sp.getInt("step_area", 65); }               // % dell'area che scorre (25..80)
    public int settleMs() { return sp.getInt("settle", 500); }
    public boolean includeHeader() { return sp.getBoolean("header", true); }
    public boolean includeFooter() { return sp.getBoolean("footer", false); }
    public String autoMode() { return sp.getString("auto_mode", "precise"); } // precise | fast
    public int fastSpeed() { return sp.getInt("fast_speed", 3); }              // 1..5
    public boolean splashDone() { return sp.getBoolean("splash_done", false); }

    /** Ripristina tutte le impostazioni predefinite. */
    public void reset() { sp.edit().clear().apply(); }

    public void set(String k, String v) { sp.edit().putString(k, v).apply(); }
    public void set(String k, int v) { sp.edit().putInt(k, v).apply(); }
    public void set(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
}
