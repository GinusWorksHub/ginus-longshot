package it.ginusworks.longshot.core;

/**
 * Cucitura di catture successive di uno schermo che scorre verso il basso.
 * Codice Java puro (niente android.*) cosi' si puo' testare sul PC.
 *
 * Idea: ogni riga dello schermo viene riassunta in BINS medie di luminosita'.
 * Tra la cattura precedente e la nuova si cerca lo spostamento d per cui
 * nuova[r] ~= precedente[r + d] nell'area che scorre (fra intestazione e barra
 * fissa in basso, rilevate automaticamente alla prima coppia).
 */
public final class Stitcher {

    /** Riceve le strisce di pixel da accodare all'immagine finale. */
    public interface Sink {
        /** px = frame ARGB w*h completo; si accodano le righe [r0, r1). */
        void append(int[] px, int w, int r0, int r1);
    }

    public static final int OK = 0, FIRST = 1, NO_MOVE = 2, FAIL = 3;

    private static final int BINS = 48;
    private static final int SCALE = 16;            // precisione dei bin (lum*16)
    private static final float SAME_T = 0.9f;       // riga identica (stessa posizione)
    private static final float MATCH_T = 4.5f;      // soglia di accettazione offset
    private static final float CAP = 6f;            // tetto per riga nel punteggio

    private final int w, h, sTop, sBot;
    private final boolean includeHeader;
    private final Sink sink;

    private Frame prev;
    private int top = -1, cb = -1;   // area che scorre [top, cb)
    private int footSolid = -1;      // prima riga "piena" della barra fissa in basso
    private long prevY, endY;        // coordinate nel contenuto
    private int frames, lastD;
    private int warnings;

    public Stitcher(int w, int h, int statusBarH, int navBarH, boolean includeHeader, Sink sink) {
        this.w = w; this.h = h;
        this.sTop = Math.max(0, Math.min(statusBarH, h / 4));
        this.sBot = h - Math.max(0, Math.min(navBarH, h / 4));
        this.includeHeader = includeHeader;
        this.sink = sink;
    }

    public int getTop() { return top; }
    public int getContentBottom() { return cb; }
    public int getLastD() { return lastD; }
    public int getFrames() { return frames; }
    public int getWarnings() { return warnings; }
    public long getHeightSoFar() { return endY; }
    public boolean hasOutput() { return top >= 0; }

    /** Frame con le caratteristiche per riga. */
    public static final class Frame {
        final int[] px; final int w, h;
        final int[] bins;     // h*BINS
        final float[] energy; // texture per riga
        final boolean[] blank;
        Frame(int[] px, int w, int h) {
            this.px = px; this.w = w; this.h = h;
            bins = new int[h * BINS];
            energy = new float[h];
            blank = new boolean[h];
            int[] binStart = new int[BINS + 1];
            for (int b = 0; b <= BINS; b++) binStart[b] = (int) ((long) b * w / BINS);
            for (int y = 0; y < h; y++) {
                int base = y * w;
                long e = 0; int prevL = -1;
                int mn = Integer.MAX_VALUE, mx = Integer.MIN_VALUE;
                for (int b = 0; b < BINS; b++) {
                    int s = 0, x0 = binStart[b], x1 = binStart[b + 1];
                    for (int x = x0; x < x1; x++) {
                        int c = px[base + x];
                        int l = (((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) >> 8;
                        s += l;
                        if (prevL >= 0) e += Math.abs(l - prevL);
                        prevL = l;
                    }
                    int n = Math.max(1, x1 - x0);
                    int v = s * SCALE / n;
                    bins[y * BINS + b] = v;
                    if (v < mn) mn = v; if (v > mx) mx = v;
                }
                energy[y] = (float) e / w;
                blank[y] = energy[y] < 0.35f && (mx - mn) < 2 * SCALE;
            }
        }
    }

    public static Frame frame(int[] px, int w, int h) { return new Frame(px, w, h); }

    /**
     * Aggiunge una cattura.
     * @param expectedD spostamento atteso in px (-1 se sconosciuto, es. modo manuale)
     * @param forceOnFail in modo automatico: se il confronto fallisce usa expectedD
     */
    public int add(Frame f, int expectedD, boolean forceOnFail) {
        if (f.w != w || f.h != h) return FAIL;
        if (prev == null) { prev = f; frames = 1; return FIRST; }

        boolean firstPair = top < 0;
        int t = top, b = cb;
        if (firstPair && sameArea(prev, f, sTop, sBot)) return NO_MOVE;
        if (firstPair) {
            int[] bb = detectBounds(prev, f);
            if (bb == null) return NO_MOVE;
            t = bb[0]; b = bb[1];
            if (b - t < h / 5) { t = sTop; b = sBot; bb[2] = sBot; }
            footSolid = bb[2];
        }

        if (sameArea(prev, f, t, b)) return NO_MOVE;

        int d = findOffset(prev, f, t, b, expectedD);
        if (d <= 0) {
            if (forceOnFail && expectedD > 0 && expectedD < (b - t)) { d = expectedD; warnings++; }
            else return FAIL;
        }

        if (firstPair) {
            top = t; cb = b;
            // la prima cattura si emette con il cb iniziale (prudente)
            // prima cattura: intestazione (facoltativa) + area che scorre
            int r0 = includeHeader ? sTop : top;
            sink.append(prev.px, w, r0, cb);
            prevY = 0; endY = cb - top;
        }
        long curY = prevY + d;
        if (footSolid > cb) { int nb = expandBottom(prev, f, d); if (nb > cb) cb = nb; }
        int r0 = (int) (top + (endY - curY));
        if (r0 < top) { r0 = top; warnings++; }
        if (r0 < cb) {
            sink.append(f.px, w, r0, cb);
            endY = curY + (cb - top);
        }
        prevY = curY; prev = f; frames++; lastD = d;
        return OK;
    }

    /**
     * Misura lo spostamento rispetto all'ultima cattura accettata SENZA accettare la nuova.
     * @return d > 0, 0 se ferma, -1 se non agganciabile, -2 se non c'e' ancora una cattura
     */
    public int measure(Frame f, int expectedD) {
        if (prev == null) return -2;
        if (f.w != w || f.h != h) return -1;
        int t = top, b = cb;
        if (t < 0) {
            if (sameArea(prev, f, sTop, sBot)) return 0;
            int[] bb = detectBounds(prev, f);
            if (bb == null) return 0;
            t = bb[0]; b = bb[1];
            if (b - t < h / 5) { t = sTop; b = sBot; }
        }
        if (sameArea(prev, f, t, b)) return 0;
        int d = findOffset(prev, f, t, b, expectedD);
        return d > 0 ? d : -1;
    }

    /** Chiude: eventualmente accoda la barra fissa in basso dell'ultima cattura. */
    public void finish(boolean includeFooter) {
        if (prev == null) return;
        if (top < 0) {
            // una sola cattura: la si salva intera (senza barre di sistema)
            sink.append(prev.px, w, sTop, sBot);
            top = sTop; cb = sBot; endY = sBot - sTop;
            return;
        }
        if (includeFooter && cb < sBot) sink.append(prev.px, w, cb, sBot);
    }

    // ---------------------------------------------------------------- interni

    private static float rowDiff(Frame a, int ra, Frame b, int rb) {
        int[] x = a.bins, y = b.bins; int ia = ra * BINS, ib = rb * BINS; int s = 0;
        for (int k = 0; k < BINS; k++) s += Math.abs(x[ia + k] - y[ib + k]);
        return (float) s / (BINS * SCALE);
    }

    private boolean rowSame(Frame a, Frame b, int r) {
        return rowDiff(a, r, b, r) < SAME_T && Math.abs(a.energy[r] - b.energy[r]) < 0.5f;
    }

    /**
     * Intestazione e barra in basso: righe identiche nella stessa posizione.
     * Le righe vuote ambigue restano "fisse" (prudenza); quelle in basso vengono
     * poi recuperate da expandBottom() appena si vede passare del contenuto.
     * @return {top, cb, primaRigaPienaDelFooter} oppure null se non si e' mosso nulla
     */
    private int[] detectBounds(Frame p, Frame c) {
        int range = sBot - sTop;
        int t = sTop;
        while (t < sBot && rowSame(p, c, t)) t++;
        if (t >= sBot) return null;
        if (t - sTop > range * 0.35f) t = sTop;

        int b = sBot;
        while (b > t && rowSame(p, c, b - 1)) b--;
        int solid = b;
        while (solid < sBot && p.blank[solid] && c.blank[solid]) solid++;
        if (sBot - b > range * 0.35f) { b = sBot; solid = sBot; }
        return new int[]{t, b, solid};
    }

    /**
     * Righe vuote sopra la barra fissa in basso: se una riga della cattura
     * precedente conteneva qualcosa che ora ritroviamo d righe piu' su, era
     * contenuto che scorre, quindi l'area utile si allarga fin li'.
     */
    private int expandBottom(Frame p, Frame c, int d) {
        int best = cb;
        for (int r = cb; r < footSolid; r++) {
            if (p.blank[r]) continue;
            int rr = r - d;
            if (rr < top) continue;
            if (rowSame(p, c, r)) continue;
            if (rowDiff(p, r, c, rr) < SAME_T && Math.abs(p.energy[r] - c.energy[rr]) < 0.5f) best = r + 1;
        }
        return best;
    }

    /**
     * Pagina "ferma": almeno il 90% delle righe non vuote e' identico.
     * Cosi' un pulsante che appare/sparisce (es. ↓ a fine chat) o un cursore
     * che lampeggia non vengono scambiati per uno scorrimento.
     */
    private boolean sameArea(Frame p, Frame c, int t, int b) {
        int n = 0, same = 0;
        for (int r = t; r < b; r++) {
            if (p.blank[r] && c.blank[r]) continue;
            n++;
            if (rowSame(p, c, r)) same++;
        }
        return n == 0 || same >= 0.9f * n;
    }

    /** Punteggio per lo spostamento d (piu' basso = meglio). NaN se non valutabile. */
    private float score(Frame p, Frame c, int t, int b, int d, int step, float cutoff) {
        float sum = 0; int n = 0, tex = 0;
        for (int r = t; r + d < b; r += step) {
            boolean ct = !c.blank[r], pt = !p.blank[r + d];
            if (!ct && !pt) continue;            // due righe vuote: non informano
            sum += Math.min(CAP, rowDiff(c, r, p, r + d)); // righe anomale (pulsanti, animazioni) pesano poco
            n++; tex++;
            if (n > 24 && sum / n > cutoff) return sum / n; // uscita anticipata
        }
        if (tex < 6) return Float.NaN;
        return sum / n;
    }

    /** Quota di righe (non vuote) che combaciano davvero con lo spostamento d. */
    private float goodFrac(Frame p, Frame c, int t, int b, int d) {
        int n = 0, g = 0;
        for (int r = t; r + d < b; r++) {
            if (c.blank[r] && p.blank[r + d]) continue;
            n++;
            if (rowDiff(c, r, p, r + d) < 1.5f) g++;
        }
        return n == 0 ? 0 : (float) g / n;
    }

    private int findOffset(Frame p, Frame c, int t, int b, int expected) {
        int n = b - t;
        int minOverlap = Math.max(40, n / 10);
        int maxD = n - minOverlap;
        if (maxD < 1) return -1;

        int lo = 1, hi = maxD;
        if (expected > 0) {
            int tol = Math.max(60, n / 4);
            lo = Math.max(1, expected - tol); hi = Math.min(maxD, expected + tol);
            int d = search(p, c, t, b, lo, hi, expected);
            if (d > 0) return d;
            lo = 1; hi = maxD;
        }
        return search(p, c, t, b, lo, hi, expected);
    }

    private int search(Frame p, Frame c, int t, int b, int lo, int hi, int expected) {
        if (hi < lo) return -1;
        // passata grossolana
        int coarseStep = 3;
        float[] sc = new float[hi - lo + 1];
        float best = Float.MAX_VALUE;
        for (int d = lo; d <= hi; d++) {
            float s = score(p, c, t, b, d, coarseStep, Math.min(best * 2.5f + 1f, 40f));
            sc[d - lo] = s;
            if (!Float.isNaN(s) && s < best) best = s;
        }
        if (best == Float.MAX_VALUE) return -1;
        // raffinamento dei candidati vicini al migliore
        float fineBest = Float.MAX_VALUE; int bestD = -1;
        float lim = best * 1.6f + 0.8f;
        float[] fine = new float[hi - lo + 1];
        java.util.Arrays.fill(fine, Float.NaN);
        for (int d = lo; d <= hi; d++) {
            float s = sc[d - lo];
            if (Float.isNaN(s) || s > lim) continue;
            float f = score(p, c, t, b, d, 1, Float.MAX_VALUE);
            fine[d - lo] = f;
            if (!Float.isNaN(f) && f < fineBest) { fineBest = f; bestD = d; }
        }
        if (bestD < 0 || fineBest > MATCH_T || goodFrac(p, c, t, b, bestD) < 0.5f) return -1;
        // ambiguita' (zone ripetitive): fra i quasi-pari si sceglie il piu' vicino all'atteso,
        // altrimenti il piu' piccolo (meglio ripetere che perdere contenuto)
        float tolS = fineBest * 1.15f + 0.25f;
        int chosen = bestD; int bestDist = Integer.MAX_VALUE;
        for (int d = lo; d <= hi; d++) {
            float f = fine[d - lo];
            if (Float.isNaN(f) || f > tolS) continue;
            int dist = expected > 0 ? Math.abs(d - expected) : d;
            if (dist < bestDist) { bestDist = dist; chosen = d; }
        }
        return chosen;
    }
}
