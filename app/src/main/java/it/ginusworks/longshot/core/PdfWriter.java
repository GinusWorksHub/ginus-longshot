package it.ginusworks.longshot.core;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PDF minimale scritto a mano: ogni striscia e' un'immagine JPEG (DCTDecode)
 * e ogni pagina mostra la porzione di righe che le compete. Le strisce sono
 * condivise fra le pagine, quindi il file resta compatto.
 * Pagine piu' alte di 14400 pt (limite di Acrobat) usano /UserUnit.
 */
public final class PdfWriter {

    public interface StripJpeg { byte[] jpeg(int index) throws IOException; }

    private static final class Counter extends OutputStream {
        final OutputStream o; long n;
        Counter(OutputStream o) { this.o = o; }
        @Override public void write(int b) throws IOException { o.write(b); n++; }
        @Override public void write(byte[] b, int off, int len) throws IOException { o.write(b, off, len); n += len; }
        @Override public void flush() throws IOException { o.flush(); }
    }

    private static String f(double v) {
        String s = String.format(Locale.US, "%.4f", v);
        if (s.indexOf('.') >= 0) { s = s.replaceAll("0+$", ""); if (s.endsWith(".")) s = s.substring(0, s.length() - 1); }
        return s;
    }

    /**
     * @param imgW         larghezza in px delle strisce
     * @param stripHeights altezza in px di ogni striscia (in ordine)
     * @param pages        per ogni pagina {riga0, riga1} nell'immagine complessiva
     * @param pageWidthPt  larghezza pagina in punti (595 = A4)
     */
    public static void write(OutputStream os, int imgW, int[] stripHeights, StripJpeg src,
                             int[][] pages, double pageWidthPt, String title) throws IOException {
        Counter out = new Counter(os);
        int S = stripHeights.length, P = pages.length;
        long[] off = new long[3 + S + 2 * P];
        int imgBase = 3, pageBase = 3 + S;          // pagina i: oggetto pageBase+2i, contenuto +1
        int objCount = 2 + S + 2 * P + 1;            // +1 info

        put(out, "%PDF-1.6\n%âãÏÓ\n");

        off[1] = out.n;
        put(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        off[2] = out.n;
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < P; i++) kids.append(pageBase + 2 * i).append(" 0 R ");
        put(out, "2 0 obj\n<< /Type /Pages /Count " + P + " /Kids [ " + kids + "] >>\nendobj\n");

        long[] stripStart = new long[S + 1];
        for (int k = 0; k < S; k++) stripStart[k + 1] = stripStart[k] + stripHeights[k];

        for (int k = 0; k < S; k++) {
            byte[] j = src.jpeg(k);
            off[imgBase + k] = out.n;
            put(out, (imgBase + k) + " 0 obj\n<< /Type /XObject /Subtype /Image /Width " + imgW
                    + " /Height " + stripHeights[k] + " /ColorSpace /DeviceRGB /BitsPerComponent 8"
                    + " /Filter /DCTDecode /Length " + j.length + " >>\nstream\n");
            out.write(j);
            put(out, "\nendstream\nendobj\n");
        }

        double s = pageWidthPt / imgW;
        for (int i = 0; i < P; i++) {
            long r0 = pages[i][0], r1 = pages[i][1];
            double hPt = (r1 - r0) * s;
            double u = 1.0;
            if (hPt > 14400) u = Math.ceil(hPt / 14400.0 * 100.0) / 100.0;
            double sc = s / u;
            StringBuilder cs = new StringBuilder();
            List<String> used = new ArrayList<>();
            for (int k = 0; k < S; k++) {
                long k0 = stripStart[k], k1 = stripStart[k + 1];
                if (k1 <= r0 || k0 >= r1) continue;
                double y = (r1 - k1) * sc;
                cs.append("q ").append(f(imgW * sc)).append(" 0 0 ").append(f((k1 - k0) * sc))
                        .append(" 0 ").append(f(y)).append(" cm /Im").append(k).append(" Do Q\n");
                used.add("/Im" + k + " " + (imgBase + k) + " 0 R");
            }
            byte[] content = cs.toString().getBytes(StandardCharsets.US_ASCII);
            off[pageBase + 2 * i] = out.n;
            StringBuilder xo = new StringBuilder();
            for (String x : used) xo.append(x).append(' ');
            put(out, (pageBase + 2 * i) + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "
                    + f(imgW * sc) + " " + f((r1 - r0) * sc) + "]"
                    + (u != 1.0 ? " /UserUnit " + f(u) : "")
                    + " /Resources << /XObject << " + xo + ">> >> /Contents " + (pageBase + 2 * i + 1)
                    + " 0 R >>\nendobj\n");
            off[pageBase + 2 * i + 1] = out.n;
            put(out, (pageBase + 2 * i + 1) + " 0 obj\n<< /Length " + content.length + " >>\nstream\n");
            out.write(content);
            put(out, "\nendstream\nendobj\n");
        }

        int infoObj = objCount;
        long infoOff = out.n;
        put(out, infoObj + " 0 obj\n<< /Producer (Ginus LongShot - GinusWorks) /Title (" + esc(title) + ") >>\nendobj\n");

        long xref = out.n;
        StringBuilder x = new StringBuilder();
        x.append("xref\n0 ").append(objCount + 1).append("\n0000000000 65535 f \n");
        for (int i = 1; i < objCount; i++) x.append(String.format(Locale.US, "%010d 00000 n \n", off[i]));
        x.append(String.format(Locale.US, "%010d 00000 n \n", infoOff));
        x.append("trailer\n<< /Size ").append(objCount + 1).append(" /Root 1 0 R /Info ")
                .append(infoObj).append(" 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        put(out, x.toString());
        out.flush();
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') b.append('\\').append(c);
            else if (c >= 32 && c < 127) b.append(c);
            else b.append('_');
        }
        return b.toString();
    }

    private static void put(OutputStream o, String s) throws IOException {
        o.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }
}
