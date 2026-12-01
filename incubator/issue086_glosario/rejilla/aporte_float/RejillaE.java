import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * PROTOTIPO #86: Rejilla sobre {@link AporteE}. Cada fragmento guarda su reflectancia espectral (n bandas) en n bytes o en n floats
 * ({@link Almacen}), más opacidad, cobertura (float) y altura (double, sin recortar precisión). La composición es por capas de
 * Kubelka-Munk (dos flujos, S = 1) banda a banda sobre la reflectancia del papel; el espesor es opacidad × {@link #XMAX}. Solo al
 * final se pasa cada muestra a RGB lineal, se promedian las N×N y se recorta a sRGB de 8 bits.
 */
public final class RejillaE {
    /** Cómo se guarda la reflectancia de cada fragmento: n floats, o n bytes (0..255 → 0..1 lineal, o 0..255 → √R, más fino en los oscuros). */
    public enum Almacen { FLOAT, BYTE_LINEAL, BYTE_RAIZ }
    /** Espesor (con S = 1) que corresponde a opacidad 1. */
    public static double XMAX = 0.6;
    /** Mayor número de fragmentos de una subfila (para estimar memoria). */
    public static volatile long MAXC = 0;

    private final int n, franja;
    private final Rejilla.Cobertura cobertura;
    private final Almacen alm;
    private final List<AporteE.GeometriaE> geos = new ArrayList<>();

    public RejillaE(int n, int franja, Rejilla.Cobertura cobertura, Almacen alm) {
        this.n = n; this.franja = franja; this.cobertura = cobertura; this.alm = alm;
    }

    public RejillaE aporta(AporteE.GeometriaE g) { geos.add(g); return this; }

    private double cob(double c) {
        return switch (cobertura) {
            case TAL_CUAL -> c;
            case ESTRECHADA -> Math.max(0, Math.min(1, 0.5 + n * (c - 0.5)));
            case BINARIA -> c >= 0.5 ? 1 : 0;
        };
    }

    private static double c01(double v) { return Math.max(0, Math.min(1, v)); }

    private static final class Fila {
        final int b; final boolean bytes;
        final int[] cabeza; int[] sig = new int[256]; float[] op = new float[256], cb = new float[256]; double[] alt = new double[256];
        byte[] rb; float[] rf; int cuenta = 0;
        Fila(int muestras, int b, boolean bytes) {
            this.b = b; this.bytes = bytes; cabeza = new int[muestras]; Arrays.fill(cabeza, -1);
            if (bytes) rb = new byte[256 * b]; else rf = new float[256 * b];
        }
    }

    public Rejilla.Estadisticas prensa(BufferedImage dst) {
        final int w = dst.getWidth(), h = dst.getHeight();
        final EspectralG esp = AporteE.ESP;
        final int B = esp.n;
        final boolean bytes = alm != Almacen.FLOAT, raiz = alm == Almacen.BYTE_RAIZ;
        // tablas por byte: reflectancia decodificada y los coeficientes a = 1 + K/S, b = √(a² − 1) de Kubelka-Munk
        final double[] rLut = new double[256], aaLut = new double[256], bbLut = new double[256];
        for (int i = 0; i < 256; i++) {
            double r = raiz ? (i / 255.0) * (i / 255.0) : i / 255.0;
            rLut[i] = r;
            double ri = Math.max(0.003, Math.min(0.997, r));
            aaLut[i] = 1 + (1 - ri) * (1 - ri) / (2 * ri); bbLut[i] = Math.sqrt(aaLut[i] * aaLut[i] - 1);
        }
        final Rectangle2D[] cajas = new Rectangle2D[geos.size()];
        for (int k = 0; k < cajas.length; k++) cajas[k] = geos.get(k).bounds();
        final int[] datos = ((DataBufferInt) dst.getRaster().getDataBuffer()).getData();
        final long[] tot = new long[4];
        final long t0 = System.nanoTime();
        for (int j0 = 0; j0 < h; j0 += franja) {
            final int j1 = Math.min(h, j0 + franja);
            IntStream.range(j0, j1).parallel().forEach(j -> {
                double[] acc = new double[w * 4];
                double[] Rg = new double[B], paper = new double[3];
                long aportes = 0; int maxProf = 0;
                for (int q = 0; q < n; q++) {
                    final double ys = j + (q + 0.5) / n;
                    final Fila f = new Fila(w * n, B, bytes);
                    for (int k = 0; k < geos.size(); k++) {
                        Rectangle2D bb = cajas[k];
                        if (ys < bb.getMinY() - 2 || ys > bb.getMaxY() + 2) continue;
                        int s0 = Math.max(0, (int) Math.floor((bb.getMinX() - 2) * n)), s1 = Math.min(w * n, (int) Math.ceil((bb.getMaxX() + 2) * n));
                        final AporteE.GeometriaE g = geos.get(k);
                        for (int s = s0; s < s1; s++) {
                            final int ss = s;
                            g.aporta((s + 0.5) / n, ys, ap -> {
                                double c = cob(ap.cobertura());
                                if (c <= 0) return;
                                if (f.cuenta == f.sig.length) {
                                    int m = f.cuenta * 2;
                                    f.sig = Arrays.copyOf(f.sig, m); f.op = Arrays.copyOf(f.op, m); f.cb = Arrays.copyOf(f.cb, m); f.alt = Arrays.copyOf(f.alt, m);
                                    if (bytes) f.rb = Arrays.copyOf(f.rb, m * B); else f.rf = Arrays.copyOf(f.rf, m * B);
                                }
                                int e = f.cuenta;
                                f.sig[e] = f.cabeza[ss]; f.op[e] = (float) ap.opacidad(); f.cb[e] = (float) c; f.alt[e] = ap.altura();
                                double[] r = ap.r();
                                if (bytes) for (int i = 0; i < B; i++) f.rb[e * B + i] = (byte) Math.round(255 * (raiz ? Math.sqrt(c01(r[i])) : c01(r[i])));
                                else for (int i = 0; i < B; i++) f.rf[e * B + i] = (float) r[i];
                                f.cabeza[ss] = f.cuenta++;
                            });
                        }
                    }
                    aportes += f.cuenta;
                    synchronized (tot) { MAXC = Math.max(MAXC, f.cuenta); }
                    int[] ord = new int[16];
                    for (int s = 0; s < w * n; s++) {
                        if (f.cabeza[s] < 0) continue;
                        int cnt = 0;
                        for (int e = f.cabeza[s]; e >= 0; e = f.sig[e]) { if (cnt == ord.length) ord = Arrays.copyOf(ord, cnt * 2); ord[cnt++] = e; }
                        maxProf = Math.max(maxProf, cnt);
                        for (int a = 0; a < cnt / 2; a++) { int t = ord[a]; ord[a] = ord[cnt - 1 - a]; ord[cnt - 1 - a] = t; }
                        for (int a = 1; a < cnt; a++) {
                            int e = ord[a], b2 = a - 1;
                            while (b2 >= 0 && f.alt[ord[b2]] > f.alt[e]) { ord[b2 + 1] = ord[b2]; b2--; }
                            ord[b2 + 1] = e;
                        }
                        // el papel (lo que hay en la imagen) levantado a espectro
                        int px = s / n, d = datos[j * w + px];
                        paper[0] = Oklab.lin(((d >> 16) & 255) / 255.0); paper[1] = Oklab.lin(((d >> 8) & 255) / 255.0); paper[2] = Oklab.lin((d & 255) / 255.0);
                        double[] R0 = esp.reflectancia(paper);
                        System.arraycopy(R0, 0, Rg, 0, B);
                        for (int a = 0; a < cnt; a++) {
                            int e = ord[a];
                            double X = f.op[e] * XMAX, cb = f.cb[e];
                            if (X <= 1e-9) continue;
                            for (int i = 0; i < B; i++) {
                                double aa, bb;
                                if (bytes) { int v = f.rb[e * B + i] & 255; aa = aaLut[v]; bb = bbLut[v]; }
                                else {
                                    double ri = Math.max(0.003, Math.min(0.997, f.rf[e * B + i]));
                                    aa = 1 + (1 - ri) * (1 - ri) / (2 * ri); bb = Math.sqrt(aa * aa - 1);
                                }
                                double ex = Math.exp(-2 * Math.max(1e-9, bb * X)), cth = (1 + ex) / (1 - ex);
                                double rn = (1 - Rg[i] * (aa - bb * cth)) / (aa - Rg[i] + bb * cth);
                                Rg[i] = cb * rn + (1 - cb) * Rg[i];
                            }
                        }
                        double[] rgb = esp.aLineal(Rg);
                        acc[px * 4] += 1; acc[px * 4 + 1] += rgb[0]; acc[px * 4 + 2] += rgb[1]; acc[px * 4 + 3] += rgb[2];
                    }
                }
                final double k2 = n * n;
                for (int i = 0; i < w; i++) {
                    if (acc[i * 4] <= 0) continue;
                    int d = datos[j * w + i];
                    double hit = acc[i * 4];
                    double[] sus = { Oklab.lin(((d >> 16) & 255) / 255.0), Oklab.lin(((d >> 8) & 255) / 255.0), Oklab.lin((d & 255) / 255.0) };
                    double[] c = new double[3];
                    for (int ch = 0; ch < 3; ch++) c[ch] = c01(Oklab.gam(c01((acc[i * 4 + 1 + ch] + (k2 - hit) * sus[ch]) / k2)));
                    datos[j * w + i] = 0xFF000000 | (int) Math.round(c[0] * 255) << 16 | (int) Math.round(c[1] * 255) << 8 | (int) Math.round(c[2] * 255);
                }
                synchronized (tot) { tot[1] += aportes; tot[2] = Math.max(tot[2], maxProf); }
            });
            tot[0] += (long) (j1 - j0) * w * n * n;
        }
        return new Rejilla.Estadisticas(tot[0], tot[1], (int) tot[2], 0, System.nanoTime() - t0);
    }
}
