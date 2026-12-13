import it.ginusworks.longshot.core.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Scenario Chrome: la barra dell'indirizzo sparisce al primo scroll. */
public class ChromeTest {
    static final int W = StitchTest.W, H = StitchTest.H, SB = 72, NB = 126, URL = 150;
    static int[] screen(BufferedImage page, int y, boolean url) {
        BufferedImage s = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = s.createGraphics();
        int top = SB + (url ? URL : 0), vh = H - NB - top;
        g.drawImage(page.getSubimage(0, y, W, vh), 0, top, null);
        g.setColor(Color.BLACK); g.fillRect(0, 0, W, SB);
        if (url) { g.setColor(new Color(240, 240, 240)); g.fillRect(0, SB, W, URL); g.setColor(Color.GRAY); g.fillRoundRect(30, SB + 30, W - 60, 90, 45, 45); }
        g.setColor(Color.BLACK); g.fillRect(0, H - NB, W, NB);
        g.dispose();
        return s.getRGB(0, 0, W, H, null, 0, W);
    }
    public static void main(String[] a) {
        BufferedImage page = StitchTest.makePage(12000, 99);
        StitchTest.Collect c = new StitchTest.Collect();
        Stitcher st = new Stitcher(W, H, SB, NB, true, c);
        int y = 0, exp = 940, noMove = 0, maxS = 12000 - (H - NB - SB);
        boolean first = true;
        for (int i = 0; i < 60; i++) {
            int r = st.add(Stitcher.frame(screen(page, y, first), W, H), first ? -1 : exp, true);
            first = false;
            if (r == Stitcher.NO_MOVE) { if (++noMove >= 2) break; } else noMove = 0;
            y = Math.min(maxS, y + exp + (i == 0 ? 0 : 0));
        }
        st.finish(false);
        System.out.println("frames=" + st.getFrames() + " top=" + st.getTop() + " cb=" + st.getContentBottom() + " avvisi=" + st.getWarnings());
        double bad = StitchTest.compare(c, page, URL, 12000);
        System.out.println(bad == 0 && c.rows == URL + 12000 ? "CHROME OK" : "CHROME PROBLEMI");
    }
}
