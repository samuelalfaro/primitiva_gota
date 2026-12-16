import color.Oklab;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.stream.IntStream;

/** Segundo paso de imprenta: estampa las placas C, M, Y, K sobre el papel, cada una con su desajuste. */
public final class Estampa {
    /** Desplazamiento en píxeles y giro en grados (alrededor del centro) de una placa. */
    public record Ajuste(double dx, double dy, double giro) {
        public static final Ajuste NINGUNO = new Ajuste(0, 0, 0);
    }

    /** Trama de puntos: paso en píxeles y ángulo en grados. */
    public record Trama(double paso, double angulo) {
        /** Los ángulos clásicos de C, M, Y, K. */
        public static Trama[] clasica(double paso) {
            return new Trama[] { new Trama(paso, 15), new Trama(paso, 75), new Trama(paso, 0), new Trama(paso, 45) };
        }

        /** ¿Hay tinta en (x, y) para una cantidad v? El área del punto es v; pasado el 50 % lo que se dibuja es el hueco. */
        boolean entinta(double x, double y, double v) {
            double g = Math.toRadians(angulo), a = (x * Math.cos(g) + y * Math.sin(g)) / paso, b = (y * Math.cos(g) - x * Math.sin(g)) / paso;
            a -= Math.floor(a); b -= Math.floor(b);
            if (v <= 0.5) return Math.PI * ((a - 0.5) * (a - 0.5) + (b - 0.5) * (b - 0.5)) < v;
            a = Math.min(a, 1 - a); b = Math.min(b, 1 - b);
            return Math.PI * (a * a + b * b) >= 1 - v;
        }
    }

    public static void cmyk(float[][] placas, int n, BufferedImage dst, Ajuste... ajustes) { cmyk(placas, n, dst, null, ajustes); }

    /**
     * Lo mismo que {@code cmyk}, pero sin pasar por RGB: la cobertura de tinta de cada placa en cada píxel (promedio de las n×n muestras
     * ya con trama y desajuste), en [0, 1]. Es lo que se escribe en un TIFF CMYK. No incluye el papel.
     */
    public static float[][] tintas(float[][] placas, int n, int w, int h, Trama[] tramas, Ajuste... ajustes) {
        final int W = w * n, H = h * n;
        final float[][] out = new float[4][w * h];
        IntStream.range(0, h).parallel().forEach(j -> {
            for (int i = 0; i < w; i++) {
                double[] suma = new double[4];
                for (int q = 0; q < n * n; q++) {
                    double x = i * n + q % n + 0.5 - W / 2.0, y = j * n + q / n + 0.5 - H / 2.0;
                    for (int k = 0; k < 4; k++) {
                        Ajuste a = ajustes[k];
                        double g = -Math.toRadians(a.giro()), px = x - a.dx() * n, py = y - a.dy() * n;
                        int u = (int) Math.floor(px * Math.cos(g) - py * Math.sin(g) + W / 2.0);
                        int v = (int) Math.floor(px * Math.sin(g) + py * Math.cos(g) + H / 2.0);
                        double t = u < 0 || v < 0 || u >= W || v >= H ? 0 : placas[k][v * W + u];
                        suma[k] += tramas != null ? (tramas[k].entinta((u + 0.5) / n, (v + 0.5) / n, t) ? 1 : 0) : t;
                    }
                }
                for (int k = 0; k < 4; k++) out[k][j * w + i] = (float) (suma[k] / (n * n));
            }
        });
        return out;
    }

    /** Las tintas son transparentes: multiplican el color del papel. Se promedian las n×n muestras en lineal. */
    public static void cmyk(float[][] placas, int n, BufferedImage dst, Trama[] tramas, Ajuste... ajustes) {
        final int w = dst.getWidth(), h = dst.getHeight(), W = w * n, H = h * n;
        final int[] datos = ((DataBufferInt) dst.getRaster().getDataBuffer()).getData();
        IntStream.range(0, h).parallel().forEach(j -> {
            double[] tinta = new double[4], rgb = new double[3];
            for (int i = 0; i < w; i++) {
                int papel = datos[j * w + i];
                java.util.Arrays.fill(rgb, 0);
                for (int q = 0; q < n * n; q++) {
                    double x = i * n + q % n + 0.5 - W / 2.0, y = j * n + q / n + 0.5 - H / 2.0;
                    for (int k = 0; k < 4; k++) {
                        Ajuste a = ajustes[k];
                        double g = -Math.toRadians(a.giro()), px = x - a.dx() * n, py = y - a.dy() * n;
                        int u = (int) Math.floor(px * Math.cos(g) - py * Math.sin(g) + W / 2.0);
                        int v = (int) Math.floor(px * Math.sin(g) + py * Math.cos(g) + H / 2.0);
                        tinta[k] = u < 0 || v < 0 || u >= W || v >= H ? 0 : placas[k][v * W + u];
                        // la trama va grabada en la placa: se mueve y gira con ella
                        if (tramas != null) tinta[k] = tramas[k].entinta((u + 0.5) / n, (v + 0.5) / n, tinta[k]) ? 1 : 0;
                    }
                    for (int ch = 0; ch < 3; ch++)
                        rgb[ch] += Oklab.lin(((papel >> (16 - 8 * ch)) & 255) / 255.0 * (1 - tinta[ch]) * (1 - tinta[3]));
                }
                int argb = 0xFF000000;
                for (int ch = 0; ch < 3; ch++)
                    argb |= (int) Math.round(Modelo.c01(Oklab.gam(rgb[ch] / (n * n))) * 255) << (16 - 8 * ch);
                datos[j * w + i] = argb;
            }
        });
    }

    /**
     * Duotono: dos placas (una por tinta), cada una con su trama y su desajuste, que se estampan como tintas transparentes y se
     * expresan en CMYK mediante la «receta» de cada tinta (su cobertura de C, M, Y, K a plena carga). Devuelve la cobertura CMYK por píxel.
     */
    public static float[][] duotono(float[][] placas, int n, int w, int h, Trama[] tramas, Ajuste[] ajustes, float[] recetaA, float[] recetaB) {
        final int W = w * n, H = h * n;
        final float[][] out = new float[4][w * h];
        final float[][] receta = { recetaA, recetaB };
        IntStream.range(0, h).parallel().forEach(j -> {
            for (int i = 0; i < w; i++) {
                double[] suma = new double[4];
                for (int q = 0; q < n * n; q++) {
                    double x = i * n + q % n + 0.5 - W / 2.0, y = j * n + q / n + 0.5 - H / 2.0;
                    double[] punto = new double[2];
                    for (int k = 0; k < 2; k++) {
                        Ajuste a = ajustes[k];
                        double g = -Math.toRadians(a.giro()), px = x - a.dx() * n, py = y - a.dy() * n;
                        int u = (int) Math.floor(px * Math.cos(g) - py * Math.sin(g) + W / 2.0);
                        int v = (int) Math.floor(px * Math.sin(g) + py * Math.cos(g) + H / 2.0);
                        double t = u < 0 || v < 0 || u >= W || v >= H ? 0 : placas[k][v * W + u];
                        punto[k] = tramas != null ? (tramas[k].entinta((u + 0.5) / n, (v + 0.5) / n, t) ? 1 : 0) : t;
                    }
                    for (int c = 0; c < 4; c++) suma[c] += 1 - (1 - punto[0] * receta[0][c]) * (1 - punto[1] * receta[1][c]);
                }
                for (int c = 0; c < 4; c++) out[c][j * w + i] = (float) (suma[c] / (n * n));
            }
        });
        return out;
    }
}
