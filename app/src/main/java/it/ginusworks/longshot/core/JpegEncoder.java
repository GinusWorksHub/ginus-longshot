package it.ginusworks.longshot.core;

import java.io.IOException;
import java.io.OutputStream;

/**
 * Encoder JPEG baseline "a flusso": riceve le righe un po' alla volta, cosi'
 * si possono scrivere immagini altissime (fino a 65535 px) senza tenerle
 * tutte in memoria. Croma 4:4:4 (niente sottocampionamento: il testo resta nitido).
 * Java puro, testabile sul PC.
 */
public final class JpegEncoder {

    public static final int MAX_DIM = 65535;

    private static final int[] ZIGZAG = {
            0, 1, 5, 6, 14, 15, 27, 28, 2, 4, 7, 13, 16, 26, 29, 42,
            3, 8, 12, 17, 25, 30, 41, 43, 9, 11, 18, 24, 31, 40, 44, 53,
            10, 19, 23, 32, 39, 45, 52, 54, 20, 22, 33, 38, 46, 51, 55, 60,
            21, 34, 37, 47, 50, 56, 59, 61, 35, 36, 48, 49, 57, 58, 62, 63};

    private static final int[] YQT = {
            16, 11, 10, 16, 24, 40, 51, 61, 12, 12, 14, 19, 26, 58, 60, 55,
            14, 13, 16, 24, 40, 57, 69, 56, 14, 17, 22, 29, 51, 87, 80, 62,
            18, 22, 37, 56, 68, 109, 103, 77, 24, 35, 55, 64, 81, 104, 113, 92,
            49, 64, 78, 87, 103, 121, 120, 101, 72, 92, 95, 98, 112, 100, 103, 99};
    private static final int[] UVQT = {
            17, 18, 24, 47, 99, 99, 99, 99, 18, 21, 26, 66, 99, 99, 99, 99,
            24, 26, 56, 99, 99, 99, 99, 99, 47, 66, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99,
            99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99, 99};
    private static final double[] AASF = {1.0, 1.387039845, 1.306562965, 1.175875602,
            1.0, 0.785694958, 0.541196100, 0.275899379};

    private static final int[] DC_LUM_NR = {0, 0, 1, 5, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0};
    private static final int[] DC_LUM_VAL = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final int[] AC_LUM_NR = {0, 0, 2, 1, 3, 3, 2, 4, 3, 5, 5, 4, 4, 0, 0, 1, 0x7d};
    private static final int[] AC_LUM_VAL = {
            0x01, 0x02, 0x03, 0x00, 0x04, 0x11, 0x05, 0x12, 0x21, 0x31, 0x41, 0x06, 0x13, 0x51, 0x61, 0x07,
            0x22, 0x71, 0x14, 0x32, 0x81, 0x91, 0xa1, 0x08, 0x23, 0x42, 0xb1, 0xc1, 0x15, 0x52, 0xd1, 0xf0,
            0x24, 0x33, 0x62, 0x72, 0x82, 0x09, 0x0a, 0x16, 0x17, 0x18, 0x19, 0x1a, 0x25, 0x26, 0x27, 0x28,
            0x29, 0x2a, 0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3a, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49,
            0x4a, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5a, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68, 0x69,
            0x6a, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7a, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89,
            0x8a, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a, 0xa2, 0xa3, 0xa4, 0xa5, 0xa6, 0xa7,
            0xa8, 0xa9, 0xaa, 0xb2, 0xb3, 0xb4, 0xb5, 0xb6, 0xb7, 0xb8, 0xb9, 0xba, 0xc2, 0xc3, 0xc4, 0xc5,
            0xc6, 0xc7, 0xc8, 0xc9, 0xca, 0xd2, 0xd3, 0xd4, 0xd5, 0xd6, 0xd7, 0xd8, 0xd9, 0xda, 0xe1, 0xe2,
            0xe3, 0xe4, 0xe5, 0xe6, 0xe7, 0xe8, 0xe9, 0xea, 0xf1, 0xf2, 0xf3, 0xf4, 0xf5, 0xf6, 0xf7, 0xf8,
            0xf9, 0xfa};
    private static final int[] DC_CHR_NR = {0, 0, 3, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0};
    private static final int[] DC_CHR_VAL = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final int[] AC_CHR_NR = {0, 0, 2, 1, 2, 4, 4, 3, 4, 7, 5, 4, 4, 0, 1, 2, 0x77};
    private static final int[] AC_CHR_VAL = {
            0x00, 0x01, 0x02, 0x03, 0x11, 0x04, 0x05, 0x21, 0x31, 0x06, 0x12, 0x41, 0x51, 0x07, 0x61, 0x71,
            0x13, 0x22, 0x32, 0x81, 0x08, 0x14, 0x42, 0x91, 0xa1, 0xb1, 0xc1, 0x09, 0x23, 0x33, 0x52, 0xf0,
            0x15, 0x62, 0x72, 0xd1, 0x0a, 0x16, 0x24, 0x34, 0xe1, 0x25, 0xf1, 0x17, 0x18, 0x19, 0x1a, 0x26,
            0x27, 0x28, 0x29, 0x2a, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3a, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48,
            0x49, 0x4a, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5a, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68,
            0x69, 0x6a, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7a, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87,
            0x88, 0x89, 0x8a, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a, 0xa2, 0xa3, 0xa4, 0xa5,
            0xa6, 0xa7, 0xa8, 0xa9, 0xaa, 0xb2, 0xb3, 0xb4, 0xb5, 0xb6, 0xb7, 0xb8, 0xb9, 0xba, 0xc2, 0xc3,
            0xc4, 0xc5, 0xc6, 0xc7, 0xc8, 0xc9, 0xca, 0xd2, 0xd3, 0xd4, 0xd5, 0xd6, 0xd7, 0xd8, 0xd9, 0xda,
            0xe2, 0xe3, 0xe4, 0xe5, 0xe6, 0xe7, 0xe8, 0xe9, 0xea, 0xf2, 0xf3, 0xf4, 0xf5, 0xf6, 0xf7, 0xf8,
            0xf9, 0xfa};

    private final OutputStream out;
    private final int width, height;
    private final int[] yTable = new int[64], uvTable = new int[64];
    private final double[] fdtY = new double[64], fdtUV = new double[64];
    private final int[][] dcY, acY, dcUV, acUV; // [simbolo] -> {codice, lunghezza}
    private final int[] category = new int[65535];
    private final int[][] bitcode = new int[65535][];

    private final int[] band;      // 8 righe ARGB
    private int bandRows, rowsDone;
    private int dcYv, dcUv, dcVv;
    private int byteNew, bytePos = 7;
    private final byte[] obuf = new byte[1 << 16];
    private int opos;

    private final double[] yDU = new double[64], uDU = new double[64], vDU = new double[64];
    private final int[] du = new int[64];

    public JpegEncoder(OutputStream out, int width, int height, int quality) throws IOException {
        if (width < 1 || height < 1 || width > MAX_DIM || height > MAX_DIM)
            throw new IllegalArgumentException("Dimensioni JPEG non valide: " + width + "x" + height);
        this.out = out; this.width = width; this.height = height;
        band = new int[width * 8];
        initQuant(Math.max(1, Math.min(100, quality)));
        dcY = huff(DC_LUM_NR, DC_LUM_VAL); acY = huff(AC_LUM_NR, AC_LUM_VAL);
        dcUV = huff(DC_CHR_NR, DC_CHR_VAL); acUV = huff(AC_CHR_NR, AC_CHR_VAL);
        initCategory();
        writeHeaders();
    }

    private void initQuant(int q) {
        int sf = q < 50 ? 5000 / q : 200 - q * 2;
        for (int i = 0; i < 64; i++) {
            int t = (YQT[i] * sf + 50) / 100; t = Math.max(1, Math.min(255, t));
            yTable[ZIGZAG[i]] = t;
            int u = (UVQT[i] * sf + 50) / 100; u = Math.max(1, Math.min(255, u));
            uvTable[ZIGZAG[i]] = u;
        }
        int k = 0;
        for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
            fdtY[k] = 1.0 / (yTable[ZIGZAG[k]] * AASF[row] * AASF[col] * 8.0);
            fdtUV[k] = 1.0 / (uvTable[ZIGZAG[k]] * AASF[row] * AASF[col] * 8.0);
            k++;
        }
    }

    private static int[][] huff(int[] nr, int[] val) {
        int[][] ht = new int[256][];
        int code = 0, pos = 0;
        for (int k = 1; k <= 16; k++) {
            for (int j = 1; j <= nr[k]; j++) { ht[val[pos]] = new int[]{code, k}; pos++; code++; }
            code *= 2;
        }
        return ht;
    }

    private void initCategory() {
        int nrLower = 1, nrUpper = 2;
        for (int cat = 1; cat <= 15; cat++) {
            for (int nr = nrLower; nr < nrUpper; nr++) {
                category[32767 + nr] = cat; bitcode[32767 + nr] = new int[]{nr, cat};
            }
            for (int nrneg = -(nrUpper - 1); nrneg <= -nrLower; nrneg++) {
                category[32767 + nrneg] = cat; bitcode[32767 + nrneg] = new int[]{nrUpper - 1 + nrneg, cat};
            }
            nrLower <<= 1; nrUpper <<= 1;
        }
    }

    // ------------------------------------------------------------ scrittura base
    private void wb(int b) throws IOException {
        obuf[opos++] = (byte) b;
        if (opos == obuf.length) flushBuf();
    }
    private void ww(int v) throws IOException { wb((v >> 8) & 255); wb(v & 255); }
    private void flushBuf() throws IOException { out.write(obuf, 0, opos); opos = 0; }

    private void writeBits(int[] bs) throws IOException {
        int value = bs[0], posval = bs[1] - 1;
        while (posval >= 0) {
            if ((value & (1 << posval)) != 0) byteNew |= (1 << bytePos);
            posval--; bytePos--;
            if (bytePos < 0) {
                if (byteNew == 0xFF) { wb(0xFF); wb(0); } else wb(byteNew);
                bytePos = 7; byteNew = 0;
            }
        }
    }

    private void writeHeaders() throws IOException {
        ww(0xFFD8);
        // APP0 JFIF
        ww(0xFFE0); ww(16); wb('J'); wb('F'); wb('I'); wb('F'); wb(0);
        wb(1); wb(1); wb(0); ww(1); ww(1); wb(0); wb(0);
        // DQT
        ww(0xFFDB); ww(132);
        wb(0); for (int i = 0; i < 64; i++) wb(yTable[i]);
        wb(1); for (int i = 0; i < 64; i++) wb(uvTable[i]);
        // SOF0
        ww(0xFFC0); ww(17); wb(8); ww(height); ww(width); wb(3);
        wb(1); wb(0x11); wb(0);
        wb(2); wb(0x11); wb(1);
        wb(3); wb(0x11); wb(1);
        // DHT
        ww(0xFFC4); ww(0x01A2);
        writeHt(0x00, DC_LUM_NR, DC_LUM_VAL);
        writeHt(0x10, AC_LUM_NR, AC_LUM_VAL);
        writeHt(0x01, DC_CHR_NR, DC_CHR_VAL);
        writeHt(0x11, AC_CHR_NR, AC_CHR_VAL);
        // SOS
        ww(0xFFDA); ww(12); wb(3);
        wb(1); wb(0); wb(2); wb(0x11); wb(3); wb(0x11);
        wb(0); wb(0x3f); wb(0);
    }

    private void writeHt(int cls, int[] nr, int[] val) throws IOException {
        wb(cls);
        for (int i = 1; i <= 16; i++) wb(nr[i]);
        for (int v : val) wb(v);
    }

    // ------------------------------------------------------------ righe
    /** Aggiunge nRows righe ARGB (stride = pixel per riga in argb). */
    public void writeRows(int[] argb, int offset, int stride, int nRows) throws IOException {
        for (int r = 0; r < nRows; r++) {
            if (rowsDone >= height) return;
            System.arraycopy(argb, offset + r * stride, band, bandRows * width, width);
            bandRows++; rowsDone++;
            if (bandRows == 8) { encodeBand(8); bandRows = 0; }
        }
    }

    public int rowsWritten() { return rowsDone; }

    /** Completa il file (le righe mancanti vengono riempite di bianco). */
    public void finish() throws IOException {
        if (rowsDone < height) {
            int[] white = new int[width];
            java.util.Arrays.fill(white, 0xFFFFFFFF);
            while (rowsDone < height) writeRows(white, 0, width, 1);
        }
        if (bandRows > 0) encodeBand(bandRows);
        if (bytePos >= 0) writeBits(new int[]{(1 << (bytePos + 1)) - 1, bytePos + 1});
        ww(0xFFD9);
        flushBuf();
        out.flush();
    }

    private void encodeBand(int valid) throws IOException {
        for (int x0 = 0; x0 < width; x0 += 8) {
            for (int k = 0; k < 64; k++) {
                int row = k >> 3, col = k & 7;
                int yy = Math.min(row, valid - 1), xx = Math.min(x0 + col, width - 1);
                int p = band[yy * width + xx];
                int R = (p >> 16) & 255, G = (p >> 8) & 255, B = p & 255;
                yDU[k] = 0.299 * R + 0.587 * G + 0.114 * B - 128;
                uDU[k] = -0.16874 * R - 0.33126 * G + 0.5 * B;
                vDU[k] = 0.5 * R - 0.41869 * G - 0.08131 * B;
            }
            dcYv = processDU(yDU, fdtY, dcYv, dcY, acY);
            dcUv = processDU(uDU, fdtUV, dcUv, dcUV, acUV);
            dcVv = processDU(vDU, fdtUV, dcVv, dcUV, acUV);
        }
    }

    private static void fdct(double[] d) {
        for (int off = 0; off < 64; off += 8) {
            double d0 = d[off], d1 = d[off + 1], d2 = d[off + 2], d3 = d[off + 3],
                    d4 = d[off + 4], d5 = d[off + 5], d6 = d[off + 6], d7 = d[off + 7];
            double t0 = d0 + d7, t7 = d0 - d7, t1 = d1 + d6, t6 = d1 - d6,
                    t2 = d2 + d5, t5 = d2 - d5, t3 = d3 + d4, t4 = d3 - d4;
            double t10 = t0 + t3, t13 = t0 - t3, t11 = t1 + t2, t12 = t1 - t2;
            d[off] = t10 + t11; d[off + 4] = t10 - t11;
            double z1 = (t12 + t13) * 0.707106781;
            d[off + 2] = t13 + z1; d[off + 6] = t13 - z1;
            t10 = t4 + t5; t11 = t5 + t6; t12 = t6 + t7;
            double z5 = (t10 - t12) * 0.382683433, z2 = 0.541196100 * t10 + z5,
                    z4 = 1.306562965 * t12 + z5, z3 = t11 * 0.707106781;
            double z11 = t7 + z3, z13 = t7 - z3;
            d[off + 5] = z13 + z2; d[off + 3] = z13 - z2; d[off + 1] = z11 + z4; d[off + 7] = z11 - z4;
        }
        for (int off = 0; off < 8; off++) {
            double d0 = d[off], d1 = d[off + 8], d2 = d[off + 16], d3 = d[off + 24],
                    d4 = d[off + 32], d5 = d[off + 40], d6 = d[off + 48], d7 = d[off + 56];
            double t0 = d0 + d7, t7 = d0 - d7, t1 = d1 + d6, t6 = d1 - d6,
                    t2 = d2 + d5, t5 = d2 - d5, t3 = d3 + d4, t4 = d3 - d4;
            double t10 = t0 + t3, t13 = t0 - t3, t11 = t1 + t2, t12 = t1 - t2;
            d[off] = t10 + t11; d[off + 32] = t10 - t11;
            double z1 = (t12 + t13) * 0.707106781;
            d[off + 16] = t13 + z1; d[off + 48] = t13 - z1;
            t10 = t4 + t5; t11 = t5 + t6; t12 = t6 + t7;
            double z5 = (t10 - t12) * 0.382683433, z2 = 0.541196100 * t10 + z5,
                    z4 = 1.306562965 * t12 + z5, z3 = t11 * 0.707106781;
            double z11 = t7 + z3, z13 = t7 - z3;
            d[off + 40] = z13 + z2; d[off + 24] = z13 - z2; d[off + 8] = z11 + z4; d[off + 56] = z11 - z4;
        }
    }

    private int processDU(double[] cdu, double[] fdtbl, int dc, int[][] htdc, int[][] htac) throws IOException {
        fdct(cdu);
        for (int i = 0; i < 64; i++) {
            double q = cdu[i] * fdtbl[i];
            int v = q > 0 ? (int) (q + 0.5) : (int) (q - 0.5);
            if (v > 32767) v = 32767; else if (v < -32767) v = -32767;
            du[ZIGZAG[i]] = v;
        }
        int diff = du[0] - dc; dc = du[0];
        if (diff == 0) writeBits(htdc[0]);
        else {
            int pos = 32767 + diff;
            writeBits(htdc[category[pos]]);
            writeBits(bitcode[pos]);
        }
        int end0 = 63;
        while (end0 > 0 && du[end0] == 0) end0--;
        if (end0 == 0) { writeBits(htac[0x00]); return dc; }
        int i = 1;
        while (i <= end0) {
            int start = i;
            while (du[i] == 0 && i <= end0) i++;
            int zeros = i - start;
            if (zeros >= 16) {
                int lng = zeros >> 4;
                for (int m = 1; m <= lng; m++) writeBits(htac[0xF0]);
                zeros &= 0xF;
            }
            int pos = 32767 + du[i];
            writeBits(htac[(zeros << 4) + category[pos]]);
            writeBits(bitcode[pos]);
            i++;
        }
        if (end0 != 63) writeBits(htac[0x00]);
        return dc;
    }
}
