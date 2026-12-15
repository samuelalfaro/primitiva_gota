package pintado;

import color.Modelo;
import geometria.coordenadas.Opciones;
import pintable.Aporte;
import pintable.Pintable;
import pintable.Preparado;
import utils.Ordena;
import utils.Zonas;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.SinglePixelPackedSampleModel;
import java.awt.image.WritableRaster;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * PROTOTIPO del estudio #86 (no es de la biblioteca): una Rejilla real.
 * <p>
 * Las geometrías se <b>aportan</b> (no se pintan); {@link #prensa(BufferedImage)} reparte la imagen en franjas de {@code franja}
 * filas de píxeles y, por cada píxel, muestrea una cuadrícula N×N: en cada muestra pide a todas las geometrías sus
 * {@link Aporte}s (las prepara una vez para el modelo de su {@link Filtro}: {@code Pintable.prepara}), las ordena por altura (estable: a igual altura, el orden de aporte y de
 * emisión), las compone src-over y, al final, promedia las N×N muestras (en premultiplicado) y compone el píxel sobre lo que
 * ya hubiera en la imagen.
 * <p>
 * Las aportaciones de cada fila de muestras se materializan en memoria (arrays planos) hasta resolverlas, para medir cuánto
 * ocupa una franja; no se conservan tras prensar.
 */
public final class Rejilla {
    /** Qué se hace con la cobertura que entrega cada geometría. */
    public enum Cobertura {
        /** Tal cual: parcial, calculada para un píxel de lado 1, aunque la muestra sea de 1/N. */
        TAL_CUAL,
        /** Reescalada para la huella de la muestra: {@code clamp(0,5 + N·(c − 0,5))}; solo vale si la cobertura sale de una distancia con signo. */
        ESTRECHADA,
        /** 0 o 1 con umbral 0,5 (muestra puntual). En el empate exacto (0,5) cubre. */
        BINARIA
    }

    /** En qué espacio se promedian las N×N muestras. */
    public enum Filtro { SRGB, LINEAL }

    public record Estadisticas(long muestras, long aportes, int maxProfundidad, long maxAportesFranja, long nanos) {}

    private final int n, franja;
    private final Cobertura cobertura;
    private final Filtro filtro;
    private final Modelo modelo;                                          // el espacio del filtro, que es el que se pide a las geometrías
    private final List<Pintable> geos = new ArrayList<>();
    private volatile Preparado[] prep;
    private final List<Opciones> ops = new ArrayList<>();

    public Rejilla(int n, int franja, Cobertura cobertura, Filtro filtro) {
        if (n < 1 || franja < 1) throw new IllegalArgumentException("n y franja >= 1");
        this.n = n; this.franja = franja; this.cobertura = cobertura; this.filtro = filtro; this.modelo = filtro == Filtro.SRGB ? Modelo.SRGB : Modelo.LINEAL;
    }

    public Rejilla aporta(Pintable g, Opciones op) { geos.add(g); ops.add(op); return this; }

    public Rejilla aporta(Pintable g) { return aporta(g, Opciones.POR_DEFECTO); }

    /** Los datos empaquetados de una imagen INT_ARGB (propia o subimagen); lanza si no lo es. */
    public static int[] datos(BufferedImage dst) {
        if (dst.getType() != BufferedImage.TYPE_INT_ARGB || !(dst.getRaster().getSampleModel() instanceof SinglePixelPackedSampleModel))
            throw new IllegalArgumentException("Se requiere TYPE_INT_ARGB empaquetado");
        return ((DataBufferInt) dst.getRaster().getDataBuffer()).getData();
    }

    /** {base, stride} para direccionar el píxel (i, j) de {@code dst} en {@link #datos}: {@code base + j·stride + i}. */
    public static int[] disposicion(BufferedImage dst) {
        WritableRaster r = dst.getRaster();
        int stride = ((SinglePixelPackedSampleModel) r.getSampleModel()).getScanlineStride();
        return new int[] { r.getDataBuffer().getOffset() - r.getSampleModelTranslateY() * stride - r.getSampleModelTranslateX(), stride };
    }

    /** Una fila de muestras materializada: aportes por muestra en listas enlazadas sobre arrays planos. */
    private static final class Fila {
        final int[] cabeza; int[] sig = new int[256]; float[] c0 = new float[256], c1 = new float[256], c2 = new float[256], op = new float[256];
        double[] cob = new double[256], alt = new double[256];
        int cuenta = 0;
        Fila(int muestras) { cabeza = new int[muestras]; Arrays.fill(cabeza, -1); }
        void anade(int s, Aporte t, double c) {
            if (cuenta == sig.length) {
                int m = cuenta * 2;
                sig = Arrays.copyOf(sig, m); c0 = Arrays.copyOf(c0, m); c1 = Arrays.copyOf(c1, m); c2 = Arrays.copyOf(c2, m);
                op = Arrays.copyOf(op, m); cob = Arrays.copyOf(cob, m); alt = Arrays.copyOf(alt, m);
            }
            sig[cuenta] = cabeza[s]; c0[cuenta] = t.c0(); c1[cuenta] = t.c1(); c2[cuenta] = t.c2(); op[cuenta] = t.opacidad();
            cob[cuenta] = c; alt[cuenta] = t.altura(); cabeza[s] = cuenta++;
        }
    }

    private double cob(double c) {
        return switch (cobertura) {
            case TAL_CUAL -> c;
            case ESTRECHADA -> Math.max(0, Math.min(1, 0.5 + n * (c - 0.5)));
            case BINARIA -> c >= 0.5 ? 1 : 0;
        };
    }

    private double deEspacio(double c) {
        double v = filtro == Filtro.SRGB ? c : (c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055);
        return Math.max(0, Math.min(255, v * 255.0));
    }

    /** Margen, en píxeles, con el que se amplía la caja de cada geometría (antialiasing de sus bordes). */
    private static final int MARGEN = 2;

    public Estadisticas prensa(BufferedImage dst) {
        if (dst.getType() != BufferedImage.TYPE_INT_ARGB) throw new IllegalArgumentException("TYPE_INT_ARGB");
        final int w = dst.getWidth(), h = dst.getHeight();
        // Grafo construye de forma perezosa y sin sincronizar: bounds() la dispara, así que se pide una vez, aquí y en serie,
        // antes del muestreo en paralelo (el Plotter actual hace lo mismo antes de recorrer la zona).
        final int ng = geos.size();
        final Rectangle2D[] cajas = new Rectangle2D[ng];
        for (int k = 0; k < ng; k++) geos.get(k).valida();
        prep = new Preparado[geos.size()];                                   // el modelo de la rejilla se elige aquí, una vez
        for (int k = 0; k < prep.length; k++) prep[k] = geos.get(k).prepara(modelo);
        for (int k = 0; k < ng; k++) cajas[k] = geos.get(k).bounds();
        // Solo se recorre lo que alguna geometría toca: el coste depende del tamaño de las geometrías, no del de la imagen.
        final Zonas z = new Zonas(cajas, w, h, n, MARGEN);
        final int[] datos = datos(dst);
        final int[] pos = disposicion(dst);                 // también vale para subimágenes: el píxel (i, j) está en base + j·stride + i
        final int base = pos[0], stride = pos[1];
        final long[] tot = new long[4];                                   // muestras, aportes, maxProf, maxFranja
        final long t0 = System.nanoTime();
        for (int j0 = z.yMin(); j0 < z.yMax(); j0 += franja) {
            final int j1 = Math.min(z.yMax(), j0 + franja);
            final long[] enFranja = new long[1];
            IntStream.range(j0, j1).parallel().forEach(j -> fila(j, base + j * stride, cajas, z, datos, enFranja, tot));
            tot[3] = Math.max(tot[3], enFranja[0]);
            tot[0] += (long) (j1 - j0) * Math.max(0, z.xMax() - z.xMin()) * n * n;
        }
        return new Estadisticas(tot[0], tot[1], (int) tot[2], tot[3], System.nanoTime() - t0);
    }

    /** Las muestras de la fila j, resueltas y compuestas sobre la imagen. Cada fila escribe solo sus píxeles. */
    private void fila(int j, int origenFila, Rectangle2D[] cajas, Zonas z, int[] datos, long[] enFranja, long[] tot) {
        final int ng = cajas.length;
        // las geometrías que tocan esta fila y las columnas que cubren entre todas
        final int lo = z.lo(j), hi = z.hi(j);
        if (lo >= hi) return;
        final int px0 = lo / n, px1 = (hi + n - 1) / n, base = px0 * n, ancho = px1 - px0;
        double[] acc = new double[ancho * 4];                      // premultiplicado: a, r, g, b por píxel de la zona
        long aportes = 0; int maxProf = 0;
        for (int q = 0; q < n; q++) {
            final double ys = j + (q + 0.5) / n;
            final Fila f = new Fila(ancho * n);
            for (int k = 0; k < ng; k++) {
                if (!z.toca(k, j)) continue;
                Rectangle2D b = cajas[k];
                if (ys < b.getMinY() - MARGEN || ys > b.getMaxY() + MARGEN) continue;
                final Preparado g = prep[k]; final Opciones op = ops.get(k);
                for (int s = z.desde(k); s < z.hasta(k); s++) {
                    final int ss = s - base;
                    g.aporta((s + 0.5) / n, ys, op, t -> { double c = cob(t.cobertura()); if (c > 0) f.anade(ss, t, c); });
                }
            }
            aportes += f.cuenta;
            int[] idx = new int[16];
            for (int s = 0; s < ancho * n; s++) {
                if (f.cabeza[s] < 0) continue;
                final int e0 = f.cabeza[s];
                if (f.sig[e0] < 0) {                                  // camino rápido: un solo aporte, sin lista ni ordenación
                    maxProf = Math.max(maxProf, 1);
                    final double sa = f.op[e0] * f.cob[e0];
                    final int px = s / n;
                    acc[px * 4] += sa; acc[px * 4 + 1] += f.c0[e0] * sa; acc[px * 4 + 2] += f.c1[e0] * sa; acc[px * 4 + 3] += f.c2[e0] * sa;
                    continue;
                }
                int m = 0;
                for (int e = f.cabeza[s]; e >= 0; e = f.sig[e]) { if (m == idx.length) idx = Arrays.copyOf(idx, m * 2); idx[m++] = e; }
                maxProf = Math.max(maxProf, m);
                // la lista enlazada va en orden inverso al de emisión: se invierte y se ordena por altura (estable)
                for (int a = 0; a < m / 2; a++) { int t = idx[a]; idx[a] = idx[m - 1 - a]; idx[m - 1 - a] = t; }
                Ordena.indices(idx, m, f.alt);
                double pa = 0, pr = 0, pg = 0, pb = 0;
                for (int a = 0; a < m; a++) {
                    final int e = idx[a];
                    double sa = f.op[e] * f.cob[e];
                    pr = f.c0[e] * sa + pr * (1 - sa);
                    pg = f.c1[e] * sa + pg * (1 - sa);
                    pb = f.c2[e] * sa + pb * (1 - sa);
                    pa = sa + pa * (1 - sa);
                }
                int px = s / n;
                acc[px * 4] += pa; acc[px * 4 + 1] += pr; acc[px * 4 + 2] += pg; acc[px * 4 + 3] += pb;
            }
        }
        final double k2 = n * n;
        for (int i = 0; i < ancho; i++) {
            double a = acc[i * 4] / k2;
            if (a <= 0) continue;
            double r = deEspacio(acc[i * 4 + 1] / k2 / a), g2 = deEspacio(acc[i * 4 + 2] / k2 / a), b2 = deEspacio(acc[i * 4 + 3] / k2 / a);
            final int pos = origenFila + px0 + i;
            datos[pos] = componer(datos[pos], r, g2, b2, a);
        }
        synchronized (enFranja) { enFranja[0] += aportes; }
        synchronized (tot) { tot[1] += aportes; tot[2] = Math.max(tot[2], maxProf); }
    }

    /** src-over del píxel (color no premultiplicado y alfa a) sobre un argb de la imagen. */
    private static int componer(int dst, double r, double g, double b, double sa) {
        double da = (dst >>> 24) / 255.0, kd = da * (1 - sa), oa = sa + kd;
        int rr = (int) Math.round((r * sa + ((dst >> 16) & 255) * kd) / oa);
        int gg = (int) Math.round((g * sa + ((dst >> 8) & 255) * kd) / oa);
        int bb = (int) Math.round((b * sa + (dst & 255) * kd) / oa);
        return (int) Math.round(oa * 255) << 24 | rr << 16 | gg << 8 | bb;
    }
}
