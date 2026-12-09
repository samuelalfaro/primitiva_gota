import espectral.PruebaCarga;
import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import espectral.AporteE;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import espectral.Carga;
import espectral.PruebaEspesorTrazo;
import pintado.Rejilla;
import espectral.RejillaE;
import pintado.Exporta;

/**
 * L20261203_Helecho_by_Vibe — lámina botánica de un helecho, para estrenar la espina con color del punto 2 de #86 (issue #106): aquí la corrección
 * de Coons trabaja de verdad, porque la espina no imita a los centros. En cada pinnula la nervadura es una carga oscura (más azul y rojo que
 * el limbo) que vive solo en el eje: la espina coincide con los centros en v = 0 y v = 1 (lo que exige la validación nueva) y se oscurece en
 * medio, así que el centro de la hoja se pinta más oscuro y más grueso que los bordes. El verde sale de la mezcla azul + amarillo; el pardo
 * del suelo y de los tallos, de añadir rojo. Los crosorrones (tallos jóvenes) son espirales que se cierran, trazadas a trozos con radio y
 * espesor decrecientes. Solo tres pigmentos más el papel; mezcla por volumen. Primer intento, sin retoques. Escribe su PNG (con {@code Exporta}).
 */
public class L20261203_Helecho_by_Vibe {
    static final int W = 960, H = 680, FONDO = 0xFFF5F1E8;
    static final Carga.Pigmento[] P = PruebaCarga.P;
    /** Nervadura y tallos: pardo verdoso oscuro. */
    static final double[] OSCURO = { 0.42, 0.16, 0.24 };

    static AporteE.Degradado carga(double[] w, DoubleUnaryOperator esp) { return Carga.carga(P, w, Carga.Concentracion.VOLUMEN, esp); }

    static DoubleUnaryOperator pulso(double e, double q) { return v -> e * Math.pow(Math.sin(Math.PI * v), q); }

    static DoubleUnaryOperator agota(double a, double b) { return v -> b + (a - b) * Math.pow(1 - v, 1.4); }

    /** Radios: carga constante (o con rayas, más azul donde la raya es profunda) con el espesor que cae hacia el borde. */
    static AporteE.Degradado radial(double[] w, double ec, boolean cerdas, long semilla) {
        if (!cerdas) return carga(w, x -> ec * (1 - 0.65 * x * x));
        double[] k = PruebaEspesorTrazo.ruido(30, semilla);
        return Carga.carga(P, x -> {
            double d = 0.35 * x * (1 - PruebaEspesorTrazo.v1(k, 22 * x)) * 0.95;
            return new double[] { Math.max(0, w[0] + d), Math.max(0, w[1] - d), w[2] };
        }, Carga.Concentracion.VOLUMEN, x -> ec * (1 - 0.65 * x * x) * (1 - x * (1 - PruebaEspesorTrazo.v1(k, 22 * x)) * 0.95));
    }

    static Gota curva(Point2D c1, double r1, Vec v1, Point2D c2, double r2, Vec v2) { return Gota.curva(c1, r1, v1, c2, r2, v2, Perfil.recto()); }

    static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    static Point2D.Double bez(Point2D c1, Vec v1, Point2D c2, Vec v2, double t) {
        double u = 1 - t;
        return new Point2D.Double(u * u * u * c1.getX() + 3 * u * u * t * (c1.getX() + v1.x()) + 3 * u * t * t * (c2.getX() + v2.x()) + t * t * t * c2.getX(),
                                  u * u * u * c1.getY() + 3 * u * u * t * (c1.getY() + v1.y()) + 3 * u * t * t * (c2.getY() + v2.y()) + t * t * t * c2.getY());
    }

    /** Derivada de la cúbica: la tangente del tallo, para colgar las pínnulas. */
    static double[] bezD(Point2D c1, Vec v1, Point2D c2, Vec v2, double t) {
        double u = 1 - t;
        return new double[] { 3 * (u * u * v1.x() + 2 * u * t * (c2.getX() + v2.x() - c1.getX() - v1.x()) - t * t * v2.x()),
                              3 * (u * u * v1.y() + 2 * u * t * (c2.getY() + v2.y() - c1.getY() - v1.y()) - t * t * v2.y()) };
    }

    /** Pincelada simple, sin espina: el color va de w1 a w2 por la mezcla de los radios. */
    static void pincel(RejillaE rj, Gota g, double[] w1, double[] w2, DoubleUnaryOperator ley, boolean cerdas, long semilla, double altura) {
        AporteE.Degradado r1 = radial(w1, ley.applyAsDouble(0), cerdas, semilla), r2 = radial(w2, ley.applyAsDouble(1), cerdas, semilla + 1);
        rj.aporta(AporteE.gota(g, r1, r1, r2, r2, altura, Opciones.POR_DEFECTO));
    }

    /**
     * Pínnula: hojita con nervadura. El limbo va de la carga w1 (base) a w2 (punta); la espina parte de w1, llega a w2 y en medio vira hacia
     * la carga oscura (nervadura), con espesor algo mayor. En v = 0 y v = 1 coincide con los centros: la corrección de Coons solo pinta el
     * centro de la hoja, que es justo lo que se ve en un helecho.
     */
    static void pinna(RejillaE rj, Random r, double x, double y, double ang, double largo, double esc, double[] w1, double[] w2, double e, double alt) {
        double dx = Math.cos(ang), dy = Math.sin(ang), nx = -dy, ny = dx, dobla = (r.nextDouble() - 0.5) * 0.5;
        Point2D.Double p1 = new Point2D.Double(x, y), p2 = new Point2D.Double(x + dx * largo, y + dy * largo + largo * 0.16);
        Gota g = curva(p1, 2.4 * esc, new Vec(dx * largo * 0.45 + nx * dobla * largo * 0.2, dy * largo * 0.45 + ny * dobla * largo * 0.2), p2, 0.5, new Vec(-dx * largo * 0.28, -dy * largo * 0.28));
        AporteE.Degradado n1 = carga(w1, xx -> e * (1 - 0.65 * xx * xx)), n2 = carga(w2, xx -> e * 0.55 * (1 - 0.65 * xx * xx));
        DoubleFunction<double[]> eje = v -> {
            double m = 0.62 * Math.pow(Math.sin(Math.PI * v), 1.6);
            double[] w = new double[3];
            for (int j = 0; j < 3; j++) w[j] = Math.max(0, (w1[j] + (w2[j] - w1[j]) * v) * (1 - m) + OSCURO[j] * m);
            return w;
        };
        AporteE.Degradado espina = Carga.carga(P, eje, Carga.Concentracion.VOLUMEN, v -> (e + (e * 0.55 - e) * v) * (1 + 0.5 * Math.pow(Math.sin(Math.PI * v), 2)));
        rj.aporta(AporteE.gota(g, n1, n1, espina, n2, n2, alt, Opciones.POR_DEFECTO));
    }

    /** Un frondo: tallo arqueado con pínnulas a ambos lados, largas en medio y cortas en la punta. */
    static void frondo(RejillaE rj, Random r, double x, double y, double dir, double largo, double arco, double esc, double[] wBase, double[] wTip, double e, double alt) {
        double dx = Math.cos(dir), dy = Math.sin(dir);
        Point2D.Double c1 = new Point2D.Double(x, y), c2 = new Point2D.Double(x + dx * largo, y + dy * largo);
        Vec v1 = new Vec((dx * Math.cos(arco) - dy * Math.sin(arco)) * largo * 0.45, (dx * Math.sin(arco) + dy * Math.cos(arco)) * largo * 0.45);
        Vec v2 = new Vec(-(dx * Math.cos(arco * 0.4) - dy * Math.sin(arco * 0.4)) * largo * 0.35, -(dx * Math.sin(arco * 0.4) + dy * Math.cos(arco * 0.4)) * largo * 0.35);
        pincel(rj, curva(c1, 3.2 * esc, v1, c2, 1.1 * esc, v2), OSCURO, new double[] { OSCURO[0] * 0.75, OSCURO[1] * 1.4, OSCURO[2] * 0.65 }, agota(0.1 + 0.14 * esc, 0.08), false, 0, alt);
        int n = Math.max(7, (int) (largo / (13 * esc)));
        for (int i = 1; i < n; i++) {
            double t = i / (double) n, tt = Math.min(1, t * 1.12);
            Point2D.Double p = bez(c1, v1, c2, v2, t);
            double[] d = bezD(c1, v1, c2, v2, t);
            double ang0 = Math.atan2(d[1], d[0]);
            double L = largo * 0.34 * Math.pow(Math.sin(Math.PI * tt), 0.6) * (0.85 + 0.3 * r.nextDouble());
            if (L < 4 * esc) continue;
            for (int lado = -1; lado <= 1; lado += 2) {
                double[] wa = new double[3], wb = new double[3];
                for (int j = 0; j < 3; j++) {
                    wa[j] = wBase[j] + (wTip[j] - wBase[j]) * t;
                    wb[j] = wa[j] * 0.5 + (j == 1 ? 0.42 : 0.03);
                }
                pinna(rj, r, p.x, p.y, ang0 + lado * (1.15 + 0.3 * r.nextDouble()), L * (lado == 1 ? 1 : 0.9 + 0.15 * r.nextDouble()), esc, wa, wb, e * (0.85 + 0.3 * r.nextDouble()), alt + t * 0.4);
            }
        }
    }

    /** Crosorrón: tallo joven que se enrosca; espiral que se cierra, trazada a trozos. */
    static void crosorron(RejillaE rj, Random r, double x, double y, double dir, double esc, double alt) {
        double[] w = { 0.22, 0.62, 0.04 };
        double th = dir, rad = 24 * esc, paso = Math.PI * 3.3;
        Point2D.Double c = new Point2D.Double(x + Math.cos(dir) * 48 * esc + Math.cos(dir + Math.PI / 2) * rad * 0.4, y + Math.sin(dir) * 48 * esc + Math.sin(dir + Math.PI / 2) * rad * 0.4);
        Point2D.Double prev = new Point2D.Double(c.x + Math.cos(th - paso / 12) * (rad * 1.25 + 1.5 * esc), c.y + Math.sin(th - paso / 12) * (rad * 1.25 + 1.5 * esc));
        pincel(rj, curva(new Point2D.Double(x, y), 2.2 * esc, new Vec(Math.cos(dir) * 20 * esc, Math.sin(dir) * 20 * esc), prev, 1.6 * esc, new Vec(Math.cos(th) * 8 * esc, Math.sin(th) * 8 * esc)), w, OSCURO, agota(0.14, 0.11), false, 0, alt);
        int K = 13;
        for (int k = 1; k <= K; k++) {
            double t = k / (double) K, th2 = th - paso / 12 + t * paso, rad2 = (rad * 1.25 + 1.5 * esc) * Math.pow(1 - 0.9 * t, 0.85) + 0.8 * esc;
            Point2D.Double p = new Point2D.Double(c.x + Math.cos(th2) * rad2, c.y + Math.sin(th2) * rad2);
            pincel(rj, curva(prev, (2.0 - 1.3 * t) * esc, new Vec(0, 0), p, Math.max(0.6, (2.0 - 1.3 * (t + 1.0 / K))) * esc, new Vec(0, 0)), w, w, agota(0.13 * (1 - 0.45 * t), 0.05), false, 0, alt + t * 0.2);
            prev = p;
        }
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(106);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);

        // suelo: tres pasadas oscuras con cerdas y motas de musgo
        double[][] tierra = { { 596, 0.1 }, { 626, 0.12 }, { 656, 0.14 } };
        for (int i = 0; i < tierra.length; i++)
            pincel(rj, recta(-30, tierra[i][0], 58, 990, tierra[i][0] + 8, 52), OSCURO, new double[] { 0.3, 0.22, 0.3 }, agota(tierra[i][1], 0.03), true, 40 + i, 1.0 + i * 0.3);
        for (int i = 0; i < 70; i++) {
            double x = 20 + r.nextDouble() * 920, y = 585 + r.nextDouble() * 80, esc = 0.5 + r.nextDouble() * 0.7;
            double[] w = r.nextDouble() < 0.5 ? new double[] { 0.3, 0.5, 0.05 } : OSCURO;
            pincel(rj, recta(x, y, 2.4 * esc, x + 2 + r.nextDouble() * 3, y - 1.5 * esc, 1.2 * esc), w, w, pulso(0.16, 1), false, 0, 1.4 + r.nextDouble() * 0.4);
        }

        // frondos: cuatro al fondo, tres delante; los del fondo más pequeños, claros y detrás (la altura manda)
        double[][] atras = { { 120, 622, -1.32, 300, 0.85 }, { 340, 640, -1.75, 330, 0.8 }, { 610, 636, -1.45, 320, 0.82 }, { 830, 624, -1.8, 290, 0.78 } };
        for (double[] f : atras) {
            double lean = (r.nextDouble() - 0.5) * 0.3;
            frondo(rj, r, f[0], f[1], f[2] + lean, f[3] * (1 + lean * 0.2), 0.3 + 0.25 * r.nextDouble(), f[4], new double[] { 0.26, 0.56, 0.05 }, new double[] { 0.14, 0.7, 0.03 }, 0.09, 2.0 + r.nextDouble() * 0.3);
        }
        double[][] delante = { { 230, 655, -1.15, 420, 1.15 }, { 500, 662, -1.65, 450, 1.2 }, { 760, 650, -1.25, 410, 1.1 } };
        for (double[] f : delante) {
            double lean = (r.nextDouble() - 0.5) * 0.35;
            frondo(rj, r, f[0], f[1], f[2] + lean, f[3] * (1 + lean * 0.2), 0.28 + 0.25 * r.nextDouble(), f[4], new double[] { 0.3, 0.52, 0.06 }, new double[] { 0.16, 0.68, 0.03 }, 0.12, 3.0 + r.nextDouble() * 0.3);
        }
        // crosorrones: dos tallos jóvenes enroscados entre los frondos delanteros
        crosorron(rj, r, 400, 648, -1.35, 1.0, 3.2);
        crosorron(rj, r, 660, 652, -1.5, 0.9, 3.25);

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        Exporta.imagen(L20261203_Helecho_by_Vibe.class, im, args);
        System.out.printf("helecho_by_mistral.png: %.1f s, profundidad máxima %d, máx. fragmentos por subfila %d%n", st.nanos() / 1e9, st.maxProfundidad(), RejillaE.MAXC);
    }
}
