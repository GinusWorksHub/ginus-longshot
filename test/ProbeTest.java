import it.ginusworks.longshot.core.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/** La "sonda" usata durante la cattura (larghezza 1/3, righe tutte): deve agganciare e dare un buon suggerimento. */
public class ProbeTest {
    static int[] down(int[] px, int W, int H, int PS) {
        int w = W / PS; int[] o = new int[w * H];
        for (int y = 0; y < H; y++) for (int x = 0; x < w; x++) {
            int r = 0, g = 0, b = 0;
            for (int i = 0; i < PS; i++) { int c = px[y * W + x * PS + i]; r += (c >> 16) & 255; g += (c >> 8) & 255; b += c & 255; }
            o[y * w + x] = 0xFF000000 | ((r / PS) << 16) | ((g / PS) << 8) | (b / PS);
        }
        return o;
    }
    public static void main(String[] a) throws Exception {
        BufferedImage src = javax.imageio.ImageIO.read(new File(a[0]));
        BufferedImage page = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        page.getGraphics().drawImage(src, 0, 0, null);
        int W = ComposerTest.W, H = ComposerTest.H, PS = 3, maxS = page.getHeight() - ComposerTest.VIEW_H;
        Stitcher st = new Stitcher(W / PS, H, 72, 126, false, new Stitcher.Sink() { public void append(int[] p, int w, int r0, int r1) { } });
        Random r = new Random(3);
        int y = 0, prevY = 0, fails = 0, okN = 0, maxErr = 0;
        long t0 = System.currentTimeMillis();
        st.add(Stitcher.frame(down(ComposerTest.screen(page, 0, true), W, H, PS), W / PS, H), -1, false);
        while (y < maxS) {
            y = Math.min(maxS, y + 250 + r.nextInt(1000));
            int res = st.add(Stitcher.frame(down(ComposerTest.screen(page, y, y < maxS), W, H, PS), W / PS, H), -1, false);
            if (res == Stitcher.FAIL) { fails++; System.out.println("  fallita passo=" + (y - prevY)); y = prevY; continue; }
            if (res == Stitcher.OK) { okN++; maxErr = Math.max(maxErr, Math.abs(st.getLastD() - (y - prevY))); }
            prevY = y;
        }
        System.out.println("sonda: ok=" + okN + " fallite=" + fails + " errore max suggerimento=" + maxErr + " px, tempo medio " + (System.currentTimeMillis() - t0) / (okN + fails + 1) + " ms");
    }
}
