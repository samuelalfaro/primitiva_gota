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

    /** Las tintas son transparentes: multiplican el color del papel. Se promedian las n×n muestras en lineal. */
    public static void cmyk(float[][] placas, int n, BufferedImage dst, Ajuste... ajustes) {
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
}
