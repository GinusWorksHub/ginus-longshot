package it.ginusworks.longshot.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * "Impronta" compatta di una cattura: per ogni riga, BINS medie di luminosita'
 * e quanto e' "disegnata" (texture) ogni fascia. Si calcola una volta sola
 * durante la cattura e si salva accanto al PNG.
 */
public final class FrameFeat {
    public static final int BINS = 48;
    public static final int SCALE = 16;

    public final int w, h;
    public final short[] bins;   // h*BINS, luminosita' media * SCALE
    public final byte[] binE;    // h*BINS, texture media per fascia (0..255)
    public final float[] energy; // texture della riga intera
    public final boolean[] blank;

    private FrameFeat(int w, int h) {
        this.w = w; this.h = h;
        bins = new short[h * BINS]; binE = new byte[h * BINS];
        energy = new float[h]; blank = new boolean[h];
    }

    public static FrameFeat compute(int[] px, int w, int h) {
        FrameFeat f = new FrameFeat(w, h);
        int[] bs = new int[BINS + 1];
        for (int b = 0; b <= BINS; b++) bs[b] = (int) ((long) b * w / BINS);
        for (int y = 0; y < h; y++) {
            int base = y * w; long eRow = 0; int prevL = -1;
            int mn = Integer.MAX_VALUE, mx = Integer.MIN_VALUE;
            for (int b = 0; b < BINS; b++) {
                int s = 0, e = 0, x0 = bs[b], x1 = bs[b + 1];
                for (int x = x0; x < x1; x++) {
                    int c = px[base + x];
                    int l = (((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) >> 8;
                    s += l;
                    if (prevL >= 0) e += Math.abs(l - prevL);
                    prevL = l;
                }
                int n = Math.max(1, x1 - x0);
                int v = s * SCALE / n;
                f.bins[y * BINS + b] = (short) v;
                f.binE[y * BINS + b] = (byte) Math.min(255, e * 4 / n);
                eRow += e;
                if (v < mn) mn = v; if (v > mx) mx = v;
            }
            f.energy[y] = (float) eRow / w;
            f.blank[y] = f.energy[y] < 0.35f && (mx - mn) < 2 * SCALE;
        }
        return f;
    }

    public int binTex(int y, int b) { return binE[y * BINS + b] & 255; }

    public void write(DataOutputStream o) throws IOException {
        o.writeInt(w); o.writeInt(h);
        for (short s : bins) o.writeShort(s);
        o.write(binE);
        for (float e : energy) o.writeFloat(e);
        for (boolean b : blank) o.writeBoolean(b);
    }

    public static FrameFeat read(DataInputStream in) throws IOException {
        int w = in.readInt(), h = in.readInt();
        FrameFeat f = new FrameFeat(w, h);
        for (int i = 0; i < f.bins.length; i++) f.bins[i] = in.readShort();
        in.readFully(f.binE);
        for (int i = 0; i < h; i++) f.energy[i] = in.readFloat();
        for (int i = 0; i < h; i++) f.blank[i] = in.readBoolean();
        return f;
    }
}
