import color.Relleno;
import geometria.GeomGota;
import geometria.Perfil;
import pintado.Exporta;
import pintado.Plotter;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.file.Path;
import java.util.Random;

/**
 * Lámina libre de Claude, segunda de puntillismo: un bosque de noche con luciérnagas. Mejora la técnica de
 * {@code Puntillismo}: el tamaño del punto ya no es fijo sino que depende del contraste local del campo de color
 * (puntos grandes en las zonas lisas, pequeños en los bordes de los troncos y en los halos), y hay una tercera pasada
 * solo en los bordes, que los afina sin llenar de puntos lo demás. Los puntos se pintan de menos a más luminosos,
 * para que la luz de las luciérnagas quede siempre encima. Semilla fija; escribe su PNG (con {@code Exporta}).
 */
public class L20261210_Luciernagas_by_Claude {
    static final int W = 800, H = 800;
    static final int NOCHE = 0xFF0B1630, VERDE = 0xFF123B36, BRUMA = 0xFF4E7F86, LUNA = 0xFFE9F2E0, TRONCO = 0xFF070D14, LUZ = 0xFFD8FF4A;

    static int mezcla(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    static double lum(int c) { return (0.3 * ((c >> 16) & 255) + 0.59 * ((c >> 8) & 255) + 0.11 * (c & 255)) / 255; }

    // troncos: x en la base, inclinación, grosor y profundidad (0 lejos, 1 cerca)
    record Tronco(double x, double incl, double ancho, double prof) {}
    static final Tronco[] TRONCOS;
    static final double[][] LUCES;                                  // x, y, intensidad
    static {
        Random r = new Random(7);
        TRONCOS = new Tronco[16];
        for (int i = 0; i < TRONCOS.length; i++) {
            double prof = i < 9 ? r.nextDouble() * 0.4 : 0.55 + r.nextDouble() * 0.45;
            double tx = 20 + r.nextDouble() * 760; if (Math.abs(tx - 330) < 55) tx += 120;
            TRONCOS[i] = new Tronco(tx, (r.nextDouble() - 0.5) * 0.12, 8 + 46 * prof, prof);
        }
        LUCES = new double[34][3];
        for (double[] l : LUCES) { l[0] = 40 + r.nextDouble() * 720; l[1] = 300 + r.nextDouble() * 400; l[2] = 0.5 + r.nextDouble() * 0.5; }
    }

    static int campo(double x, double y) {
        double t = y / H;
        int c = mezcla(NOCHE, VERDE, t * t * 1.2);
        double d = Math.hypot(x - 330, y - 130);
        c = mezcla(c, LUNA, 0.9 * Math.exp(-Math.pow(d / 46, 4)));                       // disco de luna
        c = mezcla(c, BRUMA, 0.5 * Math.exp(-d / 190));                                  // su resplandor
        c = mezcla(c, BRUMA, 0.6 * Math.exp(-Math.pow((y - 640) / 110, 2)));              // bruma baja
        for (Tronco k : TRONCOS) {
            double cx = k.x + k.incl * (y - H), semi = k.ancho * (1 - 0.2 * (1 - y / H)) / 2;
            double u = (x - cx) / semi;
            if (Math.abs(u) < 1) {
                int tc = mezcla(TRONCO, 0xFF1D3640, 0.5 * (1 - k.prof) + 0.35 * Math.max(0, -u));   // borde iluminado por la luna a la izquierda
                c = mezcla(c, tc, 0.55 + 0.45 * k.prof);
            }
        }
        for (double[] l : LUCES) {
            double dd = Math.hypot(x - l[0], y - l[1]);
            c = mezcla(c, LUZ, Math.min(1, l[2] * (1.4 * Math.exp(-Math.pow(dd / 5, 2)) + 0.5 * Math.exp(-dd / 24))));
        }
        return c;
    }

    static double contraste(double x, double y) {
        double e = 3;
        return Math.abs(lum(campo(x + e, y)) - lum(campo(x - e, y))) + Math.abs(lum(campo(x, y + e)) - lum(campo(x, y - e)));
    }

    static int vibra(int c, Random rnd) {
        double p = rnd.nextDouble();
        if (p < 0.10) return mezcla(c, 0xFF3AA0A0, 0.25);
        if (p < 0.20) return mezcla(c, 0xFF6A4FA8, 0.25);
        return mezcla(c, rnd.nextBoolean() ? 0xFFFFFFFF : 0xFF000000, 0.08 * rnd.nextDouble());
    }

    record Punto(double x, double y, double r, double largo, double ang, int argb, double lum) {}

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        java.util.Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), 0xFF05080F);
        Plotter p = Plotter.raster(im);
        Random rnd = new Random(20261210 + 1);
        java.util.List<Punto> pts = new java.util.ArrayList<>();
        final double[] paso = { 8.5, 6.0, 4.0 };
        for (int pasada = 0; pasada < 3; pasada++) {
            double s = paso[pasada];
            for (double y = 0; y < H + s; y += s * 0.866) {
                int fila = (int) Math.round(y / (s * 0.866));
                for (double x = (fila % 2) * s / 2; x < W + s; x += s) {
                    double px = x + (rnd.nextDouble() - 0.5) * s * 0.55, py = y + (rnd.nextDouble() - 0.5) * s * 0.55;
                    if (px < 0 || px >= W || py < 0 || py >= H) continue;
                    double k = contraste(px, py);
                    if (pasada == 2 && k < 0.05) continue;                           // la tercera solo afina bordes
                    double r = s * 0.55 / (1 + 6 * k) * (0.8 + 0.4 * rnd.nextDouble());
                    r = Math.max(1.1, r);
                    int c = vibra(campo(px, py), rnd);
                    pts.add(new Punto(px, py, r, r * 0.4 * rnd.nextDouble(), rnd.nextDouble() * Math.PI, c, lum(c)));
                }
            }
        }
        pts.sort(java.util.Comparator.comparingDouble(Punto::lum));
        for (Punto q : pts) {
            double dx = Math.cos(q.ang()) * q.largo() / 2, dy = Math.sin(q.ang()) * q.largo() / 2;
            p.plot(GeomGota.lineal(new Point2D.Double(q.x() - dx, q.y() - dy), q.r(), new Point2D.Double(q.x() + dx, q.y() + dy), q.r(), Perfil.recto()), Relleno.solido(q.argb()));
        }
        return im;
    }

    public static void main(String[] args) throws Exception {
        Path salidaPng = Exporta.imagen(L20261210_Luciernagas_by_Claude.class, dibuja(), args);
        System.out.println(salidaPng);
    }
}
