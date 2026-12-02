import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Estudio #86: suavizar las juntas del mapa de normales de {@link PruebaNormales}. La normal de la envolvente exacta es continua (G1: esfera,
 * cono tangente, esfera) pero la curvatura salta en las uniones (1/r en la esfera, 0 en la generatriz del cono) y el sombreado lo marca (bandas de
 * Mach). Tres variantes sobre la misma gota (radios 3 y 1, d = 5): (A) envolvente exacta con normales por diferencias finitas; (B) máximo suave
 * de las alturas de las esferas de la familia, H = h_max + ln(β Σ exp(β (h_s − h_max)) Δs) / β con β = 1/(0,15 R1); (C) normales exactas
 * desenfocadas con un núcleo gaussiano de σ = 0,15 R1 solo dentro de la gota (convolución normalizada). Mide la intensidad del sombreado: máximo
 * del |laplaciano| de la luminancia, en la gota sin los 12 px del borde. Escribe {@code normales_suaves.png}.
 */
public class PruebaNormalesSuaves {
    static final double X1 = PruebaRuidoCosturas.X1, Y0 = PruebaRuidoCosturas.Y0, R1 = PruebaRuidoCosturas.R1, R2 = PruebaRuidoCosturas.R2, L = PruebaRuidoCosturas.L;
    static final int PW = PruebaRuidoCosturas.PW, PH = PruebaRuidoCosturas.PH;

    static double radio(double s) { return R1 + (R2 - R1) * s / L; }

    static double[] exacta(double px, double py) {
        double k = (R2 - R1) / L, xp = px - X1, yp = py - Y0;
        double s = Math.max(0, Math.min(L, (k * R1 + xp) / (1 - k * k))), r = R1 + k * s;
        double h = Math.sqrt(Math.max(0, r * r - (xp - s) * (xp - s) - yp * yp));
        return new double[] { (xp - s) / r, yp / r, h / r, h };
    }

    static double alturaExacta(double px, double py) { return exacta(px, py)[3]; }

    static double alturaSuave(double px, double py, double beta) {
        double xp = px - X1, yp = py - Y0, ds = 0.5, hmax = 0;
        int n = (int) (L / ds);
        double[] h = new double[n + 1];
        for (int i = 0; i <= n; i++) { double s = i * ds, r = radio(s); h[i] = Math.sqrt(Math.max(0, r * r - (xp - s) * (xp - s) - yp * yp)); hmax = Math.max(hmax, h[i]); }
        if (hmax <= 0) return 0;
        double sum = 0; for (int i = 0; i <= n; i++) sum += Math.exp(beta * (h[i] - hmax)) * ds;
        return hmax + Math.log(Math.max(1e-12, beta * sum)) / beta;
    }

    static double[] desdeAltura(double[][] H, int x, int y) {
        double hx = (H[y][x + 1] - H[y][x - 1]) / 2, hy = (H[y + 1][x] - H[y - 1][x]) / 2, n = Math.sqrt(hx * hx + hy * hy + 1);
        return new double[] { -hx / n, -hy / n, 1 / n };
    }

    static double lum(double[] n) {
        double[] l = { -0.5, -0.6, 0.62 }; double ln = Math.sqrt(l[0] * l[0] + l[1] * l[1] + l[2] * l[2]);
        return 0.12 + 0.88 * Math.max(0, (n[0] * l[0] + n[1] * l[1] + n[2] * l[2]) / ln);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        Opciones op = Opciones.POR_DEFECTO;
        Gota gota = Gota.lineal(new Point2D.Double(X1, Y0), R1, new Point2D.Double(PruebaRuidoCosturas.X2, Y0), R2, Perfil.recto());
        boolean[][] dentro = new boolean[PH][PW];
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            boolean[] in = { false };
            op.solape().capas(gota, Coordenadas.de(gota, op), x + 0.5, y + 0.5, capa -> { if (capa.cobertura() >= 0.5) in[0] = true; });
            dentro[y][x] = in[0];
        }
        double beta = 1 / (0.15 * R1);
        double[][] HA = new double[PH][PW], HB = new double[PH][PW];
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) { HA[y][x] = alturaExacta(x + 0.5, y + 0.5); HB[y][x] = alturaSuave(x + 0.5, y + 0.5, beta); }
        double[][][] nA = new double[PH][PW][], nB = new double[PH][PW][], nC = new double[PH][PW][];
        for (int y = 1; y < PH - 1; y++) for (int x = 1; x < PW - 1; x++) { if (!dentro[y][x]) continue; nA[y][x] = desdeAltura(HA, x, y); nB[y][x] = desdeAltura(HB, x, y); }
        // C: desenfoque gaussiano de las normales exactas, solo dentro de la gota (convolución normalizada)
        double sig = 0.15 * R1; int rad = (int) Math.ceil(3 * sig);
        double[] k = new double[2 * rad + 1]; for (int i = -rad; i <= rad; i++) k[i + rad] = Math.exp(-i * i / (2 * sig * sig));
        double[][][] e = new double[PH][PW][], t = new double[PH][PW][];
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) if (dentro[y][x]) { double[] a = exacta(x + 0.5, y + 0.5); e[y][x] = new double[] { a[0], a[1], a[2] }; }
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            if (!dentro[y][x]) continue;
            double[] s = new double[4];
            for (int i = -rad; i <= rad; i++) { int xx = x + i; if (xx < 0 || xx >= PW || e[y][xx] == null) continue; double w = k[i + rad]; for (int c = 0; c < 3; c++) s[c] += w * e[y][xx][c]; s[3] += w; }
            t[y][x] = new double[] { s[0] / s[3], s[1] / s[3], s[2] / s[3], s[3] };
        }
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            if (!dentro[y][x]) continue;
            double[] s = new double[4];
            for (int j = -rad; j <= rad; j++) { int yy = y + j; if (yy < 0 || yy >= PH || t[yy][x] == null) continue; double w = k[j + rad] * t[yy][x][3]; for (int c = 0; c < 3; c++) s[c] += w * t[yy][x][c]; s[3] += w; }
            double n = Math.sqrt(s[0] * s[0] + s[1] * s[1] + s[2] * s[2]);
            nC[y][x] = new double[] { s[0] / n, s[1] / n, s[2] / n };
        }
        double[][][][] N = { nA, nB, nC };
        String[] et = { "A. envolvente exacta", "B. máximo suave de las esferas", "C. normales exactas desenfocadas" };
        BufferedImage out = new BufferedImage(3 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics(); g.setColor(new Color(0xF5F1E8)); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        for (int v = 0; v < 3; v++) {
            double[][] I = new double[PH][PW]; double[][] lap = new double[PH][PW]; double mx = 0, sum = 0; long cnt = 0;
            for (int y = 1; y < PH - 1; y++) for (int x = 1; x < PW - 1; x++) if (N[v][y][x] != null) I[y][x] = lum(N[v][y][x]);
            for (int y = 13; y < PH - 13; y++) for (int x = 13; x < PW - 13; x++) {
                boolean ok = true; for (int dy = -12; dy <= 12 && ok; dy += 12) for (int dx = -12; dx <= 12; dx += 12) if (!dentro[y + dy][x + dx] || N[v][y + dy][x + dx] == null) ok = false;
                for (int dy = -2; dy <= 2 && ok; dy++) for (int dx = -2; dx <= 2; dx++) { double[] q = N[v][y + dy][x + dx]; if (q == null || -0.5 * q[0] - 0.6 * q[1] + 0.62 * q[2] < 0.02) { ok = false; break; } }   // sin el terminador (donde N·L se recorta a 0)
                if (!ok) continue;
                lap[y][x] = Math.abs(I[y][x - 1] + I[y][x + 1] + I[y - 1][x] + I[y + 1][x] - 4 * I[y][x]); mx = Math.max(mx, lap[y][x]); sum += lap[y][x]; cnt++;
            }
            System.out.printf("%-34s |laplaciano| de la luminancia: máximo %.4f, media %.5f%n", et[v], mx, sum / cnt);
            for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
                if (N[v][y][x] == null) continue;
                int gr = (int) Math.round(255 * Math.min(1, I[y][x])); out.setRGB(v * PW + x, y, gr << 16 | gr << 8 | gr);
                int l2 = 255 - (int) Math.min(255, lap[y][x] * 255 / 0.01); out.setRGB(v * PW + x, PH + y, l2 << 16 | l2 << 8 | l2);
            }
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        for (int v = 0; v < 3; v++) { g.drawString(et[v] + " (sombreado)", v * PW + 8, 16); g.drawString("|laplaciano| del sombreado (donde se ve la junta)", v * PW + 8, PH + 16); }
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "normales_suaves.png"));
    }
}
