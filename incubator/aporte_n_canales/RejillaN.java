import utils.Ordena;
import utils.Zonas;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/** Una sola rejilla para cualquier N. Cobertura ESTRECHADA; los canales van en un array plano con paso N. */
public final class RejillaN {
    private final int n;
    private final Supplier<Modelo> tinta;
    private final List<AporteN.Geo> geos = new ArrayList<>();
    private final List<Rectangle2D> cajas = new ArrayList<>();

    public RejillaN(int n, Supplier<Modelo> tinta) { this.n = n; this.tinta = tinta; }

    public RejillaN aporta(Rectangle2D caja, AporteN.Geo g) { cajas.add(caja); geos.add(g); return this; }

    private static final class Fila {
        final int[] cabeza; int[] sig = new int[256]; float[] c, q = new float[256], cb = new float[256]; double[] alt = new double[256];
        int cuenta;
        Fila(int muestras, int N) { cabeza = new int[muestras]; Arrays.fill(cabeza, -1); c = new float[256 * N]; }
        void anade(int s, AporteN a, double cob) {
            int N = a.c().length;
            if (cuenta == sig.length) {
                int m = cuenta * 2;
                sig = Arrays.copyOf(sig, m); c = Arrays.copyOf(c, m * N); q = Arrays.copyOf(q, m); cb = Arrays.copyOf(cb, m); alt = Arrays.copyOf(alt, m);
            }
            sig[cuenta] = cabeza[s]; System.arraycopy(a.c(), 0, c, cuenta * N, N);
            q[cuenta] = a.cantidad(); cb[cuenta] = (float) cob; alt[cuenta] = a.altura(); cabeza[s] = cuenta++;
        }
    }

    public void prensa(BufferedImage dst) {
        final int w = dst.getWidth(), h = dst.getHeight();
        final int[] datos = ((DataBufferInt) dst.getRaster().getDataBuffer()).getData();
        final Zonas z = new Zonas(cajas.toArray(Rectangle2D[]::new), w, h, n, 2);
        IntStream.range(z.yMin(), z.yMax()).parallel().forEach(j -> fila(j, j * w, z, datos, w, null));
    }

    /** Primer paso de imprenta: un plano por canal, a resolución de muestra (w·n × h·n), entintado sin papel. */
    public float[][] entinta(int w, int h) {
        final float[][] placas = new float[tinta.get().canales()][w * n * h * n];
        final Zonas z = new Zonas(cajas.toArray(Rectangle2D[]::new), w, h, n, 2);
        IntStream.range(z.yMin(), z.yMax()).parallel().forEach(j -> fila(j, 0, z, null, w, placas));
        return placas;
    }

    private void fila(int j, int origen, Zonas z, int[] datos, int w, float[][] placas) {
        final int lo = z.lo(j), hi = z.hi(j);
        if (lo >= hi) return;
        final int px0 = lo / n, px1 = (hi + n - 1) / n, base = px0 * n, ancho = px1 - px0;
        final Modelo t = tinta.get();
        final int N = t.canales();
        final double[] pixel = new double[ancho * Modelo.PIXEL], muestra = new double[Math.max(N, 4)];
        for (int sub = 0; sub < n; sub++) {
            final double ys = j + (sub + 0.5) / n;
            final Fila f = new Fila(ancho * n, N);
            for (int k = 0; k < geos.size(); k++) {
                Rectangle2D b = cajas.get(k);
                if (!z.toca(k, j) || ys < b.getMinY() - 2 || ys > b.getMaxY() + 2) continue;
                for (int s = z.desde(k); s < z.hasta(k); s++) {
                    final int ss = s - base;
                    geos.get(k).aporta((s + 0.5) / n, ys, a -> {
                        double c = Math.max(0, Math.min(1, 0.5 + n * (a.cobertura() - 0.5)));
                        if (c > 0) f.anade(ss, a, c);
                    });
                }
            }
            int[] ord = new int[16];
            for (int s = 0; s < ancho * n; s++) {
                if (f.cabeza[s] < 0) continue;
                int cnt = 0;
                for (int e = f.cabeza[s]; e >= 0; e = f.sig[e]) { if (cnt == ord.length) ord = Arrays.copyOf(ord, cnt * 2); ord[cnt++] = e; }
                for (int a = 0; a < cnt / 2; a++) { int x = ord[a]; ord[a] = ord[cnt - 1 - a]; ord[cnt - 1 - a] = x; }
                Ordena.indices(ord, cnt, f.alt);
                t.inicia(placas != null ? 0xFFFFFFFF : datos[origen + px0 + s / n], muestra);
                for (int a = 0; a < cnt; a++) { int e = ord[a]; t.apila(muestra, f.c, e * N, f.q[e], f.cb[e]); }
                if (placas == null) t.acumula(muestra, pixel, s / n * Modelo.PIXEL);
                else for (int i = 0; i < N; i++) placas[i][(j * n + sub) * w * n + base + s] = (float) muestra[i];
            }
        }
        if (placas == null) for (int i = 0; i < ancho; i++) datos[origen + px0 + i] = t.resuelve(pixel, i * Modelo.PIXEL, n * n, datos[origen + px0 + i]);
    }
}
