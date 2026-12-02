import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Estudio #86: igualar el tamaño de grano y la amplitud de los dos ruidos de {@link PruebaRuidoSimplex} para compararlos de forma justa.
 * Grano = distancia a la que la autocorrelación del campo (en [0, 1], 512 × 512 muestras de 1 px, longitud de onda 30) baja a 0,5, media de
 * cuatro direcciones (0°, 45°, 90°, 135°). Como el campo escala de forma lineal con la longitud de onda, la del simplex se corrige por el cociente
 * de granos; la amplitud se iguala después con una transformación afín (media y desviación típica del cuadrado). Escribe {@code ruido_grano.png}
 * e imprime los valores antes y después.
 */
public class PruebaRuidoGrano {
    public static final int N = 512;
    static final double LAMBDA = 30;

    static double[][] campo(PruebaRuidoGota.Ruido r, double lambda) {
        double[][] f = new double[N][N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) f[y][x] = r.fbm(x + 1000.5, y + 1000.5, lambda);
        return f;
    }

    public static double media(double[][] f) { double s = 0; for (double[] r : f) for (double v : r) s += v; return s / (N * N); }
    public static double desv(double[][] f, double m) { double s = 0; for (double[] r : f) for (double v : r) s += (v - m) * (v - m); return Math.sqrt(s / (N * N)); }

    /** Distancia a la que la autocorrelación normalizada baja a 0,5, media de 4 direcciones. */
    public static double grano(double[][] f) {
        double m = media(f), var = Math.pow(desv(f, m), 2), tot = 0;
        int[][] dir = { { 1, 0 }, { 0, 1 }, { 1, 1 }, { 1, -1 } };
        for (int[] d : dir) {
            double prev = 1, paso = Math.hypot(d[0], d[1]), cruce = -1;
            for (int k = 1; k < 120; k++) {
                double s = 0; long c = 0;
                for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
                    int x2 = x + k * d[0], y2 = y + k * d[1];
                    if (x2 < 0 || x2 >= N || y2 < 0 || y2 >= N) continue;
                    s += (f[y][x] - m) * (f[y2][x2] - m); c++;
                }
                double r = s / c / var;
                if (r <= 0.5) { cruce = ((k - 1) + (prev - 0.5) / (prev - r)) * paso; break; }
                prev = r;
            }
            tot += cruce;
        }
        return tot / dir.length;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        PruebaRuidoGota.Perlin pe = new PruebaRuidoGota.Perlin(86); PruebaRuidoSimplex.Simplex si = new PruebaRuidoSimplex.Simplex(86);
        double[][] fp = campo(pe, LAMBDA), fs = campo(si, LAMBDA);
        double gp = grano(fp), gs = grano(fs), mp = media(fp), ms = media(fs), sp = desv(fp, mp), ss = desv(fs, ms);
        System.out.printf("antes:   grano cuadrado %.2f px, simplex %.2f px; media %.3f / %.3f; desviación %.3f / %.3f%n", gp, gs, mp, ms, sp, ss);
        double lamS = LAMBDA * gp / gs;
        double[][] fs2 = campo(si, lamS);
        double gs2 = grano(fs2), ms2 = media(fs2), ss2 = desv(fs2, ms2);
        final double k = sp / ss2;
        System.out.printf("longitud de onda del simplex %.2f (en lugar de %.0f); grano %.2f px; desviación %.3f → factor de amplitud %.3f%n", lamS, LAMBDA, gs2, ss2, k);
        PruebaRuidoGota.Ruido igualado = (x, y, l) -> Math.max(0, Math.min(1, mp + (si.fbm(x, y, l * gp / gs) - ms2) * k));
        double[][] fs3 = campo(igualado, LAMBDA);
        System.out.printf("después: grano %.2f px (cuadrado %.2f); media %.3f (%.3f); desviación %.3f (%.3f)%n", grano(fs3), gp, media(fs3), mp, desv(fs3, media(fs3)), sp);

        int PW = PruebaRuidoCosturas.PW, PH = 340;
        PruebaRuidoGota.Ruido[] rs = { pe, igualado };
        BufferedImage[] ims = new BufferedImage[4];
        for (int j = 0; j < 2; j++) {
            ims[j] = PruebaRuidoCosturas.panel(0, 1, rs[j]);
            BufferedImage a = PruebaRuidoCosturas.panel(1, 1, rs[j]), b = PruebaRuidoCosturas.panel(1, -1, rs[j]);
            ims[2 + j] = PruebaRuidoCosturas.mejor(ims[j], PruebaRuidoCosturas.panel(2, 1, rs[j]), new BufferedImage[] { a, b });
        }
        BufferedImage out = new BufferedImage(2 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        for (int i = 0; i < 4; i++) g.drawImage(PruebaRuidoSimplex.contraste(ims[i]), (i % 2) * PW, (i / 2) * PH, null);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        String[] et = { "cuadrado (Perlin), plano", "simplex con grano y amplitud iguales, plano", "cuadrado (Perlin), uv", "simplex igualado, uv" };
        for (int i = 0; i < 4; i++) g.drawString(et[i], (i % 2) * PW + 10, (i / 2) * PH + 16);
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "ruido_grano.png"));
    }
}
