package it.ginusworks.longshot;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.LruCache;
import android.view.View;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Anteprima a piena qualita': le strisce vengono caricate solo quando entrano
 * in vista (e tenute in una piccola cache), cosi' anche catture lunghissime
 * restano nitide senza esaurire la memoria.
 */
public class LongPreviewView extends View {

    private Session s;
    private final List<Integer> heights = new ArrayList<>();
    private int imgW = 1;
    private long total = 1;
    private long cropTop, cropBottom;
    private final Paint shade = new Paint(), line = new Paint(), ph = new Paint(),
            bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Set<Integer> pending = new HashSet<>();
    private final LruCache<Integer, Bitmap> cache = new LruCache<Integer, Bitmap>(48 * 1024 * 1024) {
        @Override protected int sizeOf(Integer k, Bitmap b) { return b.getByteCount(); }
    };
    private int sample = 1;
    private int vpTop = 0, vpBottom = 0; // zona visibile (dalla ScrollView)

    /** Chiamato dalla ScrollView a ogni scorrimento. */
    public void setViewport(int top, int bottom) {
        if (top == vpTop && bottom == vpBottom) return;
        vpTop = top; vpBottom = bottom; invalidate();
    }

    public LongPreviewView(Context c) {
        super(c);
        shade.setColor(0xB0000000);
        line.setColor(Ui.ORANGE); line.setStrokeWidth(Ui.dp(c, 2));
        ph.setColor(Ui.CARD);
    }

    public void setData(Session ss) {
        s = ss;
        cache.evictAll();
        synchronized (pending) { pending.clear(); }
        heights.clear(); heights.addAll(ss.heights);
        imgW = Math.max(1, ss.width); total = Math.max(1, ss.total);
        requestLayout(); invalidate();
    }

    public void setCrop(long top, long bottom) { cropTop = top; cropBottom = bottom; invalidate(); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        long h = (long) (total * ((float) w / imgW));
        setMeasuredDimension(w, (int) Math.min(h, Integer.MAX_VALUE / 2));
        // si riduce solo se lo schermo e' molto piu' stretto dell'immagine
        sample = 1;
        while (w > 0 && imgW / (sample * 2) >= w) sample *= 2;
    }

    private void request(final int i) {
        synchronized (pending) { if (!pending.add(i)) return; }
        final Session ss = s;
        loader.execute(new Runnable() { public void run() {
            Bitmap b = ss == s ? ss.strip(i, sample, Bitmap.Config.ARGB_8888) : null;
            synchronized (pending) { pending.remove(i); }
            if (b != null && ss == s) { cache.put(i, b); postInvalidate(); }
        } });
    }

    @Override protected void onDraw(Canvas c) {
        if (s == null) return;
        float sc = (float) getWidth() / imgW;
        // con l'accelerazione grafica il disegno viene "registrato": la zona visibile
        // la comunica la ScrollView, non il clip del Canvas
        int vt = vpTop, vb = vpBottom > 0 ? vpBottom : getResources().getDisplayMetrics().heightPixels;
        Rect clip = new Rect(0, vt, getWidth(), vb);
        float y = 0;
        RectF dst = new RectF();
        int margin = clip.height();
        for (int i = 0; i < heights.size(); i++) {
            float h = heights.get(i) * sc;
            boolean visible = y + h >= clip.top && y <= clip.bottom;
            boolean near = y + h >= clip.top - margin && y <= clip.bottom + margin;
            if (visible || near) {
                Bitmap b = cache.get(i);
                if (b == null) request(i);
                if (visible) {
                    dst.set(0, y, getWidth(), y + h);
                    if (b != null) c.drawBitmap(b, null, dst, bmp); else c.drawRect(dst, ph);
                }
            }
            y += h;
        }
        if (cropTop > 0) {
            float t = cropTop * sc;
            c.drawRect(0, 0, getWidth(), t, shade);
            c.drawLine(0, t, getWidth(), t, line);
        }
        if (cropBottom > 0) {
            float b = (total - cropBottom) * sc;
            c.drawRect(0, b, getWidth(), getHeight(), shade);
            c.drawLine(0, b, getWidth(), b, line);
        }
    }

    public void recycle() { loader.shutdownNow(); cache.evictAll(); }
}
