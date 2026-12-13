import it.ginusworks.longshot.core.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Random;

/** Test sul PC: pagina sintetica tipo chat IA, catture simulate, cucitura, JPG e PDF. */
public class StitchTest {

    static final int W = 1080, H = 2400, SB = 72, NB = 126, HEADER = 160, FOOTER = 220;

    static BufferedImage makePage(int pageH, long seed) {
        BufferedImage img = new BufferedImage(W, pageH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(250, 249, 245)); g.fillRect(0, 0, W, pageH);
        Random r = new Random(seed);
        String words = "lorem ipsum dolor sit amet consectetur adipiscing elit sed do eiusmod tempor incididunt ut labore et dolore magna aliqua cerignola ginusworks screenshot lungo pagina";
        String[] ws = words.split(" ");
        int y = 80;
        Font f = new Font("SansSerif", Font.PLAIN, 40);
        g.setFont(f);
        while (y < pageH - 60) {
            int kind = r.nextInt(10);
            if (kind == 0) { y += 90 + r.nextInt(200); continue; }           // spazio vuoto
            if (kind == 1) {                                                    // "codice"
                int bh = 200 + r.nextInt(300);
                g.setColor(new Color(40, 44, 52)); g.fillRoundRect(40, y, W - 80, bh, 20, 20);
                g.setColor(new Color(152, 195, 121));
                for (int yy = y + 50; yy < y + bh - 10; yy += 46) g.drawString(ws[r.nextInt(ws.length)] + "(" + r.nextInt(999) + ");", 70, yy);
                y += bh + 40; continue;
            }
            if (kind == 2) { // bolla utente
                g.setColor(new Color(230, 225, 214)); g.fillRoundRect(300, y, W - 340, 120, 30, 30);
                g.setColor(Color.DARK_GRAY); g.drawString("Domanda " + r.nextInt(10000), 340, y + 75);
                y += 160; continue;
            }
            StringBuilder sb = new StringBuilder();
            int n = 4 + r.nextInt(6);
            for (int i = 0; i < n; i++) sb.append(ws[r.nextInt(ws.length)]).append(' ');
            g.setColor(new Color(30, 30, 30)); g.drawString(sb.toString(), 50, y + 40);
            y += 58;
        }
        g.dispose();
        return img;
    }

    /** schermo = barra stato + header fisso + contenuto da scrollY + footer fisso + barra navigazione */
    static int[] screen(BufferedImage page, int scrollY) {
        BufferedImage s = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = s.createGraphics();
        int viewTop = SB + HEADER, viewH = H - SB - NB - HEADER - FOOTER;
        g.drawImage(page.getSubimage(0, scrollY, W, viewH), 0, viewTop, null);
        g.setColor(Color.BLACK); g.fillRect(0, 0, W, SB);
        g.setColor(Color.WHITE); g.setFont(new Font("SansSerif", Font.BOLD, 30)); g.drawString("06:31   WindTre", 30, 50);
        g.setColor(new Color(245, 244, 240)); g.fillRect(0, SB, W, HEADER);
        g.setColor(new Color(60, 60, 60)); g.setFont(new Font("SansSerif", Font.BOLD, 44)); g.drawString("Chat IA  - titolo", 60, SB + 100);
        g.setColor(new Color(220, 220, 215)); g.fillRect(0, SB + HEADER - 2, W, 2);
        int fy = H - NB - FOOTER;
        g.setColor(new Color(250, 249, 245)); g.fillRect(0, fy, W, FOOTER);
        g.setColor(new Color(200, 200, 195)); g.drawRoundRect(40, fy + 40, W - 80, 140, 40, 40);
        g.setColor(Color.GRAY); g.setFont(new Font("SansSerif", Font.PLAIN, 36)); g.drawString("Rispondi...", 80, fy + 120);
        g.setColor(Color.BLACK); g.fillRect(0, H - NB, W, NB);
        g.dispose();
        return s.getRGB(0, 0, W, H, null, 0, W);
    }

    static class Collect implements Stitcher.Sink {
        int[] buf = new int[W * 40000]; int rows;
        public void append(int[] px, int w, int r0, int r1) {
            System.arraycopy(px, r0 * w, buf, rows * w, (r1 - r0) * w); rows += r1 - r0;
        }
    }

    static double compare(Collect c, BufferedImage page, int skipTop, int expectH) { return compare(c,page,skipTop,expectH,0); }
    static double compare(Collect c, BufferedImage page, int skipTop, int expectH, int p0) {
        // la parte di contenuto dell'output (dopo l'header) deve coincidere con la pagina
        int n = Math.min(c.rows - skipTop, expectH - p0);
        long bad = 0;
        int[] row = new int[W];
        for (int y = 0; y < n; y++) {
            page.getRGB(0, y + p0, W, 1, row, 0, W);
            for (int x = 0; x < W; x += 3) if ((c.buf[(skipTop + y) * W + x] & 0xFFFFFF) != (row[x] & 0xFFFFFF)) { bad++; break; }
        }
        System.out.println("  righe output=" + c.rows + " attese~" + (skipTop + expectH) + " righe diverse=" + bad);
        return bad;
    }

    public static void main(String[] a) throws Exception {
        int viewH = H - SB - NB - HEADER - FOOTER;
        int pageH = 14000;
        BufferedImage page = makePage(pageH, 42);
        int maxScroll = pageH - viewH;
        boolean allOk = true;

        // ---- AUTO: passo noto (meno lo "slop") + fine pagina
        {
            Collect c = new Collect();
            Stitcher st = new Stitcher(W, H, SB, NB, true, c);
            int y = 0, step = 1000, expected = step - 24, guard = 0, noMove = 0;
            long t0 = System.currentTimeMillis();
            while (guard++ < 100) {
                int res = st.add(Stitcher.frame(screen(page, y), W, H), y == 0 ? -1 : expected, true);
                if (res == Stitcher.NO_MOVE) { if (++noMove >= 2) break; } else noMove = 0;
                if (res == Stitcher.FAIL) System.out.println("  FAIL a y=" + y);
                y = Math.min(maxScroll, y + expected);
            }
            st.finish(false);
            long t1 = System.currentTimeMillis();
            System.out.println("AUTO frames=" + st.getFrames() + " top=" + st.getTop() + " cb=" + st.getContentBottom() + " tempo=" + (t1 - t0) + "ms avvisi=" + st.getWarnings());
            int skip = HEADER; // header incluso in cima
            double bad = compare(c, page, skip, pageH);
            if (bad > 0 || Math.abs(c.rows - (skip + pageH)) > 2) allOk = false;
            writeOutputs(c, "auto");
        }
        // ---- MANUALE: passi casuali, nessun valore atteso
        {
            Collect c = new Collect();
            Stitcher st = new Stitcher(W, H, SB, NB, false, c);
            Random r = new Random(7);
            int y = 0; int fails = 0;
            while (true) {
                int res = st.add(Stitcher.frame(screen(page, y), W, H), -1, false);
                if (res == Stitcher.FAIL) fails++;
                if (y == maxScroll) break;
                y = Math.min(maxScroll, y + 150 + r.nextInt(1100));
            }
            st.finish(true);
            System.out.println("MANUALE frames=" + st.getFrames() + " fail=" + fails + " top=" + st.getTop() + " cb=" + st.getContentBottom());
            int p0 = st.getTop() - (SB + HEADER);
            double bad = compare(c, page, 0, pageH, p0);
            System.out.println("  (righe vuote iniziali saltate: " + p0 + ", footer in coda: " + (c.rows - (pageH - p0)) + ")");
            if (bad > 0 || fails > 0 || c.rows - (pageH - p0) != FOOTER) allOk = false;
        }
        System.out.println(allOk ? "TUTTO OK" : "PROBLEMI");
    }

    static void writeOutputs(Collect c, String name) throws Exception {
        // JPG in una parte sola
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream("/tmp/ls_" + name + ".jpg"))) {
            JpegEncoder e = new JpegEncoder(o, W, c.rows, 90);
            for (int y = 0; y < c.rows; y += 64) e.writeRows(c.buf, y * W, W, Math.min(64, c.rows - y));
            e.finish();
        }
        // riferimento PNG
        BufferedImage bi = new BufferedImage(W, c.rows, BufferedImage.TYPE_INT_RGB);
        bi.setRGB(0, 0, W, c.rows, c.buf, 0, W);
        javax.imageio.ImageIO.write(bi, "png", new File("/tmp/ls_" + name + ".png"));
        // energia per righe
        float[] en = new float[c.rows];
        for (int y = 0; y < c.rows; y++) { long e = 0; for (int x = 1; x < W; x++) e += Math.abs((c.buf[y * W + x] & 255) - (c.buf[y * W + x - 1] & 255)); en[y] = (float) e / W; }
        // strisce da 1500 righe
        final int sh = 1500; int S = (c.rows + sh - 1) / sh; int[] hs = new int[S];
        for (int i = 0; i < S; i++) hs[i] = Math.min(sh, c.rows - i * sh);
        PdfWriter.StripJpeg src = idx -> {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            JpegEncoder e = new JpegEncoder(b, W, hs[idx], 88);
            e.writeRows(c.buf, idx * sh * W, W, hs[idx]); e.finish();
            return b.toByteArray();
        };
        try (OutputStream o = new FileOutputStream("/tmp/ls_" + name + "_long.pdf")) {
            PdfWriter.write(o, W, hs, src, new int[][]{{0, c.rows}}, 595, "Test lungo");
        }
        int pageH = (int) Math.round(842.0 * W / 595.0);
        int[][] pages = CutPlanner.plan(en, 0, c.rows, pageH, 0.15f);
        try (OutputStream o = new FileOutputStream("/tmp/ls_" + name + "_a4.pdf")) {
            PdfWriter.write(o, W, hs, src, pages, 595, "Test A4");
        }
        System.out.println("  pagine A4=" + pages.length);
    }
}
