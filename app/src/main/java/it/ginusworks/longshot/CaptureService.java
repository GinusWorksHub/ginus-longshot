package it.ginusworks.longshot;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.ViewConfiguration;

import java.nio.ByteBuffer;

import it.ginusworks.longshot.core.FastSelector;
import it.ginusworks.longshot.core.Stitcher;

/**
 * Servizio in primo piano che tiene aperta la cattura dello schermo
 * (MediaProjection) e gestisce i due modi: automatico e manuale.
 */
public class CaptureService extends Service implements LsA11yService.Actions {

    public static final String ACT_START = "start", ACT_STOP = "stop";
    public static final String EX_CODE = "code", EX_DATA = "data";
    private static final String CH = "capture";
    private static final int NOTIF = 7;
    private static final int MAX_FRAMES = 400;
    private static final long MAX_HEIGHT = 600_000;

    private static volatile boolean running;
    public static boolean isRunning() { return running; }

    private MediaProjection mp;
    private VirtualDisplay vd;
    private ImageReader reader;
    private HandlerThread imgThread, workThread;
    private Handler work;
    private final Object lock = new Object();
    private Image latest;
    private long frameSeq;
    private int W, H, statusH, navH;

    private volatile int mode = 0; // 0 fermo, 1 auto, 2 manuale
    private volatile boolean stopReq, cancelReq;
    private RawStore raw;
    private Stitcher probe;          // controllo veloce su catture ristrette in larghezza (1/3)
    private int kept;                // catture tenute
    private Prefs prefs;
    private static final int PS = 3; // riduzione solo in larghezza: le righe restano tutte (allineamento al pixel)

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACT_STOP.equals(intent.getAction())) { onCancel(); return START_NOT_STICKY; }
        if (ACT_START.equals(intent.getAction())) {
            if (mp != null) return START_NOT_STICKY;
            startForeground(NOTIF, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            int code = intent.getIntExtra(EX_CODE, 0);
            Intent data = intent.getParcelableExtra(EX_DATA);
            prefs = new Prefs(this);
            try {
                setup(code, data);
            } catch (Exception e) {
                Ui.toast(this, "Cattura schermo non avviata: " + e.getMessage());
                cleanup(); return START_NOT_STICKY;
            }
            LsA11yService a = LsA11yService.get();
            if (a == null) {
                Ui.toast(this, "Attiva prima il servizio di Accessibilità di LongShot");
                cleanup(); return START_NOT_STICKY;
            }
            running = true;
            a.showPanel(this);
            Ui.toast(this, "Apri la pagina da catturare e premi Auto o Manuale");
        }
        return START_NOT_STICKY;
    }

    private Notification notification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH) == null)
            nm.createNotificationChannel(new NotificationChannel(CH, "Cattura in corso", NotificationManager.IMPORTANCE_LOW));
        Intent stop = new Intent(this, CaptureService.class).setAction(ACT_STOP);
        PendingIntent pi = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent po = PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Ginus LongShot")
                .setContentText("Cattura schermo pronta")
                .setContentIntent(po)
                .addAction(new Notification.Action.Builder(null, "Ferma", pi).build())
                .setOngoing(true).build();
    }

    private void setup(int code, Intent data) {
        MediaProjectionManager mpm = getSystemService(MediaProjectionManager.class);
        mp = mpm.getMediaProjection(code, data);
        if (mp == null) throw new IllegalStateException("permesso negato");
        workThread = new HandlerThread("ls-work"); workThread.start();
        work = new Handler(workThread.getLooper());
        imgThread = new HandlerThread("ls-img"); imgThread.start();
        Handler ih = new Handler(imgThread.getLooper());
        mp.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { if (running) onCancel(); }
        }, ih);

        Display d = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        DisplayMetrics dm = new DisplayMetrics();
        d.getRealMetrics(dm);
        W = dm.widthPixels; H = dm.heightPixels;
        statusH = dimen("status_bar_height");
        navH = dimen("navigation_bar_height");
        reader = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 3);
        reader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            @Override public void onImageAvailable(ImageReader r) {
                Image img = null;
                try { img = r.acquireLatestImage(); } catch (Exception ignored) { }
                if (img == null) return;
                synchronized (lock) {
                    if (latest != null) latest.close();
                    latest = img; frameSeq++;
                    lock.notifyAll();
                }
            }
        }, ih);
        vd = mp.createVirtualDisplay("LongShot", W, H, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, ih);
    }

    private int dimen(String name) {
        int id = getResources().getIdentifier(name, "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    // ---------------------------------------------------------------- catture

    /** Copia l'ultimo fotogramma in un array ARGB. */
    private int[] grab() {
        synchronized (lock) {
            if (latest == null) return null;
            Image.Plane pl = latest.getPlanes()[0];
            ByteBuffer buf = pl.getBuffer();
            int ps = pl.getPixelStride(), rs = pl.getRowStride();
            int[] px = new int[W * H];
            byte[] row = new byte[rs];
            for (int y = 0; y < H; y++) {
                buf.position(y * rs);
                buf.get(row, 0, Math.min(rs, buf.remaining()));
                int o = y * W;
                for (int x = 0, i = 0; x < W; x++, i += ps)
                    px[o + x] = 0xFF000000 | ((row[i] & 255) << 16) | ((row[i + 1] & 255) << 8) | (row[i + 2] & 255);
            }
            return px;
        }
    }

    private void waitNewFrame(long since, long maxMs) {
        long end = SystemClock.uptimeMillis() + maxMs;
        synchronized (lock) {
            while (frameSeq <= since) {
                long left = end - SystemClock.uptimeMillis();
                if (left <= 0) break;
                try { lock.wait(left); } catch (InterruptedException e) { return; }
            }
        }
    }

    /** Cattura "pulita": nasconde il pannello, aspetta, cattura, lo rimostra. */
    private int[] cleanCapture(long settleMs) {
        LsA11yService a = LsA11yService.get();
        long seq;
        synchronized (lock) { seq = frameSeq; }
        if (a != null) a.setPanelVisible(false);
        SystemClock.sleep(Math.max(120, settleMs));
        waitNewFrame(seq, 250);
        int[] px = grab();
        if (a != null) a.setPanelVisible(true);
        return px;
    }

    private void newRaw(String src) {
        raw = RawStore.create(this, W, H, statusH, navH, src);
        probe = new Stitcher(W / PS, H, statusH, navH, false, new Stitcher.Sink() {
            public void append(int[] px, int w, int r0, int r1) { }
        });
        kept = 0;
    }

    /** Riduzione 1/3 in larghezza con media dei pixel (per la sonda). */
    private int[] down(int[] px) {
        int w = W / PS;
        int[] o = new int[w * H];
        for (int y = 0; y < H; y++) {
            int base = y * W, ob = y * w;
            for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0;
                for (int i = 0; i < PS; i++) {
                    int c = px[base + x * PS + i];
                    r += (c >> 16) & 255; g += (c >> 8) & 255; b += c & 255;
                }
                o[ob + x] = 0xFF000000 | ((r / PS) << 16) | ((g / PS) << 8) | (b / PS);
            }
        }
        return o;
    }

    // ---------------------------------------------------------------- azioni pannello
    @Override public void onAuto() {
        if (mode != 0) return;
        mode = 1; stopReq = false; cancelReq = false;
        final boolean fast = "fast".equals(prefs.autoMode());
        LsA11yService a = LsA11yService.get();
        if (a != null) a.setStateAsync(LsA11yService.ST_AUTO, 0);
        work.post(new Runnable() { public void run() { if (fast) runFast(); else runAuto(); } });
    }

    @Override public void onManual() {
        if (mode != 0) return;
        mode = 2; stopReq = false; cancelReq = false;
        LsA11yService a = LsA11yService.get();
        if (a != null) a.setStateAsync(LsA11yService.ST_MANUAL, 0);
        Ui.toast(this, "Scorri con calma verso il basso: catturo ogni volta che ti fermi");
        work.post(new Runnable() { public void run() { runManual(); } });
    }

    @Override public void onFinish() { stopReq = true; }

    @Override public void onCancel() {
        cancelReq = true; stopReq = true;
        if (mode == 0) cleanup(); // niente cattura in corso: si chiude e basta (l'ultima cattura resta)
    }

    // ---------------------------------------------------------------- modo automatico
    private void runAuto() {
        try {
            newRaw("auto");
            int slop = ViewConfiguration.get(this).getScaledTouchSlop();
            int noMove = 0, fails = 0, forced = 0, expected = -1;
            boolean first = true;
            while (!stopReq) {
                int[] px = cleanCapture(first ? 200 : prefs.settleMs());
                if (px == null) { SystemClock.sleep(200); continue; }
                int warnBefore = probe.getWarnings();
                int res = probe.add(Stitcher.frame(down(px), W / PS, H), first ? -1 : expected, true);
                first = false;
                // aggancio "forzato" 3 volte di fila: la pagina non scorre davvero (o non e' agganciabile)
                if (probe.getWarnings() > warnBefore) { if (++forced >= 3) { Ui.toast(this, "La pagina non scorre più: fine cattura"); break; } }
                else forced = 0;
                if (res == Stitcher.NO_MOVE) { if (++noMove >= 2) break; }
                else {
                    noMove = 0;
                    raw.add(px, res == Stitcher.OK ? probe.getLastD() : -1);
                    kept++;
                }
                LsA11yService a = LsA11yService.get();
                if (a == null) break;
                a.setCount(kept, null);
                if (kept >= MAX_FRAMES || probe.getHeightSoFar() >= MAX_HEIGHT) {
                    Ui.toast(this, "Raggiunto il limite massimo di lunghezza"); break;
                }
                if (stopReq) break;
                Swipe sw = swipeFor(prefs.stepPct(), slop);
                expected = sw.expected;
                if (!a.swipeBlocking(sw.x, sw.y0, sw.y1, sw.dur)) { SystemClock.sleep(300); if (++fails > 5) break; }
            }
        } catch (Throwable t) {
            Ui.toast(this, "Errore: " + t.getMessage());
            cancelReq = true;
        }
        end();
    }

    /** Parametri di uno swipe. */
    private static final class Swipe { float x, y0, y1; long dur; int expected; }

    /**
     * Swipe calcolato sull'area che scorre (misurata dalla sonda dopo le prime due foto):
     * parte appena sopra il box in basso, a un quarto della larghezza (lontano dai
     * pulsanti flottanti, che di solito stanno al centro o a destra).
     */
    private Swipe swipeFor(int pct, int slop) {
        Swipe s = new Swipe();
        int top = probe.getTop(), cb = probe.getContentBottom();
        if (top < 0 || cb <= top) { top = statusH + H / 12; cb = H - navH - H / 6; } // non ancora misurata: stima prudente
        int L = cb - top;
        int margin = Math.max(Ui.dp(this, 28), H / 40);
        int step = L * Math.max(25, Math.min(80, pct)) / 100;
        s.x = W * 0.25f;
        s.y0 = cb - margin;
        s.y1 = s.y0 - (step + slop);
        float minY = statusH + Ui.dp(this, 8);
        if (s.y1 < minY) s.y1 = minY;
        s.expected = (int) (s.y0 - s.y1) - slop;
        s.dur = 450 + (long) ((s.y0 - s.y1) / 3);
        return s;
    }

    // ---------------------------------------------------------------- modo Speed
    /**
     * Trascinamento lento e continuo; le foto si prendono al volo e si tengono solo
     * quando la pagina e' avanzata abbastanza (circa 30% di schermo), sempre con
     * una parte in comune con la precedente.
     */
    private void runFast() {
        try {
            newRaw("speed");
            int[] px0 = cleanCapture(200);
            if (px0 == null) throw new IllegalStateException("nessuna immagine");
            probe.add(Stitcher.frame(down(px0), W / PS, H), -1, false);
            raw.add(px0, -1); kept = 1;
            LsA11yService a = LsA11yService.get();
            if (a == null) throw new IllegalStateException("Accessibilità non attiva");
            a.setStateAsync(LsA11yService.ST_FAST, kept);
            FastSelector<int[]> sel = new FastSelector<>(probe, (int) ((H - statusH - navH) * 0.30f),
                    new FastSelector.Keeper<int[]>() {
                        public void keep(int[] shot, int d) { raw.add(shot, d); kept++; }
                    });
            long[] durs = {3000, 2400, 1800, 1400, 1000};
            long dur = durs[Math.max(1, Math.min(5, prefs.fastSpeed())) - 1];
            float x = W * 0.25f, y0 = H * 0.78f, y1 = H * 0.22f;
            int fails = 0;
            while (!stopReq) {
                a = LsA11yService.get();
                if (a == null) break;
                if (probe.getTop() >= 0 && probe.getContentBottom() > probe.getTop()) {
                    int L = probe.getContentBottom() - probe.getTop();
                    sel.setKeepStep((int) (L * 0.35f));
                    y0 = probe.getContentBottom() - Math.max(Ui.dp(this, 28), H / 40);
                    y1 = statusH + Ui.dp(this, 8);
                }
                java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean(false);
                if (!a.swipeAsync(x, y0, y1, dur, done)) { SystemClock.sleep(300); if (++fails > 5) break; continue; }
                sel.beginDrag();
                long seen; synchronized (lock) { seen = frameSeq; }
                long deadline = SystemClock.uptimeMillis() + dur + 4000;
                while (!done.get() && !stopReq && SystemClock.uptimeMillis() < deadline) {
                    waitNewFrame(seen, 120);
                    synchronized (lock) { seen = frameSeq; }
                    int[] f = grab();
                    if (f == null) continue;
                    sel.onFrame(f, Stitcher.frame(down(f), W / PS, H));
                    a.setCount(kept, null);
                    if (kept >= MAX_FRAMES || probe.getHeightSoFar() >= MAX_HEIGHT) { stopReq = true; Ui.toast(this, "Raggiunto il limite massimo di lunghezza"); }
                }
                if (stopReq) break;
                // trascinamento finito: si aspetta che la pagina si fermi e si controlla
                SystemClock.sleep(350);
                int[] f = grab();
                if (f == null) continue;
                boolean finished = sel.afterDrag(f, Stitcher.frame(down(f), W / PS, H));
                a.setCount(kept, null);
                if (finished) { Ui.toast(this, sel.endReason + ": fine cattura"); break; }
            }
        } catch (Throwable t) {
            Ui.toast(this, "Errore: " + t.getMessage());
            cancelReq = true;
        }
        end();
    }

    // ---------------------------------------------------------------- modo manuale
    private void runManual() {
        try {
            newRaw("manuale");
            int[] px = cleanCapture(150);
            if (px != null) { probe.add(Stitcher.frame(down(px), W / PS, H), -1, false); raw.add(px, -1); kept++; }
            LsA11yService a = LsA11yService.get();
            if (a != null) a.setCount(kept, null);
            int[] capturedSig = sig(px, null);
            int[] lastSig = capturedSig;
            long lastChange = SystemClock.uptimeMillis();
            long seen;
            synchronized (lock) { seen = frameSeq; }
            Vibrator vib = getSystemService(Vibrator.class);
            while (!stopReq) {
                waitNewFrame(seen, 150);
                synchronized (lock) { seen = frameSeq; }
                a = LsA11yService.get();
                if (a == null) break;
                Rect excl = a.panelRect();
                int[] cur = sigLatest(excl);
                if (cur == null) continue;
                long now = SystemClock.uptimeMillis();
                if (differs(cur, lastSig, excl)) { lastSig = cur; lastChange = now; continue; }
                if (now - lastChange < 380 || !differs(cur, capturedSig, excl)) continue;
                // schermo fermo e diverso dall'ultima cattura: si cattura
                int[] f = cleanCapture(120);
                if (f == null) continue;
                int res = probe.add(Stitcher.frame(down(f), W / PS, H), -1, false);
                capturedSig = sig(f, null);
                lastSig = capturedSig;
                synchronized (lock) { seen = frameSeq; }
                if (res == Stitcher.FAIL) {
                    // non si aggancia alla precedente: la si scarta e si avvisa
                    if (vib != null) vib.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE));
                    Ui.toast(this, "Troppo veloce o verso l'alto: torna un po' su e scorri di meno");
                } else if (res == Stitcher.OK) {
                    raw.add(f, probe.getLastD());
                    kept++;
                    a.setCount(kept, null);
                }
                if (kept >= MAX_FRAMES || probe.getHeightSoFar() >= MAX_HEIGHT) {
                    Ui.toast(this, "Raggiunto il limite massimo di lunghezza"); break;
                }
            }
        } catch (Throwable t) {
            Ui.toast(this, "Errore: " + t.getMessage());
            cancelReq = true;
        }
        end();
    }

    // firma leggera dello schermo: griglia di luminosita'
    private static final int GX = 24, GY = 96;

    private int[] sigLatest(Rect excl) {
        synchronized (lock) {
            if (latest == null) return null;
            Image.Plane pl = latest.getPlanes()[0];
            ByteBuffer buf = pl.getBuffer();
            int ps = pl.getPixelStride(), rs = pl.getRowStride();
            int[] s = new int[GX * GY];
            for (int j = 0; j < GY; j++) {
                int y = (int) ((j + 0.5f) * H / GY);
                for (int i = 0; i < GX; i++) {
                    int x = (int) ((i + 0.5f) * W / GX);
                    int o = y * rs + x * ps;
                    if (o + 2 >= buf.limit()) continue;
                    s[j * GX + i] = ((buf.get(o) & 255) * 77 + (buf.get(o + 1) & 255) * 150 + (buf.get(o + 2) & 255) * 29) >> 8;
                }
            }
            return s;
        }
    }

    private int[] sig(int[] px, Rect excl) {
        if (px == null) return new int[0];
        int[] s = new int[GX * GY];
        for (int j = 0; j < GY; j++) {
            int y = (int) ((j + 0.5f) * H / GY);
            for (int i = 0; i < GX; i++) {
                int x = (int) ((i + 0.5f) * W / GX);
                int c = px[y * W + x];
                s[j * GX + i] = (((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) >> 8;
            }
        }
        return s;
    }

    private boolean differs(int[] a, int[] b, Rect excl) {
        if (a.length != b.length) return true;
        int diff = 0;
        for (int j = 0; j < GY; j++) {
            int y = (int) ((j + 0.5f) * H / GY);
            for (int i = 0; i < GX; i++) {
                int x = (int) ((i + 0.5f) * W / GX);
                if (excl != null && excl.contains(x, y)) continue;
                if (Math.abs(a[j * GX + i] - b[j * GX + i]) > 10) diff++;
            }
        }
        return diff > GX * GY / 150;
    }

    // ---------------------------------------------------------------- fine
    private void end() {
        LsA11yService a = LsA11yService.get();
        boolean ok = !cancelReq && raw != null && kept > 0;
        // la cattura schermo non serve piu': si chiude subito, poi si cuce con calma
        stopProjection();
        if (ok) {
            if (a != null) a.setStateAsync(LsA11yService.ST_BUSY, 0);
            try {
                raw.close();
                final LsA11yService fa = a;
                Session s = RawStore.compose(this, new it.ginusworks.longshot.core.Composer.Progress() {
                    public void on(String m) { if (fa != null) fa.setStatus(m); }
                });
                if (s.total <= 0) throw new IllegalStateException("risultato vuoto");
            } catch (Throwable t) {
                ok = false;
                Ui.toast(this, "Unione non riuscita: " + t.getMessage());
            }
        } else if (raw != null) raw.cancel(this);
        cleanup();
        if (ok) {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 70, 90, 70}, -1));
            Intent i = new Intent(this, PreviewActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            Context c = a != null ? a : this;
            try { c.startActivity(i); } catch (Exception e) { Ui.toast(this, "Cattura pronta: apri LongShot"); }
        }
    }

    private void stopProjection() {
        try { if (vd != null) vd.release(); } catch (Exception ignored) { }
        vd = null;
        running = false;
        try { if (mp != null) mp.stop(); } catch (Exception ignored) { }
        mp = null;
    }

    private void cleanup() {
        running = false;
        mode = 0;
        LsA11yService a = LsA11yService.get();
        if (a != null) a.removePanel();
        stopProjection();
        synchronized (lock) { if (latest != null) { latest.close(); latest = null; } }
        try { if (reader != null) reader.close(); } catch (Exception ignored) { }
        reader = null;
        if (imgThread != null) imgThread.quitSafely();
        if (workThread != null) workThread.quitSafely();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() { running = false; super.onDestroy(); }
}
