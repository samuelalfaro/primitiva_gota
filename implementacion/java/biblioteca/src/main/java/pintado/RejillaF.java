package pintado;

import color.Modelo;
import color.Oklab;
import geometria.coordenadas.Opciones;
import pintable.Aporte;
import pintable.Pintable;
import pintable.Preparado;
import utils.Ordena;
import utils.Zonas;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * PROTOTIPO #86: Rejilla sobre {@link Aporte} con canales separados. El «Filtro» pasa a ser el {@link Modelo} de composición:
 * las geometrías entregan el color ya en ese modelo (se lo pide la rejilla), se compone src-over por muestra con
 * opacidad × cobertura (sin premultiplicar en el aporte), se promedian las N×N muestras y solo en el prensado se recorta
 * a sRGB de 8 bits.
 */
public final class RejillaF {
    /** Espesor máximo (con S = 1) que corresponde a opacidad 1 en el modelo {@link Modelo#KM}. */
    public static double XMAX = 2.5;

    private final int n, franja;
    private final Rejilla.Cobertura cobertura;
    private final Modelo modelo;
    private final List<Pintable> geos = new ArrayList<>();
    private volatile Preparado[] prep;
    private final List<Opciones> ops = new ArrayList<>();

    public RejillaF(int n, int franja, Rejilla.Cobertura cobertura, Modelo modelo) {
        this.n = n; this.franja = franja; this.cobertura = cobertura; this.modelo = modelo;
    }

    public RejillaF aporta(Pintable g, Opciones op) { geos.add(g); ops.add(op); return this; }

    public RejillaF aporta(Pintable g) { return aporta(g, Opciones.POR_DEFECTO); }

    private double cob(double c) {
        return switch (cobertura) {
            case TAL_CUAL -> c;
            case ESTRECHADA -> Math.max(0, Math.min(1, 0.5 + n * (c - 0.5)));
            case BINARIA -> c >= 0.5 ? 1 : 0;
        };
    }

    private static final class Fila {
        final int[] cabeza; int[] sig = new int[256]; float[] c0 = new float[256], c1 = new float[256], c2 = new float[256], op = new float[256], cb = new float[256];
        double[] alt = new double[256]; int cuenta = 0;
        Fila(int muestras) { cabeza = new int[muestras]; Arrays.fill(cabeza, -1); }
        void anade(int s, double x0, double x1, double x2, double o, double c, double h) {
            if (cuenta == sig.length) {
                int m = cuenta * 2;
                sig = Arrays.copyOf(sig, m); c0 = Arrays.copyOf(c0, m); c1 = Arrays.copyOf(c1, m); c2 = Arrays.copyOf(c2, m);
                op = Arrays.copyOf(op, m); cb = Arrays.copyOf(cb, m); alt = Arrays.copyOf(alt, m);
            }
            sig[cuenta] = cabeza[s]; c0[cuenta] = (float) x0; c1[cuenta] = (float) x1; c2[cuenta] = (float) x2;
            op[cuenta] = (float) o; cb[cuenta] = (float) c; alt[cuenta] = h; cabeza[s] = cuenta++;
        }
    }

    public Rejilla.Estadisticas prensa(BufferedImage dst) {
        final int w = dst.getWidth(), h = dst.getHeight();
        final Rectangle2D[] cajas = new Rectangle2D[geos.size()];
        for (int k = 0; k < cajas.length; k++) geos.get(k).valida();
        prep = new Preparado[geos.size()];                                   // el modelo de la rejilla se elige aquí, una vez
        for (int k = 0; k < prep.length; k++) prep[k] = geos.get(k).prepara(modelo);
        for (int k = 0; k < cajas.length; k++) cajas[k] = geos.get(k).bounds();
        final int[] datos = Rejilla.datos(dst);
        final int[] pos = Rejilla.disposicion(dst);
        final int base = pos[0], stride = pos[1];
        final long[] tot = new long[4];
        final long t0 = System.nanoTime();
        // Solo se recorre lo que alguna geometría toca: el coste depende del tamaño de las geometrías, no del de la imagen.
        final Zonas z = new Zonas(cajas, w, h, n, 2);
        for (int j0 = z.yMin(); j0 < z.yMax(); j0 += franja) {
            final int j1 = Math.min(z.yMax(), j0 + franja);
            IntStream.range(j0, j1).parallel().forEach(j -> fila(j, base + j * stride, cajas, z, datos, tot));
            tot[0] += (long) (j1 - j0) * Math.max(0, z.xMax() - z.xMin()) * n * n;
        }
        return new Rejilla.Estadisticas(tot[0], tot[1], (int) tot[2], 0, System.nanoTime() - t0);
    }

    /** Las muestras de la fila j, resueltas y compuestas sobre la imagen. Cada fila escribe solo sus píxeles. */
    private void fila(int j, int origen, Rectangle2D[] cajas, Zonas z, int[] datos, long[] tot) {
        final int ng = geos.size();
        final int lo = z.lo(j), hi = z.hi(j);
        if (lo >= hi) return;
        final int px0 = lo / n, px1 = (hi + n - 1) / n, base = px0 * n, ancho = px1 - px0;
        double[] acc = new double[ancho * 4];
        double[] m = new double[3];
        long aportes = 0; int maxProf = 0;
        for (int q = 0; q < n; q++) {
            final double ys = j + (q + 0.5) / n;
            final Fila f = new Fila(ancho * n);
            for (int k = 0; k < geos.size(); k++) {
                if (!z.toca(k, j)) continue;
                Rectangle2D b = cajas[k];
                if (ys < b.getMinY() - 2 || ys > b.getMaxY() + 2) continue;
                final Preparado g = prep[k]; final Opciones op = ops.get(k);
                for (int s = z.desde(k); s < z.hasta(k); s++) {
                    final int ss = s - base;
                    g.aporta((s + 0.5) / n, ys, op, ap -> {
                        double c = cob(ap.cobertura());
                        if (c <= 0) return;
                        f.anade(ss, ap.c0(), ap.c1(), ap.c2(), ap.opacidad(), c, ap.altura());
                    });
                }
            }
            aportes += f.cuenta;
            int[] ord = new int[16];
            for (int s = 0; s < ancho * n; s++) {
                if (f.cabeza[s] < 0) continue;
                int cnt = 0;
                for (int e = f.cabeza[s]; e >= 0; e = f.sig[e]) { if (cnt == ord.length) ord = Arrays.copyOf(ord, cnt * 2); ord[cnt++] = e; }
                maxProf = Math.max(maxProf, cnt);
                // la lista va en orden inverso al de emisión: se invierte y se ordena por altura (estable)
                for (int a = 0; a < cnt / 2; a++) { int t = ord[a]; ord[a] = ord[cnt - 1 - a]; ord[cnt - 1 - a] = t; }
                Ordena.indices(ord, cnt, f.alt);                    // estable: a igual altura, la emitida después queda encima
                if (modelo == Modelo.KM) {
                    int px = s / n;
                    int d = datos[origen + px0 + px];
                    double[] R = { Oklab.lin(((d >> 16) & 255) / 255.0), Oklab.lin(((d >> 8) & 255) / 255.0), Oklab.lin((d & 255) / 255.0) };
                    for (int a = 0; a < cnt; a++) {
                        int e = ord[a];
                        double X = f.op[e] * XMAX, cb = f.cb[e];
                        double[] ci = { f.c0[e], f.c1[e], f.c2[e] };
                        for (int ch = 0; ch < 3; ch++) {
                            double ri = Math.max(0.003, Math.min(0.997, ci[ch]));
                            double aa = 1 + (1 - ri) * (1 - ri) / (2 * ri), bb = Math.sqrt(aa * aa - 1);
                            double cth = 1 / Math.tanh(Math.max(1e-9, bb * X));
                            double rn = (1 - R[ch] * (aa - bb * cth)) / (aa - R[ch] + bb * cth);
                            R[ch] = cb * rn + (1 - cb) * R[ch];
                        }
                    }
                    acc[px * 4] += 1; acc[px * 4 + 1] += R[0]; acc[px * 4 + 2] += R[1]; acc[px * 4 + 3] += R[2];
                    continue;
                }
                double pa = 0, p0 = 0, p1 = 0, p2 = 0;
                for (int a = 0; a < cnt; a++) {
                    int e = ord[a];
                    double sa = f.op[e] * f.cb[e];
                    p0 = f.c0[e] * sa + p0 * (1 - sa); p1 = f.c1[e] * sa + p1 * (1 - sa); p2 = f.c2[e] * sa + p2 * (1 - sa);
                    pa = sa + pa * (1 - sa);
                }
                int px = s / n;
                acc[px * 4] += pa; acc[px * 4 + 1] += p0; acc[px * 4 + 2] += p1; acc[px * 4 + 3] += p2;
            }
        }
        final double k2 = n * n;
        for (int i = 0; i < ancho; i++) {
            if (modelo == Modelo.KM) {
                if (acc[i * 4] <= 0) continue;
                int d = datos[origen + px0 + i];
                double hit = acc[i * 4];
                double[] sus = { Oklab.lin(((d >> 16) & 255) / 255.0), Oklab.lin(((d >> 8) & 255) / 255.0), Oklab.lin((d & 255) / 255.0) };
                double[] c = new double[3];
                for (int ch = 0; ch < 3; ch++) c[ch] = Math.max(0, Math.min(1, Oklab.gam((acc[i * 4 + 1 + ch] + (k2 - hit) * sus[ch]) / k2)));
                datos[origen + px0 + i] = 0xFF000000 | (int) Math.round(c[0] * 255) << 16 | (int) Math.round(c[1] * 255) << 8 | (int) Math.round(c[2] * 255);
                continue;
            }
            double a = acc[i * 4] / k2;
            if (a <= 0) continue;
            double[] c = new double[3];
            modelo.aSrgb(acc[i * 4 + 1] / k2 / a, acc[i * 4 + 2] / k2 / a, acc[i * 4 + 3] / k2 / a, c);
            datos[origen + px0 + i] = componer(datos[origen + px0 + i], c[0] * 255, c[1] * 255, c[2] * 255, a);
        }
        synchronized (tot) { tot[1] += aportes; tot[2] = Math.max(tot[2], maxProf); }
    }

    private static int componer(int dst, double r, double g, double b, double sa) {
        double da = (dst >>> 24) / 255.0, kd = da * (1 - sa), oa = sa + kd;
        int rr = (int) Math.round((r * sa + ((dst >> 16) & 255) * kd) / oa);
        int gg = (int) Math.round((g * sa + ((dst >> 8) & 255) * kd) / oa);
        int bb = (int) Math.round((b * sa + (dst & 255) * kd) / oa);
        return (int) Math.round(oa * 255) << 24 | rr << 16 | gg << 8 | bb;
    }
}
