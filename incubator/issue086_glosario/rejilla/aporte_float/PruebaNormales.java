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
 * Estudio #86: mapa de normales de la gota vista como una superficie inflada: una semiesfera en cada centro y, entre ellas, la envolvente de las
 * esferas de la familia (superficie canal). Gota recta de referencia: radios 3 y 1, d = 5 (×45 px). Se comparan (1) la normal analítica de la
 * envolvente (para centros sobre un eje, c(s) = (s, 0), radio r(s) = R1 + k s: el máximo de sqrt(r(s)² − (x − s)² − y²) está en
 * s* = (k R1 + x) / (1 − k²) y, por el teorema de la envolvente, la normal es la de la esfera tocada: ((x − s*), y, h) / r(s*)) con (2) la normal de la
 * esfera de la familia que da la muestra del punto: (axial, lateral, √(1 − axial² − lateral²)). Escribe {@code normales.png} y el error angular por zona.
 */
public class PruebaNormales {
    static final double X1 = PruebaRuidoCosturas.X1, Y0 = PruebaRuidoCosturas.Y0, R1 = PruebaRuidoCosturas.R1, R2 = PruebaRuidoCosturas.R2, L = PruebaRuidoCosturas.L;
    static final int PW = PruebaRuidoCosturas.PW, PH = PruebaRuidoCosturas.PH;

    static double[] analitica(double x, double y) {
        double k = (R2 - R1) / L, xp = x - X1, yp = y - Y0;
        double s = Math.max(0, Math.min(L, (k * R1 + xp) / (1 - k * k))), r = R1 + k * s;
        double h = Math.sqrt(Math.max(0, r * r - (xp - s) * (xp - s) - yp * yp));
        return new double[] { (xp - s) / r, yp / r, h / r };
    }

    static int rgb(double[] n) { return 0xFF000000 | (int) Math.round(255 * (0.5 + 0.5 * n[0])) << 16 | (int) Math.round(255 * (0.5 + 0.5 * n[1])) << 8 | (int) Math.round(255 * (0.5 + 0.5 * n[2])); }
    static int sombreado(double[] n) {
        double[] l = { -0.5, -0.6, 0.62 }; double ln = Math.sqrt(l[0] * l[0] + l[1] * l[1] + l[2] * l[2]);
        double d = Math.max(0, (n[0] * l[0] + n[1] * l[1] + n[2] * l[2]) / ln), v = 0.12 + 0.88 * d;
        int g = (int) Math.round(255 * Math.min(1, v)); return 0xFF000000 | g << 16 | g << 8 | g;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        Opciones op = Opciones.POR_DEFECTO;
        Gota gota = Gota.lineal(new Point2D.Double(X1, Y0), R1, new Point2D.Double(PruebaRuidoCosturas.X2, Y0), R2, Perfil.recto());
        final var cortes = op.tira().cortes(gota); final double a1 = cortes.c1(), a3 = cortes.c3();
        BufferedImage[] im = new BufferedImage[6];
        for (int i = 0; i < 6; i++) { im[i] = new BufferedImage(PW, PH, BufferedImage.TYPE_INT_RGB); for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) im[i].setRGB(x, y, 0xF5F1E8); }
        double[] sum = new double[3], max = new double[3]; long[] cnt = new long[3];
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            final int fx = x, fy = y; final double px = x + 0.5, py = y + 0.5;
            double[][] res = new double[1][];
            int[] zona = { 1 };
            op.solape().capas(gota, Coordenadas.de(gota, op), px, py, capa -> {
                if (capa.cobertura() < 0.5) return;
                var uv = capa.punto().uv(); var m = capa.punto().muestra();
                double[] d = Coordenadas.discoTapa(uv, a1, a3);
                zona[0] = d == null ? 1 : (d[2] == 0 ? 0 : 2);
                double lat = m.lateral() * ((m.lateral() * (py - Y0) < 0) ? -1 : 1), ax = m.axial();
                res[0] = new double[] { ax, lat, Math.sqrt(Math.max(0, 1 - ax * ax - lat * lat)) };
            });
            if (res[0] == null) continue;
            double[] a = analitica(px, py), b = res[0];
            double dot = Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1] + a[2] * b[2])), err = Math.toDegrees(Math.acos(dot));
            sum[zona[0]] += err; max[zona[0]] = Math.max(max[zona[0]], err); cnt[zona[0]]++;
            int e = (int) Math.max(0, 255 - Math.min(255, 255 * err / 30));
            im[0].setRGB(fx, fy, rgb(a)); im[1].setRGB(fx, fy, rgb(b)); im[2].setRGB(fx, fy, e << 16 | e << 8 | e);
            im[3].setRGB(fx, fy, sombreado(a)); im[4].setRGB(fx, fy, sombreado(b)); int h = (int) Math.round(255 * a[2]); im[5].setRGB(fx, fy, h << 16 | h << 8 | h);
        }
        String[] nz = { "tapa 1 (r 3)", "cinta", "tapa 2 (r 1)" };
        for (int i = 0; i < 3; i++) System.out.printf("%-13s error angular medio %.2f°  máximo %.2f°  (%d píxeles)%n", nz[i], sum[i] / Math.max(1, cnt[i]), max[i], cnt[i]);
        BufferedImage out = new BufferedImage(3 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        String[] et = { "normales: envolvente de las esferas (analítica)", "normales: esfera de la muestra", "error angular (blanco = 0°, negro ≥ 30°)", "sombreado, analítica", "sombreado, muestra", "altura z / r (analítica)" };
        for (int i = 0; i < 6; i++) { g.drawImage(im[i], (i % 3) * PW, (i / 3) * PH, null); g.setColor(i == 5 || i == 3 || i == 4 || i == 2 ? Color.DARK_GRAY : Color.DARK_GRAY); g.drawString(et[i], (i % 3) * PW + 8, (i / 3) * PH + 16); }
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "normales.png"));
    }
}
