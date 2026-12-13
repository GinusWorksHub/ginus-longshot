package it.ginusworks.longshot;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import it.ginusworks.longshot.core.Composer;
import it.ginusworks.longshot.core.FrameFeat;

/**
 * Catture grezze: durante lo scroll si salvano solo le foto (PNG) e la loro impronta.
 * La cucitura si fa alla fine con {@link #compose}.
 */
public final class RawStore {

    public int w, h, statusH, navH;
    public String source = "";
    public final List<Integer> hints = new ArrayList<>();
    private final File dir;
    private ExecutorService writer;
    private final Semaphore slots = new Semaphore(3); // massimo 3 catture in coda
    private volatile String error;

    private RawStore(File d) { dir = d; }

    public static File dir(Context c) { return new File(c.getCacheDir(), "session/raw"); }

    public static boolean exists(Context c) { return new File(dir(c), "raw.txt").exists(); }

    /** Nuova cattura: cancella la precedente (grezza e cucita). */
    public static RawStore create(Context c, int w, int h, int statusH, int navH, String source) {
        File d = dir(c);
        File[] fs = d.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        d.mkdirs();
        Session.discard(c);
        RawStore r = new RawStore(d);
        r.w = w; r.h = h; r.statusH = statusH; r.navH = navH; r.source = source == null ? "" : source;
        r.writer = Executors.newSingleThreadExecutor();
        return r;
    }

    public int count() { return hints.size(); }

    /** Accoda una cattura (il salvataggio avviene in un thread a parte). */
    public void add(final int[] px, int hint) {
        if (error != null) throw new RuntimeException(error);
        final int i = hints.size();
        hints.add(hint);
        slots.acquireUninterruptibly();
        writer.execute(new Runnable() { public void run() {
            try {
                Bitmap b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
                try (OutputStream o = new BufferedOutputStream(new FileOutputStream(new File(dir, "f_" + i + ".png")), 1 << 16)) {
                    b.compress(Bitmap.CompressFormat.PNG, 100, o);
                }
                b.recycle();
                FrameFeat f = FrameFeat.compute(px, w, h);
                try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(new File(dir, "f_" + i + ".feat")), 1 << 16))) {
                    f.write(o);
                }
            } catch (Throwable t) {
                error = "Spazio insufficiente o errore di scrittura: " + t.getMessage();
            } finally { slots.release(); }
        } });
    }

    /** Attende la fine dei salvataggi e scrive i metadati. */
    public void close() throws IOException {
        writer.shutdown();
        try { writer.awaitTermination(2, TimeUnit.MINUTES); } catch (InterruptedException ignored) { }
        if (error != null) throw new IOException(error);
        try (FileWriter fw = new FileWriter(new File(dir, "raw.txt"))) {
            fw.write("w=" + w + "\nh=" + h + "\nstatus=" + statusH + "\nnav=" + navH + "\n");
            fw.write("source=" + source.replace('\n', ' ') + "\n");
            StringBuilder sb = new StringBuilder();
            for (int x : hints) { if (sb.length() > 0) sb.append(','); sb.append(x); }
            fw.write("hints=" + sb + "\n");
        }
    }

    public void cancel(Context c) {
        if (writer != null) writer.shutdownNow();
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) f.delete();
    }

    public static RawStore load(Context c) throws IOException {
        RawStore r = new RawStore(dir(c));
        try (BufferedReader br = new BufferedReader(new FileReader(new File(r.dir, "raw.txt")))) {
            String line;
            while ((line = br.readLine()) != null) {
                int i = line.indexOf('=');
                if (i < 0) continue;
                String k = line.substring(0, i), v = line.substring(i + 1);
                switch (k) {
                    case "w": r.w = Integer.parseInt(v); break;
                    case "h": r.h = Integer.parseInt(v); break;
                    case "status": r.statusH = Integer.parseInt(v); break;
                    case "nav": r.navH = Integer.parseInt(v); break;
                    case "source": r.source = v; break;
                    case "hints": if (v.length() > 0) for (String p : v.split(",")) r.hints.add(Integer.parseInt(p)); break;
                }
            }
        }
        return r;
    }

    // ---------------------------------------------------------------- cucitura
    /** Cuce le catture grezze salvate e prepara la sessione per l'anteprima. */
    public static Session compose(final Context c, final Composer.Progress p) throws IOException {
        final RawStore r = load(c);
        if (r.count() == 0) throw new IOException("Nessuna cattura");
        Prefs pr = new Prefs(c);
        Session s = Session.create(c, r.source);
        Composer cp = new Composer(r.w, r.h, r.statusH, r.navH, pr.includeHeader(), pr.includeFooter());
        cp.run(new Composer.Source() {
            public int count() { return r.count(); }
            public FrameFeat feat(int i) throws IOException {
                try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(new File(r.dir, "f_" + i + ".feat")), 1 << 16))) {
                    return FrameFeat.read(in);
                }
            }
            public int[] pixels(int i) throws IOException {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap b = BitmapFactory.decodeFile(new File(r.dir, "f_" + i + ".png").getAbsolutePath(), o);
                if (b == null) throw new IOException("Cattura " + i + " illeggibile");
                int[] px = new int[r.w * r.h];
                b.getPixels(px, 0, r.w, 0, 0, r.w, r.h);
                b.recycle();
                return px;
            }
            public int hint(int i) { return r.hints.get(i); }
        }, s, p);
        s.frames = cp.used;
        s.save();
        return s;
    }

    // ---------------------------------------------------------------- diagnostica
    /** Esporta le catture grezze in uno zip nella cartella Download/GinusLongShot. */
    public static Uri exportZip(Context c) throws IOException {
        File d = dir(c);
        File[] fs = d.listFiles();
        if (fs == null || fs.length == 0) throw new IOException("Nessuna cattura grezza");
        ContentResolver cr = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, "LongShot_grezze_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".zip");
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GinusLongShot");
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = cr.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
        if (uri == null) throw new IOException("Impossibile creare lo zip");
        byte[] buf = new byte[1 << 16];
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(cr.openOutputStream(uri), 1 << 16))) {
            for (File f : fs) {
                if (f.getName().endsWith(".feat")) continue; // si ricalcolano dai PNG
                z.putNextEntry(new ZipEntry(f.getName()));
                try (FileInputStream in = new FileInputStream(f)) {
                    int n;
                    while ((n = in.read(buf)) > 0) z.write(buf, 0, n);
                }
                z.closeEntry();
            }
        } catch (IOException e) { cr.delete(uri, null, null); throw e; }
        v.clear();
        v.put(MediaStore.MediaColumns.IS_PENDING, 0);
        cr.update(uri, v, null, null);
        return uri;
    }
}
