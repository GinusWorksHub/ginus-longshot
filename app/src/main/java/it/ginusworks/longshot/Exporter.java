package it.ginusworks.longshot;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import it.ginusworks.longshot.core.CutPlanner;
import it.ginusworks.longshot.core.JpegEncoder;
import it.ginusworks.longshot.core.PdfWriter;

/** Esportazione in JPG (anche in piu' parti) o PDF, salvata in Immagini / Documenti. */
public final class Exporter {

    public interface Progress { void on(String msg); }

    public static final int JPG_MAX = 65000;

    private final Context ctx;
    private final Session s;
    private final Prefs prefs;

    public Exporter(Context c, Session s) { this.ctx = c; this.s = s; this.prefs = new Prefs(c); }

    private static String stamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
    }

    /** Copia nel buffer le righe [a,b) dell'immagine complessiva, una striscia alla volta. */
    private interface RowSink { void rows(int[] px, int offset, int n) throws IOException; }

    private void readRows(long a, long b, RowSink sink) throws IOException {
        long pos = 0;
        int w = s.width;
        for (int i = 0; i < s.count(); i++) {
            int h = s.heights.get(i);
            long k0 = pos, k1 = pos + h;
            pos = k1;
            if (k1 <= a || k0 >= b) continue;
            Bitmap bm = s.strip(i, 1, Bitmap.Config.ARGB_8888);
            if (bm == null) throw new IOException("Striscia " + i + " illeggibile");
            int from = (int) Math.max(0, a - k0), to = (int) Math.min(h, b - k0);
            int[] buf = new int[w * 64];
            for (int y = from; y < to; y += 64) {
                int n = Math.min(64, to - y);
                bm.getPixels(buf, 0, w, 0, y, w, n);
                sink.rows(buf, 0, n);
            }
            bm.recycle();
        }
    }

    // ------------------------------------------------------------------ JPG
    public List<Uri> exportJpg(int a, int b, Progress p) throws IOException {
        int[][] parts = CutPlanner.split(s.energy(), a, b, JPG_MAX);
        String base = "LongShot_" + stamp();
        List<Uri> out = new ArrayList<>();
        ContentResolver cr = ctx.getContentResolver();
        for (int i = 0; i < parts.length; i++) {
            final int pi = i;
            String name = base + (parts.length > 1 ? "_p" + (i + 1) : "") + ".jpg";
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GinusLongShot");
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
            if (uri == null) throw new IOException("Impossibile creare il file in Immagini");
            final int h = parts[i][1] - parts[i][0];
            try (OutputStream os = new BufferedOutputStream(cr.openOutputStream(uri), 1 << 16)) {
                final JpegEncoder enc = new JpegEncoder(os, s.width, h, prefs.jpgQuality());
                final int[] done = {0};
                readRows(parts[i][0], parts[i][1], new RowSink() {
                    public void rows(int[] px, int off, int n) throws IOException {
                        enc.writeRows(px, off, s.width, n);
                        done[0] += n;
                        if (p != null && (done[0] % 2048) < 64)
                            p.on("JPG " + (pi + 1) + "/" + parts.length + " — " + (100L * done[0] / h) + "%");
                    }
                });
                enc.finish();
            } catch (IOException | RuntimeException e) {
                cr.delete(uri, null, null);
                throw e;
            }
            v.clear();
            v.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, v, null, null);
            out.add(uri);
        }
        return out;
    }

    // ------------------------------------------------------------------ PDF
    public Uri exportPdf(int a, int b, Progress p) throws IOException {
        // strisce "virtuali" = strisce reali ritagliate su [a,b)
        final List<int[]> vs = new ArrayList<>(); // {indice, da, a}
        long pos = 0;
        for (int i = 0; i < s.count(); i++) {
            int h = s.heights.get(i);
            long k0 = pos, k1 = pos + h; pos = k1;
            if (k1 <= a || k0 >= b) continue;
            vs.add(new int[]{i, (int) Math.max(0, a - k0), (int) Math.min(h, b - k0)});
        }
        final int[] hs = new int[vs.size()];
        for (int i = 0; i < hs.length; i++) hs[i] = vs.get(i)[2] - vs.get(i)[1];

        int total = b - a;
        int[][] pages;
        if ("a4".equals(prefs.pdfMode())) {
            int pageH = (int) Math.round(842.0 * s.width / 595.0);
            float[] en = s.energy();
            float[] sub = new float[total];
            System.arraycopy(en, a, sub, 0, Math.min(total, en.length - a));
            pages = CutPlanner.plan(sub, 0, total, pageH, 0.15f);
        } else pages = new int[][]{{0, total}};

        String name = "LongShot_" + stamp() + ".pdf";
        ContentResolver cr = ctx.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/GinusLongShot");
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = null;
        try { uri = cr.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v); }
        catch (Exception ignored) { }
        if (uri == null) { // ripiego: cartella Download
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GinusLongShot");
            uri = cr.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
        }
        if (uri == null) throw new IOException("Impossibile creare il PDF");

        final int q = Math.min(prefs.jpgQuality(), 92);
        try (OutputStream os = new BufferedOutputStream(cr.openOutputStream(uri), 1 << 16)) {
            PdfWriter.write(os, s.width, hs, new PdfWriter.StripJpeg() {
                public byte[] jpeg(int idx) throws IOException {
                    if (p != null) p.on("PDF — immagine " + (idx + 1) + "/" + hs.length);
                    int[] e = vs.get(idx);
                    Bitmap bm = s.strip(e[0], 1, Bitmap.Config.ARGB_8888);
                    if (bm == null) throw new IOException("Striscia illeggibile");
                    int h = e[2] - e[1];
                    ByteArrayOutputStream bo = new ByteArrayOutputStream(s.width * h / 2);
                    JpegEncoder enc = new JpegEncoder(bo, s.width, h, q);
                    int[] buf = new int[s.width * 64];
                    for (int y = 0; y < h; y += 64) {
                        int n = Math.min(64, h - y);
                        bm.getPixels(buf, 0, s.width, 0, e[1] + y, s.width, n);
                        enc.writeRows(buf, 0, s.width, n);
                    }
                    enc.finish();
                    bm.recycle();
                    return bo.toByteArray();
                }
            }, pages, 595, "LongShot " + (s.source == null ? "" : s.source));
        } catch (IOException | RuntimeException e) {
            cr.delete(uri, null, null);
            throw e;
        }
        v.clear();
        v.put(MediaStore.MediaColumns.IS_PENDING, 0);
        cr.update(uri, v, null, null);
        return uri;
    }
}
