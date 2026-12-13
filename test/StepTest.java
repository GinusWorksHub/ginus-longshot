import it.ginusworks.longshot.core.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/** Passi dal 25 all'80% dell'area che scorre, con il ↓ fermo sopra il testo e suggerimento impreciso. */
public class StepTest {
    public static void main(String[] a) throws Exception {
        BufferedImage src = javax.imageio.ImageIO.read(new File(a[0]));
        BufferedImage page = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        page.getGraphics().drawImage(src, 0, 0, null);
        int L = ComposerTest.VIEW_H, W = ComposerTest.W, H = ComposerTest.H;
        boolean all = true;
        for (int pct : new int[]{25, 45, 65, 75, 80}) {
            ComposerTest.Src s = new ComposerTest.Src(page); Random r = new Random(pct);
            int step = L * pct / 100, y = 0;
            s.ys.add(0); s.hints.add(-1);
            while (y < s.maxS) { y = Math.min(s.maxS, y + step - 15 + r.nextInt(30)); s.ys.add(y); s.hints.add(step); }
            StitchTest.Collect c = new StitchTest.Collect();
            Composer cp = new Composer(W, H, 72, 126, false, false);
            cp.run(s, c, null);
            int bad = ComposerTest.check(c, page, cp, "passo" + pct);
            all &= bad == 0;
        }
        // sonda (larghezza 1/3) con passo 80%: deve agganciare sempre
        Stitcher st = new Stitcher(W / 3, H, 72, 126, false, new Stitcher.Sink() { public void append(int[] p, int w, int r0, int r1) { } });
        int y = 0, maxS = page.getHeight() - L, fails = 0, ok = 0, maxErr = 0, prevY = 0, step = L * 80 / 100;
        st.add(Stitcher.frame(ProbeTest.down(ComposerTest.screen(page, 0, true), W, H, 3), W / 3, H), -1, false);
        Random r = new Random(1);
        while (y < maxS) {
            y = Math.min(maxS, y + step - 15 + r.nextInt(30));
            int warn = st.getWarnings();
            int res = st.add(Stitcher.frame(ProbeTest.down(ComposerTest.screen(page, y, y < maxS), W, H, 3), W / 3, H), step, true);
            if (st.getWarnings() > warn) fails++; else if (res == Stitcher.OK) { ok++; maxErr = Math.max(maxErr, Math.abs(st.getLastD() - (y - prevY))); }
            prevY = y;
        }
        System.out.println("sonda passo 80%: ok=" + ok + " forzate=" + fails + " errore max=" + maxErr);
        all &= fails == 0 && maxErr <= 3; // il suggerimento puo' sbagliare di poco: lo rifinisce il Composer
        System.out.println(all ? "PASSI OK" : "PASSI PROBLEMI");
    }
}
