import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.DoubleBinaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: ¿se percibe la rejilla del ruido cuadrado si las octavas no se giran bien? Compara {@link Ruido2D} (cuadrado) con giro 0°, 90°
 * (equivalente a 0° en la rejilla), 45° y 37°, y el simplex, con el campo y su espectro de potencia (FFT 256 × 256 con ventana de Hann). Una
 * rejilla cuadrada deja energía en los ejes del espectro; se mide el cociente entre la energía en sectores de ±15° alrededor de los ejes y
 * alrededor de las diagonales, en frecuencias medias (radio 8–48 de 128). 1 = sin dirección preferente. Escribe {@code ruido_giro.png}.
 */
public class PruebaRuidoGiro {
    static final int N = 256;

    static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1; for (; (j & bit) != 0; bit >>= 1) j ^= bit; j ^= bit;
            if (i < j) { double t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double a = -2 * Math.PI / len, wr = Math.cos(a), wi = Math.sin(a);
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int k = 0; k < len / 2; k++) {
                    int p = i + k, q = i + k + len / 2;
                    double xr = re[q] * cr - im[q] * ci, xi = re[q] * ci + im[q] * cr;
                    re[q] = re[p] - xr; im[q] = im[p] - xi; re[p] += xr; im[p] += xi;
                    double t = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = t;
                }
            }
        }
    }

    /** Espectro de potencia centrado, N × N. */
    static double[][] espectro(double[][] f) {
        double m = 0; for (double[] r : f) for (double v : r) m += v; m /= N * N;
        double[][] re = new double[N][N], im = new double[N][N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            double w = 0.25 * (1 - Math.cos(2 * Math.PI * x / (N - 1))) * (1 - Math.cos(2 * Math.PI * y / (N - 1)));
            re[y][x] = (f[y][x] - m) * w;
        }
        for (int y = 0; y < N; y++) fft(re[y], im[y]);
        double[] cr = new double[N], ci = new double[N];
        for (int x = 0; x < N; x++) { for (int y = 0; y < N; y++) { cr[y] = re[y][x]; ci[y] = im[y][x]; } fft(cr, ci); for (int y = 0; y < N; y++) { re[y][x] = cr[y]; im[y][x] = ci[y]; } }
        double[][] p = new double[N][N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) p[(y + N / 2) % N][(x + N / 2) % N] = re[y][x] * re[y][x] + im[y][x] * im[y][x];
        return p;
    }

    /** Cociente de energía media en sectores de ±15° de los ejes y de las diagonales, radio 8–48. */
    static double cociente(double[][] p) {
        double ej = 0, di = 0; long ne = 0, nd = 0;
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            double dx = x - N / 2, dy = y - N / 2, r = Math.hypot(dx, dy);
            if (r < 8 || r > 48) continue;
            double a = Math.toDegrees(Math.atan2(dy, dx)); a = ((a % 90) + 90) % 90;
            if (a < 15 || a > 75) { ej += p[y][x]; ne++; } else if (a > 30 && a < 60) { di += p[y][x]; nd++; }
        }
        return (ej / ne) / (di / nd);
    }

    static double[][] campo(DoubleBinaryOperator r) {
        double[][] f = new double[N][N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) f[y][x] = r.applyAsDouble(x + 1000.5, y + 1000.5);
        return f;
    }

    static int gris(double v) { int g = (int) Math.max(0, Math.min(255, v)); return g << 16 | g << 8 | g; }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        Ruido2D.Config cuad = Ruido2D.Config.por(Ruido2D.Tipo.CUADRADO, 30), simp = Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 30);
        Ruido2D.Config[] cs = { cuad.conOctavas(1), cuad.conGiro(0), cuad.conGiro(90), cuad.conGiro(45), cuad, simp };
        String[] et = { "cuadrado, 1 octava", "cuadrado, 4 oct., giro 0°", "cuadrado, giro 90°", "cuadrado, giro 45°", "cuadrado, giro 37°", "simplex, giro 37°" };
        double[][][] sp = new double[cs.length][][], f = new double[cs.length][][];
        for (int i = 0; i < cs.length; i++) {
            f[i] = campo(Ruido2D.crear(cs[i])); sp[i] = espectro(f[i]);
            System.out.printf("%-28s cociente ejes/diagonales %.2f%n", et[i], cociente(sp[i]));
        }
        // variación entre semillas: 12 semillas por configuración (media ± desviación típica del cociente)
        System.out.println("12 semillas:");
        for (int i = 0; i < cs.length; i++) {
            double sum = 0, sum2 = 0;
            for (int sd = 0; sd < 12; sd++) {
                Ruido2D.Config c = new Ruido2D.Config(cs[i].tipo(), 100 + sd, cs[i].longitudOnda(), cs[i].octavas(), cs[i].lacunaridad(), cs[i].ganancia(), cs[i].giro(), cs[i].igualar());
                double q = cociente(espectro(campo(Ruido2D.crear(c)))); sum += q; sum2 += q * q;
            }
            double m = sum / 12; System.out.printf("%-28s %.2f ± %.2f%n", et[i], m, Math.sqrt(Math.max(0, sum2 / 12 - m * m)));
        }
        int[] mostrar = { 1, 3, 4, 5 };
        BufferedImage out = new BufferedImage(mostrar.length * N, 2 * N + 24, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        for (int k = 0; k < mostrar.length; k++) {
            int i = mostrar[k]; double[][] ff = f[i], p = sp[i];
            double mn = 1, mx = 0; for (double[] r : ff) for (double v : r) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
            double lmax = 0; for (double[] r : p) for (double v : r) lmax = Math.max(lmax, Math.log10(v + 1e-12));
            for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
                out.setRGB(k * N + x, 24 + y, gris(255 * (ff[y][x] - mn) / (mx - mn)));
                out.setRGB(k * N + x, 24 + N + y, gris(255 * (Math.log10(p[y][x] + 1e-12) - (lmax - 5)) / 5));
            }
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        for (int k = 0; k < mostrar.length; k++) g.drawString(et[mostrar[k]], k * N + 6, 16);
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "ruido_giro.png"));
    }
}
