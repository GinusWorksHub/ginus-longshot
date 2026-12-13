package it.ginusworks.longshot.core;

import java.util.ArrayList;
import java.util.List;

/** Sceglie dove tagliare le pagine: preferisce righe "vuote" per non spezzare il testo. */
public final class CutPlanner {

    /**
     * @param energy  texture per riga dell'immagine complessiva (0 = riga uniforme)
     * @param a       prima riga utile (dopo il ritaglio)
     * @param b       riga finale esclusa
     * @param pageH   altezza massima di una pagina in px
     * @param search  frazione di pagina in cui cercare un taglio pulito (es. 0.15)
     * @return elenco {r0, r1}
     */
    public static int[][] plan(float[] energy, int a, int b, int pageH, float search) {
        List<int[]> pages = new ArrayList<>();
        int start = a;
        int win = Math.max(1, (int) (pageH * search));
        while (b - start > pageH) {
            int target = start + pageH;
            int best = target; float bestE = Float.MAX_VALUE;
            for (int r = target; r > target - win && r > start + pageH / 2; r--) {
                float e = r < energy.length ? energy[r] : 0;
                // si cerca una fascia di 3 righe tranquille
                float e2 = e + (r - 1 >= 0 && r - 1 < energy.length ? energy[r - 1] : 0)
                        + (r + 1 < energy.length ? energy[r + 1] : 0);
                if (e2 < bestE - 0.01f) { bestE = e2; best = r; }
                if (e2 == 0) break;
            }
            pages.add(new int[]{start, best});
            start = best;
        }
        if (b > start) pages.add(new int[]{start, b});
        return pages.toArray(new int[0][]);
    }

    /** Divide in parti di altezza <= maxH, quasi uguali, con tagli puliti. */
    public static int[][] split(float[] energy, int a, int b, int maxH) {
        int total = b - a;
        if (total <= maxH) return new int[][]{{a, b}};
        int parts = (total + maxH - 1) / maxH;
        int target = (total + parts - 1) / parts;
        return plan(energy, a, b, Math.min(maxH, target + target / 20), 0.08f);
    }
}
