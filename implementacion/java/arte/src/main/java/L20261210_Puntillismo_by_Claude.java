import geometria.GeomGota;
import geometria.Perfil;
import pintado.Exporta;
import pintado.Plotter;
import color.Relleno;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.file.Path;
import java.util.Random;

/**
 * Lámina libre de Claude, a partir de una frase de Samuel sobre las escenas sintéticas del banco de rendimiento
 * ("muchas gotas pequeñas, puro puntillismo"): un atardecer sobre un lago hecho solo de puntos. No hay ningún trazo
 * continuo: cada punto es una gota diminuta (casi un disco, en el agua algo alargada en horizontal) con el color del
 * campo en ese lugar, y el ojo hace la mezcla. Como en el puntillismo, los colores no se mezclan en la paleta sino al
 * mirar: de vez en cuando un punto toma el color de una zona vecina o el complementario, y todo vibra un poco.
 * La semilla es fija, así que la lámina es reproducible. Escribe su PNG (con {@code Exporta}).
 */
public class L20261210_Puntillismo_by_Claude {
    static final int W = 800, H = 800, HORIZONTE = 470;
    static final double SOL_X = 520, SOL_Y = 450, SOL_R = 64;

    // ---- color ----------------------------------------------------------------------------------------------
    static int mezcla(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    static final int ZENIT = 0xFF1B2A6B, ALTO = 0xFF5B3F9A, MEDIO = 0xFFD2507A, BAJO = 0xFFFF9A3C, HALO = 0xFFFFE08A, SOL = 0xFFFFF6C8;
    static final int LEJANA = 0xFF7A4A94, CERCANA = 0xFF1F3A5A, ORILLA = 0xFF14243C;

    /** Altura del perfil de las dos cadenas montañosas en la columna x (en píxeles sobre el horizonte). */
    static double lejana(double x) { return 52 + 26 * Math.sin(x * 0.011 + 1.0) + 14 * Math.sin(x * 0.037 + 2.0) + 6 * Math.sin(x * 0.09); }
    static double cercana(double x) { return 24 + 18 * Math.sin(x * 0.017 + 4.0) + 9 * Math.sin(x * 0.05 + 0.5) + 4 * Math.sin(x * 0.13); }

    static int cielo(double x, double y) {
        double t = y / HORIZONTE;                                   // 0 arriba, 1 en el horizonte
        int c = t < 0.45 ? mezcla(ZENIT, ALTO, t / 0.45) : t < 0.8 ? mezcla(ALTO, MEDIO, (t - 0.45) / 0.35) : mezcla(MEDIO, BAJO, (t - 0.8) / 0.2);
        double d = Math.hypot(x - SOL_X, (y - SOL_Y) * 1.15);
        if (d < SOL_R) return mezcla(SOL, HALO, d / SOL_R);
        return mezcla(c, HALO, Math.exp(-(d - SOL_R) / 90) * 0.85);
    }

    /** El color "verdadero" del campo en (x, y), antes de convertirlo en puntos. */
    static int campo(double x, double y) {
        if (y < HORIZONTE) {
            if (y > HORIZONTE - cercana(x)) return mezcla(CERCANA, ORILLA, (y - (HORIZONTE - cercana(x))) / 30);
            if (y > HORIZONTE - lejana(x)) return mezcla(LEJANA, cielo(x, HORIZONTE - 2), 0.35 + 0.5 * (y - (HORIZONTE - lejana(x))) / lejana(x));
            return cielo(x, y);
        }
        // agua: el cielo reflejado, con ondas que lo rompen y una columna de luz bajo el sol
        double yr = 2 * HORIZONTE - y;                             // fila reflejada
        double onda = 5 * Math.sin(y * 0.55 + x * 0.012) + 3 * Math.sin(y * 1.3 - x * 0.02);
        int c = campo(x + onda * 1.5, Math.min(HORIZONTE - 1, yr + onda * 0.4));
        c = mezcla(c, 0xFF10203A, 0.25 + 0.35 * (y - HORIZONTE) / (H - HORIZONTE));
        double luz = Math.exp(-Math.pow((x - SOL_X + onda * 3) / (30 + 0.12 * (y - HORIZONTE)), 2)) * Math.exp(-(y - HORIZONTE) / 170.0);
        return mezcla(c, HALO, luz * (0.55 + 0.25 * Math.sin(y * 0.9)));
    }

    /** Un punto de la paleta vecina o complementaria, para que los colores se mezclen en el ojo y no en el punto. */
    static int vibra(int c, Random rnd) {
        double p = rnd.nextDouble();
        if (p < 0.12) return mezcla(c, 0xFFFFFFFF - (c & 0xFFFFFF) | 0xFF000000, 0.28);       // complementario suave
        if (p < 0.30) return mezcla(c, rnd.nextBoolean() ? 0xFFFFC060 : 0xFF3A56B0, 0.3);     // cálido o frío
        return mezcla(c, rnd.nextBoolean() ? 0xFFFFFFFF : 0xFF000000, 0.10 * rnd.nextDouble());
    }

    // ---- dibujo ---------------------------------------------------------------------------------------------
    static void punto(Plotter p, double x, double y, double r, double largo, double ang, int argb) {
        double dx = Math.cos(ang) * largo / 2, dy = Math.sin(ang) * largo / 2;
        p.plot(GeomGota.lineal(new Point2D.Double(x - dx, y - dy), r, new Point2D.Double(x + dx, y + dy), r, Perfil.recto()), Relleno.solido(argb));
    }

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        java.util.Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), 0xFFF4EBDD);   // papel: el blanco asoma entre los puntos
        Plotter p = Plotter.raster(im);
        Random rnd = new Random(20261210);
        // dos pasadas: puntos grandes y separados, y encima otros menores que rellenan; así el papel asoma y la imagen respira
        final double[] paso = { 9.0, 6.5 }, radio = { 4.6, 3.2 };
        for (int pasada = 0; pasada < 2; pasada++) {
            for (double y = 0; y < H + paso[pasada]; y += paso[pasada] * 0.866) {
                int fila = (int) Math.round(y / (paso[pasada] * 0.866));
                for (double x = (fila % 2) * paso[pasada] / 2; x < W + paso[pasada]; x += paso[pasada]) {
                    double px = x + (rnd.nextDouble() - 0.5) * paso[pasada] * 0.5, py = y + (rnd.nextDouble() - 0.5) * paso[pasada] * 0.5;
                    if (px < 0 || px >= W || py < 0 || py >= H) continue;
                    boolean agua = py > HORIZONTE;
                    double r = radio[pasada] * (0.75 + 0.5 * rnd.nextDouble());
                    double largo = agua ? r * (1.5 + 3 * rnd.nextDouble()) : r * 0.3 * rnd.nextDouble();
                    double ang = agua ? (rnd.nextDouble() - 0.5) * 0.12 : rnd.nextDouble() * Math.PI;
                    punto(p, px, py, r, largo, ang, vibra(campo(px, py), rnd));
                }
            }
        }
        return im;
    }

    public static void main(String[] args) throws Exception {
        Path salidaPng = Exporta.imagen(L20261210_Puntillismo_by_Claude.class, dibuja(), args);
        System.out.println(salidaPng);
    }
}
