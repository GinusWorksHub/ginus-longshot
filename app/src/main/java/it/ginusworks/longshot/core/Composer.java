package it.ginusworks.longshot.core;

import java.io.IOException;

/**
 * Cucitura "a fine cattura" guardando tutte le catture insieme.
 *
 * 1. Elementi fissi: righe che non cambiano mai (intestazione, barra in basso)
 *    e "pezzi" di riga fermi mentre il resto scorre (pulsanti flottanti come ↓).
 * 2. Spostamento fra catture consecutive, ignorando i pezzi fermi.
 * 3. Cuciture: in mezzo alla zona in comune, su righe vuote fra una riga di testo
 *    e l'altra, e mai dentro le righe coperte da elementi flottanti.
 */
public final class Composer {

    public interface Source {
        int count();
        FrameFeat feat(int i) throws IOException;
        int[] pixels(int i) throws IOException;
        /** spostamento atteso fra i-1 e i in px (-1 se sconosciuto) */
        int hint(int i);
    }

    public interface Progress { void on(String msg); }

    private static final int BINS = FrameFeat.BINS, SCALE = FrameFeat.SCALE;
    private static final float SAME_T = 0.9f, MATCH_T = 4.5f;
    private static final int TEX_T = 20;

    private final int w, h, sTop, sBot;
    private final boolean includeHeader, includeFooter;

    // risultati (utili anche per i test)
    public int top, cb, warnings, used;
    public boolean[] mask;      // h*BINS: fascia coperta da un elemento fermo
    public boolean[] badRow;    // righe con elementi fermi (da non usare nelle cuciture)
    public int[] offsets;       // spostamento fra i-1 e i
    public int[] seams;         // riga di cucitura nella cattura i (inizio della sua fascia)

    public Composer(int w, int h, int statusBarH, int navBarH, boolean includeHeader, boolean includeFooter) {
        this.w = w; this.h = h;
        this.sTop = Math.max(0, Math.min(statusBarH, h / 4));
        this.sBot = h - Math.max(0, Math.min(navBarH, h / 4));
        this.includeHeader = includeHeader; this.includeFooter = includeFooter;
    }

    private static float rowDiff(FrameFeat a, int ra, FrameFeat b, int rb) {
        int ia = ra * BINS, ib = rb * BINS, s = 0;
        for (int k = 0; k < BINS; k++) s += Math.abs(a.bins[ia + k] - b.bins[ib + k]);
        return (float) s / (BINS * SCALE);
    }

    private boolean rowSame(FrameFeat a, FrameFeat b, int r) {
        return rowDiff(a, r, b, r) < SAME_T && Math.abs(a.energy[r] - b.energy[r]) < 0.5f;
    }

    public void run(Source src, Stitcher.Sink sink, Progress p) throws IOException {
        int n = src.count();
        if (n == 0) return;
        float[][] energy = new float[n][];
        boolean[][] blank = new boolean[n][];

        // ------------------------------------------------ 1. elementi fissi
        int[] rowDiffCnt = new int[h];
        int[] stCnt = new int[h * BINS], texCnt = new int[h * BINS];
        int moved = 0;
        FrameFeat prev = null;
        boolean[] pairMoved = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (p != null) p.on("Analizzo " + (i + 1) + "/" + n);
            FrameFeat f = src.feat(i);
            energy[i] = f.energy; blank[i] = f.blank;
            if (prev != null) {
                int diffRows = 0;
                boolean[] rd = new boolean[h];
                for (int r = sTop; r < sBot; r++) if (!rowSame(prev, f, r)) { rd[r] = true; diffRows++; }
                if (diffRows > Math.max(2, (sBot - sTop) * 3 / 100)) {
                    moved++; pairMoved[i] = true;
                    for (int r = sTop; r < sBot; r++) {
                        if (rd[r]) rowDiffCnt[r]++;
                        int base = r * BINS;
                        for (int b = 0; b < BINS; b++) {
                            int k = base + b;
                            if (prev.binTex(r, b) >= TEX_T && f.binTex(r, b) >= TEX_T) {
                                texCnt[k]++;
                                if (Math.abs(prev.bins[k] - f.bins[k]) < SCALE * 0.9f
                                        && Math.abs(prev.binTex(r, b) - f.binTex(r, b)) < 6) stCnt[k]++;
                            }
                        }
                    }
                }
            }
            prev = f;
        }

        top = sTop; cb = sBot;
        if (moved > 0) {
            float fixT = moved >= 4 ? 0.10f : 0.001f;
            while (top < sBot && rowDiffCnt[top] <= fixT * moved) top++;
            while (cb > top && rowDiffCnt[cb - 1] <= fixT * moved) cb--;
            if (top - sTop > (sBot - sTop) * 0.35f) top = sTop;
            if (sBot - cb > (sBot - sTop) * 0.35f) cb = sBot;
            if (cb - top < h / 5) { top = sTop; cb = sBot; }
        }

        // pezzi fermi dentro l'area che scorre (pulsanti flottanti)
        boolean[] raw = new boolean[h * BINS];
        mask = new boolean[h * BINS];
        badRow = new boolean[h];
        int minTex = Math.max(2, (int) Math.ceil(moved * 0.3f));
        for (int r = top; r < cb; r++)
            for (int b = 0; b < BINS; b++) {
                int k = r * BINS + b;
                if (texCnt[k] >= minTex && stCnt[k] >= 0.6f * texCnt[k]) raw[k] = true;
            }
        // pulizia: un elemento vero occupa piu' righe vicine
        int DY = 40, DB = 2;
        for (int r = top; r < cb; r++)
            for (int b = 0; b < BINS; b++) {
                if (!raw[r * BINS + b]) continue;
                int near = 0;
                for (int y = Math.max(top, r - 6); y < Math.min(cb, r + 7); y++) if (raw[y * BINS + b]) near++;
                if (near < 4) continue;
                for (int y = Math.max(top, r - DY); y < Math.min(cb, r + DY + 1); y++) {
                    badRow[y] = true;
                    for (int bb = Math.max(0, b - DB); bb <= Math.min(BINS - 1, b + DB); bb++) mask[y * BINS + bb] = true;
                }
            }

        // ------------------------------------------------ 2. spostamenti
        offsets = new int[n];
        long[] Y = new long[n];
        boolean[] skip = new boolean[n];
        prev = null; int prevIdx = -1;
        for (int i = 0; i < n; i++) {
            if (p != null) p.on("Allineo " + (i + 1) + "/" + n);
            FrameFeat f = src.feat(i);
            if (prev == null) { prev = f; prevIdx = 0; continue; }
            int hint = src.hint(i);
            int d = findOffset(prev, f, hint);
            if (d == 0) { skip[i] = true; continue; }          // non si e' mosso nulla
            if (d < 0) {
                if (hint > 0 && hint < cb - top) { d = hint; warnings++; }
                else { skip[i] = true; warnings++; continue; }   // non agganciabile: la si scarta
            }
            offsets[i] = d;
            Y[i] = Y[prevIdx] + d;
            prev = f; prevIdx = i;
        }

        // elenco catture usate
        int m = 0;
        int[] idx = new int[n];
        for (int i = 0; i < n; i++) if (!skip[i]) idx[m++] = i;
        used = m;

        // ------------------------------------------------ 3. cuciture
        // per la cattura idx[j] la fascia usata e' [start[j], end[j]) in righe schermo
        int[] start = new int[m], end = new int[m];
        start[0] = top;
        for (int j = 1; j < m; j++) {
            int a = idx[j - 1], b = idx[j];
            int d = (int) (Y[b] - Y[a]);
            int sA = start[j - 1];
            int lo = Math.max(sA + 1, top + d);        // la cucitura deve stare nella zona in comune
            int hi = cb;
            // la fascia di A non deve toccare righe con elementi fermi
            int firstBad = cb;
            for (int r = sA; r < cb; r++) if (badRow[r]) { firstBad = r; break; }
            int hiOk = Math.min(hi, firstBad);
            boolean strict = lo <= hiOk;
            int h2 = strict ? hiOk : hi;
            float target = (lo + h2) / 2f;
            int best = -1; float bestC = Float.MAX_VALUE;
            for (int rA = lo; rA <= h2; rA++) {
                int rB = rA - d;
                if (rB < top || rB >= cb) continue;
                if (strict && badRow[rB]) continue;
                float c = (rA < h ? energy[a][rA] : 0) + (rB < h ? energy[b][rB] : 0)
                        + (rA - 1 >= 0 ? energy[a][rA - 1] : 0) * 0.5f
                        + 0.003f * Math.abs(rA - target);
                if (c < bestC) { bestC = c; best = rA; }
            }
            if (best < 0) { best = Math.max(lo, Math.min(h2, (int) target)); warnings++; }
            end[j - 1] = best;
            start[j] = best - d;
        }
        end[m - 1] = cb;
        seams = new int[n];
        for (int j = 0; j < m; j++) seams[idx[j]] = start[j];

        // ------------------------------------------------ 4. emissione
        for (int j = 0; j < m; j++) {
            if (p != null) p.on("Unisco " + (j + 1) + "/" + m);
            int[] px = src.pixels(idx[j]);
            if (j == 0 && includeHeader && top > sTop) sink.append(px, w, sTop, top);
            if (end[j] > start[j]) sink.append(px, w, start[j], end[j]);
            if (j == m - 1 && includeFooter && cb < sBot) sink.append(px, w, cb, sBot);
        }
    }

    // ---------------------------------------------------------------- offset
    private float rowDiffMasked(FrameFeat c, int rc, FrameFeat p, int rp) {
        int ic = rc * BINS, ip = rp * BINS, s = 0, n = 0;
        for (int k = 0; k < BINS; k++) {
            if (mask[ic + k] || mask[ip + k]) continue;
            s += Math.abs(c.bins[ic + k] - p.bins[ip + k]); n++;
        }
        if (n < BINS / 3) return Float.NaN;
        return (float) s / (n * SCALE);
    }

    private float score(FrameFeat p, FrameFeat c, int d, int step, float cutoff) {
        float sum = 0; int n = 0;
        for (int r = top; r + d < cb; r += step) {
            if (c.blank[r] && p.blank[r + d]) continue;
            float v = rowDiffMasked(c, r, p, r + d);
            if (Float.isNaN(v)) continue;
            sum += Math.min(6f, v); n++;
            if (n > 24 && sum / n > cutoff) return sum / n;
        }
        if (n < 6) return Float.NaN;
        return sum / n;
    }

    private float goodFrac(FrameFeat p, FrameFeat c, int d) {
        int n = 0, g = 0;
        for (int r = top; r + d < cb; r++) {
            if (c.blank[r] && p.blank[r + d]) continue;
            float v = rowDiffMasked(c, r, p, r + d);
            if (Float.isNaN(v)) continue;
            n++;
            if (v < 1.5f) g++;
        }
        return n == 0 ? 0 : (float) g / n;
    }

    /** Ferma se almeno il 90% delle righe non vuote coincide (ignorando gli elementi fermi). */
    private boolean sameArea(FrameFeat p, FrameFeat c) {
        int n = 0, same = 0;
        for (int r = top; r < cb; r++) {
            if (p.blank[r] && c.blank[r]) continue;
            float v = rowDiffMasked(c, r, p, r);
            if (Float.isNaN(v)) continue;
            n++;
            if (v < SAME_T) same++;
        }
        return n == 0 || same >= 0.9f * n;
    }

    private int findOffset(FrameFeat p, FrameFeat c, int expected) {
        if (sameArea(p, c)) return 0;
        int L = cb - top;
        int maxD = L - Math.max(40, L / 10);
        if (maxD < 1) return -1;
        if (expected > 0) {
            int tol = Math.max(60, L / 4);
            int d = search(p, c, Math.max(1, expected - tol), Math.min(maxD, expected + tol), expected);
            if (d > 0) return d;
        }
        return search(p, c, 1, maxD, expected);
    }

    private int search(FrameFeat p, FrameFeat c, int lo, int hi, int expected) {
        if (hi < lo) return -1;
        float[] sc = new float[hi - lo + 1];
        float best = Float.MAX_VALUE;
        for (int d = lo; d <= hi; d++) {
            float s = score(p, c, d, 3, Math.min(best * 2.5f + 1f, 40f));
            sc[d - lo] = s;
            if (!Float.isNaN(s) && s < best) best = s;
        }
        if (best == Float.MAX_VALUE) return -1;
        float lim = best * 1.6f + 0.8f, fineBest = Float.MAX_VALUE;
        float[] fine = new float[hi - lo + 1];
        java.util.Arrays.fill(fine, Float.NaN);
        int bestD = -1;
        for (int d = lo; d <= hi; d++) {
            float s = sc[d - lo];
            if (Float.isNaN(s) || s > lim) continue;
            float f = score(p, c, d, 1, Float.MAX_VALUE);
            fine[d - lo] = f;
            if (!Float.isNaN(f) && f < fineBest) { fineBest = f; bestD = d; }
        }
        if (bestD < 0 || fineBest > MATCH_T || goodFrac(p, c, bestD) < 0.5f) return -1;
        float tolS = fineBest * 1.15f + 0.25f;
        int chosen = bestD, bestDist = Integer.MAX_VALUE;
        for (int d = lo; d <= hi; d++) {
            float f = fine[d - lo];
            if (Float.isNaN(f) || f > tolS) continue;
            int dist = expected > 0 ? Math.abs(d - expected) : Math.abs(d - bestD);
            if (dist < bestDist) { bestDist = dist; chosen = d; }
        }
        return chosen;
    }
}
