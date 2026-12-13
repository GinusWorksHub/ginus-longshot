package it.ginusworks.longshot.core;

/**
 * Modalita' Speed: durante un trascinamento continuo arrivano molte foto;
 * qui si decide quali tenere (circa ogni keepStep px, sempre con una parte
 * in comune con la precedente) e quando la pagina e' davvero finita.
 *
 * Fine pagina = 2 trascinamenti di fila in cui la pagina NON si e' mossa per niente
 * (ne' durante, ne' dopo). Prima (1.3) si guardava solo la foto dopo il
 * trascinamento: se l'ultima tenuta era gia' quella finale risultava "ferma"
 * e la cattura si chiudeva troppo presto.
 *
 * T = tipo della foto (pixel nell'app, altro nei test).
 */
public final class FastSelector<T> {

    public interface Keeper<T> { void keep(T shot, int d); }

    private final Stitcher probe;
    private final Keeper<T> keeper;
    private int keepStep;
    private T cand; private Stitcher.Frame candFr; private int candD;
    private boolean movedThisDrag;
    private int noMoveDrags, fails;
    public String endReason = "";

    public FastSelector(Stitcher probe, int keepStep, Keeper<T> keeper) {
        this.probe = probe; this.keepStep = keepStep; this.keeper = keeper;
    }

    public void setKeepStep(int k) { keepStep = k; }

    public void beginDrag() { movedThisDrag = false; }

    private void commit(T shot, Stitcher.Frame fr, int d) {
        probe.add(fr, d, true);
        keeper.keep(shot, d);
        cand = null; candFr = null;
    }

    /** Foto presa durante il trascinamento. */
    public void onFrame(T shot, Stitcher.Frame fr) {
        int d = probe.measure(fr, -1);
        if (d > 0) movedThisDrag = true; // -1 non conta: puo' essere solo l'effetto bagliore di fine pagina
        if (d >= keepStep) {
            commit(shot, fr, d);
        } else if (d > 0) {
            cand = shot; candFr = fr; candD = d;
        } else if (d == -1 && cand != null) {
            // troppo avanti rispetto all'ultima tenuta: si tiene il candidato intermedio
            commit(cand, candFr, candD);
            int d2 = probe.measure(fr, -1);
            if (d2 >= keepStep) commit(shot, fr, d2);
            else if (d2 > 0) { cand = shot; candFr = fr; candD = d2; }
        }
    }

    /** Foto a trascinamento finito (pagina ferma). @return true se la cattura va chiusa */
    public boolean afterDrag(T shot, Stitcher.Frame fr) {
        int d = probe.measure(fr, -1);
        if (d == -1 && cand != null) {
            commit(cand, candFr, candD);
            d = probe.measure(fr, -1);
        }
        if (d > 0) { commit(shot, fr, d); movedThisDrag = true; fails = 0; }
        else if (d == -1) fails++;
        if (movedThisDrag) { noMoveDrags = 0; return false; }
        if (++noMoveDrags >= 2) { endReason = fails > 0 ? "Pagina non agganciabile" : "Fine pagina"; return true; }
        return false;
    }
}
