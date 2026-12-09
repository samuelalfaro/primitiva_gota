package espectral;

import pintado.Rejilla;
import color.Oklab;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * PROTOTIPO #86: Rejilla sobre {@link AporteE}. Cada fragmento guarda su reflectancia espectral (n floats), la dispersión S y el
 * espesor de la capa, la cobertura (float) y la altura (double, sin recortar precisión). La composición es por capas de
 * Kubelka-Munk (dos flujos) banda a banda sobre la reflectancia del papel, con espesor óptico S · espesor. Solo al final se pasa cada
 * muestra a RGB lineal, se promedian las N×N y se recorta a sRGB de 8 bits. (Una versión anterior guardaba la reflectancia en bytes;
 * se descartó: ver el README.)
 */
public final class RejillaE {
    /** Mayor número de fragmentos de una subfila (para estimar memoria). */
    public static volatile long MAXC = 0;

    private final int n, franja;
    private final Rejilla.Cobertura cobertura;
    private final List<AporteE.GeometriaE> geos = new ArrayList<>();

    public RejillaE(int n, int franja, Rejilla.Cobertura cobertura) {
        this.n = n; this.franja = franja; this.cobertura = cobertura;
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
        final int b;
        final int[] cabeza; int[] sig = new int[256]; float[] s = new float[256], esp = new float[256], cb = new float[256]; double[] alt = new double[256];
        float[] rf; int cuenta = 0;
        Fila(int muestras, int b) { this.b = b; cabeza = new int[muestras]; Arrays.fill(cabeza, -1); rf = new float[256 * b]; }
    }

    public Rejilla.Estadisticas prensa(BufferedImage dst) {
        final int w = dst.getWidth(), h = dst.getHeight();
        final EspectralG esp = AporteE.ESP;
        final int B = esp.n;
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
                    final Fila f = new Fila(w * n, B);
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
                                    f.sig = Arrays.copyOf(f.sig, m); f.s = Arrays.copyOf(f.s, m); f.esp = Arrays.copyOf(f.esp, m); f.cb = Arrays.copyOf(f.cb, m);
                                    f.alt = Arrays.copyOf(f.alt, m); f.rf = Arrays.copyOf(f.rf, m * B);
                                }
                                int e = f.cuenta;
                                f.sig[e] = f.cabeza[ss]; f.s[e] = (float) ap.s(); f.esp[e] = (float) ap.espesor(); f.cb[e] = (float) c; f.alt[e] = ap.altura();
                                double[] r = ap.r();
                                for (int i = 0; i < B; i++) f.rf[e * B + i] = (float) r[i];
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
                            double X = (double) f.s[e] * f.esp[e], cb = f.cb[e];   // espesor óptico
                            if (X <= 1e-9) continue;
                            for (int i = 0; i < B; i++) {
                                double ri = Math.max(0.003, Math.min(0.997, f.rf[e * B + i]));
                                double aa = 1 + (1 - ri) * (1 - ri) / (2 * ri), bb = Math.sqrt(aa * aa - 1);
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
