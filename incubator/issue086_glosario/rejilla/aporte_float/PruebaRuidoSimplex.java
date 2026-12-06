import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Estudio #86: ruido simplex 2D (rejilla triangular; Ken Perlin, 2001) frente al ruido de gradientes cuadrado de {@link PruebaRuidoGota}, con el
 * mismo generador de octavas (4, ×2,03, giro de 37°), la misma semilla y longitud de onda, sobre la gota de {@link PruebaRuidoCosturas}
 * (d = 5, radios 3 y 1), en coordenadas del plano y en uv. Implementación propia a partir del algoritmo descrito por Stefan Gustavson
 * («Simplex noise demystified», 2005): deformación de la rejilla con F2 = (√3 − 1)/2 y G2 = (3 − √3)/6, núcleo (0,5 − d²)⁴ y esquinas con
 * gradientes unitarios de ángulo aleatorio. Además mide la anisotropía de cada ruido de una octava. Escribe {@code ruido_simplex.png}.
 */
public class PruebaRuidoSimplex {
    static final class Simplex implements PruebaRuidoGota.Ruido {
        static final double F2 = 0.5 * (Math.sqrt(3) - 1), G2 = (3 - Math.sqrt(3)) / 6;
        final int[] p = new int[512];
        final double[] ang = new double[256];
        Simplex(long semilla) {
            Random r = new Random(semilla);
            int[] t = new int[256]; for (int i = 0; i < 256; i++) t[i] = i;
            for (int i = 255; i > 0; i--) { int j = r.nextInt(i + 1), a = t[i]; t[i] = t[j]; t[j] = a; }
            for (int i = 0; i < 512; i++) p[i] = t[i & 255];
            for (int i = 0; i < 256; i++) ang[i] = r.nextDouble() * 2 * Math.PI;
        }
        double esquina(int i, int j, double x, double y) {
            double t = 0.5 - x * x - y * y;
            if (t < 0) return 0;
            double a = ang[p[(p[i & 255] + j) & 255]];
            t *= t;
            return t * t * (Math.cos(a) * x + Math.sin(a) * y);
        }
        /** Una octava, aproximadamente en [−1, 1]. */
        double ruido(double x, double y) {
            double s = (x + y) * F2;
            int i = (int) Math.floor(x + s), j = (int) Math.floor(y + s);
            double t = (i + j) * G2, x0 = x - (i - t), y0 = y - (j - t);
            int i1 = x0 > y0 ? 1 : 0, j1 = 1 - i1;
            return 70 * (esquina(i, j, x0, y0) + esquina(i + i1, j + j1, x0 - i1 + G2, y0 - j1 + G2) + esquina(i + 1, j + 1, x0 - 1 + 2 * G2, y0 - 1 + 2 * G2));
        }
        @Override public double fbm(double x, double y, double longitudOnda) {
            double s = 0, amp = 1, tot = 0, f = 1 / longitudOnda;
            for (int o = 0; o < 4; o++) {
                double a = Math.toRadians(37 * o), c = Math.cos(a), sn = Math.sin(a);
                s += amp * ruido(f * (c * x - sn * y) + 17.3 * o, f * (sn * x + c * y) + 5.1 * o);
                tot += amp; amp *= 0.5; f *= 2.03;
            }
            return Math.max(0, Math.min(1, 0.5 + 0.5 * s / tot));
        }
    }

    /** Media de |n(p + h·d) − n(p)| en 16 direcciones, en unidades de celda; cociente máximo/mínimo = anisotropía (1 = isótropo). */
    static double[] direccional(java.util.function.DoubleBinaryOperator n) {
        Random r = new Random(5); int D = 16; double[] m = new double[D]; int N = 200000; double h = 0.2;
        for (int k = 0; k < N; k++) {
            double x = r.nextDouble() * 200, y = r.nextDouble() * 200, v = n.applyAsDouble(x, y);
            for (int d = 0; d < D; d++) { double a = Math.PI * d / D; m[d] += Math.abs(n.applyAsDouble(x + h * Math.cos(a), y + h * Math.sin(a)) - v); }
        }
        for (int d = 0; d < D; d++) m[d] /= N;
        return m;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        PruebaRuidoGota.Perlin pe = new PruebaRuidoGota.Perlin(86); Simplex si = new Simplex(86);
        for (Object[] o : new Object[][] { { "cuadrado (Perlin)", (java.util.function.DoubleBinaryOperator) pe::ruido }, { "simplex", (java.util.function.DoubleBinaryOperator) si::ruido } }) {
            double[] m = direccional((java.util.function.DoubleBinaryOperator) o[1]);
            double mn = 1e9, mx = 0; for (double v : m) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
            System.out.printf("%-18s una octava: variación en 16 direcciones, mínimo %.4f máximo %.4f cociente %.3f%n", o[0], mn, mx, mx / mn);
        }
        int PW = PruebaRuidoCosturas.PW, PH = 340;
        PruebaRuidoGota.Ruido[] rs = { pe, si };
        BufferedImage[] ims = new BufferedImage[4];
        for (int k = 0; k < 2; k++) {
            ims[k] = PruebaRuidoCosturas.panel(0, 1, rs[k]);
            BufferedImage a = PruebaRuidoCosturas.panel(1, 1, rs[k]), b = PruebaRuidoCosturas.panel(1, -1, rs[k]);
            ims[2 + k] = PruebaRuidoCosturas.mejor(ims[k], PruebaRuidoCosturas.panel(2, 1, rs[k]), new BufferedImage[] { a, b });
        }
        BufferedImage out = new BufferedImage(2 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        for (int i = 0; i < 4; i++) g.drawImage(contraste(ims[i]), (i % 2) * PW, (i / 2) * PH, null);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        String[] et = { "cuadrado (Perlin), plano", "simplex, plano", "cuadrado (Perlin), uv", "simplex, uv" };
        for (int i = 0; i < 4; i++) g.drawString(et[i], (i % 2) * PW + 10, (i / 2) * PH + 16);
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "ruido_simplex.png"));
    }

    /** Canal verde estirado entre los percentiles 1 y 99 de la gota (para ver el ruido sin el color). */
    static BufferedImage contraste(BufferedImage im) {
        int w = im.getWidth(), h = im.getHeight(); int[] g = new int[w * h]; boolean[] m = new boolean[w * h]; int[] hist = new int[256]; long n = 0;
        for (int y = 24; y < h; y++) for (int x = 0; x < w; x++) {
            int c = im.getRGB(x, y);
            if (Math.abs(((c >> 16) & 255) - 245) + Math.abs(((c >> 8) & 255) - 241) + Math.abs((c & 255) - 232) <= 30) continue;
            m[y * w + x] = true; g[y * w + x] = (c >> 8) & 255; hist[g[y * w + x]]++; n++;
        }
        int lo = 0, hi = 255; long acc = 0;
        for (int i = 0; i < 256; i++) { acc += hist[i]; if (acc >= n * 0.01) { lo = i; break; } }
        acc = 0; for (int i = 255; i >= 0; i--) { acc += hist[i]; if (acc >= n * 0.01) { hi = i; break; } }
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int v = m[y * w + x] ? (int) Math.max(0, Math.min(255, 255.0 * (g[y * w + x] - lo) / Math.max(1, hi - lo))) : 255;
            o.setRGB(x, y, v << 16 | v << 8 | v);
        }
        return o;
    }
}
