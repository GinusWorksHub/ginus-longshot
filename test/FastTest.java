import it.ginusworks.longshot.core.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Modalita' Speed con la logica VERA dell'app (FastSelector): trascinamenti continui a
 * varie velocita' (foto ogni 40..200 px), pannellino ■ fermo, ↓ che sparisce in fondo.
 * Deve arrivare a fine pagina (e non fermarsi prima) e cucire senza errori.
 */
public class FastTest {
    static final int W = ComposerTest.W, H = ComposerTest.H, PS = 3;
    static int[] shot(BufferedImage page, int y, int maxS) {
        int[] px = ComposerTest.screen(page, y, y < maxS);
        if (y == 0) return px; // la prima foto dell'app e' "pulita" (pannello nascosto)
        for (int yy = 330; yy < 420; yy++) for (int x = 900; x < 1060; x++) px[yy * W + x] = 0xFF0F1420;
        for (int yy = 355; yy < 395; yy++) for (int x = 960; x < 1000; x++) px[yy * W + x] = 0xFFFFFFFF;
        return px;
    }
    static Stitcher.Frame fr(BufferedImage page, int y, int maxS) { return Stitcher.frame(ProbeTest.down(shot(page, y, maxS), W, H, PS), W / PS, H); }

    public static void main(String[] a) throws Exception {
        BufferedImage src = javax.imageio.ImageIO.read(new File(a[0]));
        final BufferedImage page = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        page.getGraphics().drawImage(src, 0, 0, null);
        final int maxS = page.getHeight() - ComposerTest.VIEW_H;
        boolean all = true;
        // velocita' 1 (lentissima) .. 5: pixel percorsi fra una foto e l'altra
        int[][] speeds = {{40, 30}, {70, 40}, {110, 50}, {150, 60}, {200, 80}};
        for (int sp = 0; sp < speeds.length; sp++) {
            Stitcher probe = new Stitcher(W / PS, H, 72, 126, false, new Stitcher.Sink() { public void append(int[] p, int w, int r0, int r1) { } });
            final List<Integer> ys = new ArrayList<>(), hints = new ArrayList<>();
            FastSelector<Integer> sel = new FastSelector<>(probe, (int) (ComposerTest.VIEW_H * 0.35f), new FastSelector.Keeper<Integer>() {
                public void keep(Integer y, int d) { ys.add(y); hints.add(d); }
            });
            probe.add(fr(page, 0, maxS), -1, false); ys.add(0); hints.add(-1);
            Random r = new Random(sp);
            int y = 0, drags = 0, shots = 0;
            boolean end = false;
            while (!end && drags < 200) {
                drags++;
                sel.beginDrag();
                int dragEnd = Math.min(maxS, y + (int) (H * 0.70) - 24);   // trascinamento lungo
                while (y < dragEnd) { y = Math.min(dragEnd, y + speeds[sp][0] + r.nextInt(speeds[sp][1])); shots++; sel.onFrame(y, fr(page, y, maxS)); }
                // l'ultima foto del trascinamento coincide con la posizione finale (il caso del bug 1.3)
                end = sel.afterDrag(y, fr(page, y, maxS));
            }
            boolean reached = y == maxS;
            Composer.Source s = new Composer.Source() {
                public int count() { return ys.size(); }
                public FrameFeat feat(int i) { return FrameFeat.compute(pixels(i), W, H); }
                public int[] pixels(int i) { return shot(page, ys.get(i), maxS); }
                public int hint(int i) { return hints.get(i); }
            };
            StitchTest.Collect c = new StitchTest.Collect();
            Composer cp = new Composer(W, H, 72, 126, false, false);
            cp.run(s, c, null);
            System.out.println("velocità " + (sp + 1) + ": foto=" + shots + " tenute=" + ys.size() + " trascinamenti=" + drags
                    + " arrivata in fondo=" + (reached ? "SI" : "NO (" + y + "/" + maxS + ")") + " motivo=" + sel.endReason);
            int bad = ComposerTest.check(c, page, cp, "speed" + (sp + 1));
            all &= bad == 0 && reached;
        }
        System.out.println(all ? "SPEED OK" : "SPEED PROBLEMI");
    }
}
