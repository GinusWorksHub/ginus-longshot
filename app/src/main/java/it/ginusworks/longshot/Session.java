package it.ginusworks.longshot;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.util.ArrayList;
import java.util.List;

import it.ginusworks.longshot.core.Stitcher;

/**
 * Una cattura lunga salvata a strisce PNG nella cache dell'app
 * (cosi' non serve tenere in memoria un'immagine gigantesca).
 */
public final class Session implements Stitcher.Sink {

    public int width;
    public final List<Integer> heights = new ArrayList<>();
    public long total;
    public int frames;
    public String source = "";
    private float[] energy = new float[4096];
    private final File dir;

    private Session(File dir) { this.dir = dir; }

    public static File dir(Context c) { return new File(c.getCacheDir(), "session/out"); }

    /** Nuova sessione: cancella la precedente. */
    public static Session create(Context c, String source) {
        File d = dir(c);
        deleteAll(d);
        d.mkdirs();
        Session s = new Session(d);
        s.source = source == null ? "" : source;
        return s;
    }

    public static boolean exists(Context c) {
        return new File(dir(c), "meta.txt").exists();
    }

    private static void deleteAll(File d) {
        File[] fs = d.listFiles();
        if (fs != null) for (File f : fs) f.delete();
    }

    public static void discard(Context c) { deleteAll(dir(c)); }

    @Override
    public void append(int[] px, int w, int r0, int r1) {
        int h = r1 - r0;
        if (h <= 0) return;
        width = w;
        Bitmap b = Bitmap.createBitmap(px, r0 * w, w, w, h, Bitmap.Config.ARGB_8888);
        File f = new File(dir, "strip_" + heights.size() + ".png");
        try (FileOutputStream o = new FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        } catch (IOException e) {
            throw new RuntimeException("Spazio insufficiente per salvare la cattura", e);
        } finally { b.recycle(); }
        // energia per riga (per i tagli puliti delle pagine)
        ensure((int) total + h);
        for (int y = 0; y < h; y++) {
            int base = (r0 + y) * w; long e = 0; int prev = lum(px[base]);
            for (int x = 2; x < w; x += 2) { int l = lum(px[base + x]); e += Math.abs(l - prev); prev = l; }
            energy[(int) total + y] = (float) e / (w / 2f);
        }
        heights.add(h);
        total += h;
    }

    private static int lum(int c) {
        return (((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) >> 8;
    }

    private void ensure(int n) {
        if (n <= energy.length) return;
        float[] e = new float[Math.max(n, energy.length * 2)];
        System.arraycopy(energy, 0, e, 0, energy.length);
        energy = e;
    }

    public float[] energy() {
        if (energy.length == total) return energy;
        float[] e = new float[(int) total];
        System.arraycopy(energy, 0, e, 0, (int) total);
        return e;
    }

    /** Salva i metadati: da qui in poi la sessione e' "pronta". */
    public void save() throws IOException {
        try (FileWriter w = new FileWriter(new File(dir, "meta.txt"))) {
            w.write("width=" + width + "\n");
            w.write("frames=" + frames + "\n");
            w.write("source=" + source.replace('\n', ' ') + "\n");
            StringBuilder sb = new StringBuilder();
            for (int h : heights) { if (sb.length() > 0) sb.append(','); sb.append(h); }
            w.write("heights=" + sb + "\n");
        }
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(new File(dir, "energy.bin"))))) {
            o.writeInt((int) total);
            for (int i = 0; i < total; i++) o.writeFloat(energy[i]);
        }
    }

    public static Session load(Context c) throws IOException {
        Session s = new Session(dir(c));
        try (BufferedReader r = new BufferedReader(new FileReader(new File(s.dir, "meta.txt")))) {
            String line;
            while ((line = r.readLine()) != null) {
                int i = line.indexOf('=');
                if (i < 0) continue;
                String k = line.substring(0, i), v = line.substring(i + 1);
                if (k.equals("width")) s.width = Integer.parseInt(v);
                else if (k.equals("frames")) s.frames = Integer.parseInt(v);
                else if (k.equals("source")) s.source = v;
                else if (k.equals("heights") && v.length() > 0)
                    for (String p : v.split(",")) { int h = Integer.parseInt(p); s.heights.add(h); s.total += h; }
            }
        }
        File ef = new File(s.dir, "energy.bin");
        if (ef.exists()) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(ef)))) {
                int n = in.readInt();
                s.energy = new float[n];
                for (int i = 0; i < n; i++) s.energy[i] = in.readFloat();
            }
        } else s.energy = new float[(int) s.total];
        return s;
    }

    public int count() { return heights.size(); }

    public long start(int i) {
        long s = 0;
        for (int k = 0; k < i; k++) s += heights.get(k);
        return s;
    }

    public Bitmap strip(int i, int sample, Bitmap.Config cfg) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = Math.max(1, sample);
        o.inPreferredConfig = cfg;
        return BitmapFactory.decodeFile(new File(dir, "strip_" + i + ".png").getAbsolutePath(), o);
    }
}
