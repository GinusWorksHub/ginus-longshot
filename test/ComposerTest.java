import it.ginusworks.longshot.core.*;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Test con la chat reale dell'utente (ricostruita dal suo PDF): catture simulate con
 * intestazione e box "scrivi" fissi + pulsante rotondo ↓ fermo in mezzo al testo.
 * Uso: java ComposerTest pagina.png
 */
public class ComposerTest {
    static final int W = 1080, H = 2400, SB = 72, NB = 126, HEADER = 170, FOOTER = 250;
    static final int VIEW_TOP = SB + HEADER, VIEW_H = H - SB - NB - HEADER - FOOTER;

    static int[] screen(BufferedImage page, int y, boolean button) {
        BufferedImage s = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = s.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(page.getSubimage(0, y, W, VIEW_H), 0, VIEW_TOP, null);
        g.setColor(Color.BLACK); g.fillRect(0, 0, W, SB);
        g.setColor(new Color(33, 33, 33)); g.fillRect(0, SB, W, HEADER);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 46)); g.drawString("≡   Chat   ✎", 40, SB + 105);
        int fy = H - NB - FOOTER;
        g.setColor(new Color(33, 33, 33)); g.fillRect(0, fy, W, FOOTER);
        g.setColor(new Color(60, 60, 60)); g.fillRoundRect(30, fy + 40, W - 60, 170, 60, 60);
        g.setColor(Color.GRAY); g.setFont(new Font("SansSerif", Font.PLAIN, 38)); g.drawString("Chiedi qualcosa", 80, fy + 140);
        if (button) { // pulsante ↓ fermo sopra il testo
            int cx = W / 2, cy = fy - 120, r = 52;
            g.setColor(new Color(48, 48, 48)); g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
            g.setColor(new Color(90, 90, 90)); g.setStroke(new BasicStroke(3)); g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
            g.setColor(new Color(220, 220, 220)); g.setStroke(new BasicStroke(6));
            g.drawLine(cx, cy - 22, cx, cy + 22); g.drawLine(cx - 16, cy + 6, cx, cy + 22); g.drawLine(cx + 16, cy + 6, cx, cy + 22);
        }
        g.setColor(Color.BLACK); g.fillRect(0, H - NB, W, NB);
        g.dispose();
        return s.getRGB(0, 0, W, H, null, 0, W);
    }

    static class Src implements Composer.Source {
        final BufferedImage page; final java.util.List<Integer> ys = new ArrayList<>(); final java.util.List<Integer> hints = new ArrayList<>();
        final int maxS;
        Src(BufferedImage p) { page = p; maxS = p.getHeight() - VIEW_H; }
        public int count() { return ys.size(); }
        public FrameFeat feat(int i) { return FrameFeat.compute(pixels(i), W, H); }
        public int[] pixels(int i) { return screen(page, ys.get(i), ys.get(i) < maxS); } // a fine chat il ↓ sparisce
        public int hint(int i) { return hints.get(i); }
    }

    static int check(StitchTest.Collect c, BufferedImage page, Composer cp, String name) throws Exception {
        int p0 = cp.top - VIEW_TOP;
        int n = Math.min(c.rows, page.getHeight() - p0);
        int bad = 0, first = -1;
        int[] row = new int[W];
        for (int y = 0; y < n; y++) {
            page.getRGB(0, y + p0, W, 1, row, 0, W);
            for (int x = 0; x < W; x += 2) if ((c.buf[y * W + x] & 0xFFFFFF) != (row[x] & 0xFFFFFF)) { bad++; if (first < 0) first = y; break; }
        }
        System.out.println(name + ": catture usate=" + cp.used + " top=" + cp.top + " cb=" + cp.cb + " righe=" + c.rows
                + " attese=" + (page.getHeight() - p0) + " diverse=" + bad + (first >= 0 ? " (prima a " + first + ")" : "")
                + " avvisi=" + cp.warnings);
        int badRows = 0, f0 = -1, f1 = -1; for (int i = 0; i < cp.badRow.length; i++) if (cp.badRow[i]) { badRows++; if (f0 < 0) f0 = i; f1 = i; }
        System.out.println("  righe con elementi fermi: " + badRows + " (da " + f0 + " a " + f1 + ", pulsante a " + (H - NB - FOOTER - 172) + ".." + (H - NB - FOOTER - 68) + ")");
        BufferedImage out = new BufferedImage(W, c.rows, BufferedImage.TYPE_INT_RGB);
        out.setRGB(0, 0, W, c.rows, c.buf, 0, W);
        javax.imageio.ImageIO.write(out, "png", new File("/tmp/comp_" + name + ".png"));
        return bad + Math.abs(c.rows - (page.getHeight() - p0));
    }

    public static void main(String[] a) throws Exception {
        BufferedImage page = javax.imageio.ImageIO.read(new File(a[0]));
        BufferedImage rgb = new BufferedImage(page.getWidth(), page.getHeight(), BufferedImage.TYPE_INT_RGB);
        rgb.getGraphics().drawImage(page, 0, 0, null);
        page = rgb;
        int total = 0;
        // AUTO: passo reale variabile, suggerimento fisso (come sul telefono)
        {
            Src s = new Src(page); Random r = new Random(1);
            int y = 0;
            s.ys.add(0); s.hints.add(-1);
            while (y < s.maxS) { y = Math.min(s.maxS, y + 900 + r.nextInt(80)); s.ys.add(y); s.hints.add(936); }
            StitchTest.Collect c = new StitchTest.Collect();
            Composer cp = new Composer(W, H, SB, NB, false, false);
            long t0 = System.currentTimeMillis();
            cp.run(s, c, null);
            System.out.println("tempo " + (System.currentTimeMillis() - t0) + " ms per " + s.count() + " catture");
            total += check(c, page, cp, "auto");
        }
        // MANUALE: passi casuali, nessun suggerimento
        {
            Src s = new Src(page); Random r = new Random(5);
            int y = 0;
            s.ys.add(0); s.hints.add(-1);
            while (y < s.maxS) { y = Math.min(s.maxS, y + 250 + r.nextInt(1000)); s.ys.add(y); s.hints.add(-1); }
            StitchTest.Collect c = new StitchTest.Collect();
            Composer cp = new Composer(W, H, SB, NB, false, false);
            cp.run(s, c, null);
            total += check(c, page, cp, "manuale");
        }
        System.out.println(total == 0 ? "COMPOSER OK" : "COMPOSER PROBLEMI");
    }
}
