import pintado.TresPigmentosE_by_Claude;
import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.AporteE;
import pintado.PruebaEspesorTrazo;
import pintado.Rejilla;
import pintado.RejillaE;

/**
 * L20261201_Arce_by_Claude — un arce de otoño pintado con los pinceles nuevos de la Rejilla de 13 bandas ({@link AporteE}, {@link RejillaE}): cada pincelada es una gota
 * con un pigmento en cada extremo y un espesor que cambia a lo largo (la espina) y, en las que llevan cerdas, también a lo ancho (los radios).
 * Solo hay tres pigmentos (azul ultramar, amarillo y rojo) más el papel; el pardo del tronco, los verdes del suelo y los naranjas de las hojas salen de
 * la mezcla espectral a lo largo de cada pincelada. Los espesores se escriben en la zona sensible del modelo (espesor óptico ≲ 0,4); con más, el pigmento
 * ya cubre del todo y la fluctuación no se ve (ver PruebaEspesorTrazo).
 * Primer intento, sin retoques. Escribe arce_by_claude.png.
 */
public class L20261201_Arce_by_Claude {
    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final int AZUL = TresPigmentosE_by_Claude.AZUL, AMARILLO = TresPigmentosE_by_Claude.AMARILLO, ROJO = TresPigmentosE_by_Claude.ROJO;

    // el tronco: una cúbica de (380, 880) a (350, 430) con una ligera S
    static final Point2D.Double T1 = new Point2D.Double(380, 880), T2 = new Point2D.Double(350, 430);
    static final Vec TV1 = new Vec(10, -190), TV2 = new Vec(30, 150);

    static Point2D.Double tronco(double t) {
        double u = 1 - t;
        return new Point2D.Double(u * u * u * T1.x + 3 * u * u * t * (T1.x + TV1.x()) + 3 * u * t * t * (T2.x + TV2.x()) + t * t * t * T2.x,
                                  u * u * u * T1.y + 3 * u * u * t * (T1.y + TV1.y()) + 3 * u * t * t * (T2.y + TV2.y()) + t * t * t * T2.y);
    }

    /** Pincelada: pigmento pa en el extremo 1 y pb en el 2; espesor(v) por la espina; con cerdas, rayas en los radios. */
    static void pincel(RejillaE rj, Gota g, int pa, int pb, DoubleUnaryOperator ley, boolean cerdas, long semilla, double altura) {
        double[] ra = TresPigmentosE_by_Claude.espectro(pa), rb = TresPigmentosE_by_Claude.espectro(pb);
        double e0 = ley.applyAsDouble(0), e1 = ley.applyAsDouble(1);
        AporteE.Degradado r1 = cerdas ? PruebaEspesorTrazo.cerdas(ra, e0, semilla) : PruebaEspesorTrazo.radial(ra, e0);
        AporteE.Degradado r2 = cerdas ? PruebaEspesorTrazo.cerdas(rb, e1, semilla + 1) : PruebaEspesorTrazo.radial(rb, e1);
        AporteE.Degradado espina = v -> { var m = AporteE.ColorE.mezcla(r1.en(0), r2.en(0), v); return new AporteE.ColorE(m.r(), m.s(), m.tinte(), ley.applyAsDouble(v)); };
        rj.aporta(AporteE.gota(g, r1, r1, espina, r2, r2, altura, Opciones.POR_DEFECTO));
    }

    /** Espesor que se agota: de a a b con una caída que se frena al final. */
    static DoubleUnaryOperator agota(double a, double b) { return v -> b + (a - b) * Math.pow(1 - v, 1.4); }

    /** Pincel seco: se agota y a trozos se queda casi sin pintura. */
    static DoubleUnaryOperator seca(double a, double b, long semilla) {
        double[] k = PruebaEspesorTrazo.ruido(60, semilla);
        return v -> {
            double seco = PruebaEspesorTrazo.v1(k, 55 * v);
            return (b + (a - b) * (1 - v)) * (seco < 0.33 ? 0.04 : 0.35 + 0.65 * seco);
        };
    }

    static Gota rama(Point2D c1, double r1, Point2D c2, double r2, Vec v1, Vec v2) {
        return Gota.curva(c1, r1, v1, c2, r2, v2, Perfil.recto());
    }

    /** Una hoja: de la base a la punta, que se afina y se vuelve transparente. */
    static void hoja(RejillaE rj, Random r, double x, double y, double ang, double largo, double alt) {
        double dx = Math.cos(ang), dy = Math.sin(ang), nx = -dy, ny = dx, b = (r.nextDouble() - 0.5) * 0.5 * largo;
        Point2D p1 = new Point2D.Double(x, y), p2 = new Point2D.Double(x + dx * largo, y + dy * largo);
        Gota g = rama(p1, 3.8 + r.nextDouble() * 1.4, p2, 0.7, new Vec(dx * largo * 0.4 + nx * b, dy * largo * 0.4 + ny * b), new Vec(-dx * largo * 0.3 + nx * b * 0.5, -dy * largo * 0.3 + ny * b * 0.5));
        double q = r.nextDouble();
        int pa = q < 0.6 ? AMARILLO : q < 0.85 ? ROJO : AMARILLO, pb = q < 0.6 ? ROJO : q < 0.85 ? AZUL : AMARILLO;
        double e = 0.16 + 0.2 * r.nextDouble();
        pincel(rj, g, pa, pb, agota(e, 0.015), false, 0, alt);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(1201);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);

        // cielo: dos lavados anchos y muy finos, que se agotan hacia un lado
        pincel(rj, rama(new Point2D.Double(-40, 230), 130, new Point2D.Double(780, 330), 100, new Vec(250, -60), new Vec(-250, -40)), AMARILLO, ROJO, agota(0.07, 0.012), false, 0, 0.1);
        pincel(rj, rama(new Point2D.Double(780, 560), 140, new Point2D.Double(-40, 640), 120, new Vec(-250, 40), new Vec(250, -30)), AZUL, AMARILLO, agota(0.05, 0.012), false, 0, 0.2);

        // suelo: pinceladas secas casi horizontales de azul a amarillo (los verdes salen de la mezcla)
        long s = 100;
        double[][] suelo = { { 30, 850, 740, 862, 26, 20 }, { 60, 885, 720, 880, 22, 16 }, { 20, 820, 600, 826, 18, 12 } };
        for (double[] p : suelo) {
            pincel(rj, rama(new Point2D.Double(p[0], p[1]), p[4], new Point2D.Double(p[2], p[3]), p[5], new Vec(180, -12), new Vec(-180, 12)), AZUL, AMARILLO, seca(0.3, 0.1, s), true, s, 1.0);
            s += 7;
        }

        // tronco: una pasada cubriente con cerdas y otra más seca encima, desplazada
        Gota tronco = Gota.curva(T1, 36, TV1, T2, 14, TV2, Perfil.radioMedio(24));
        pincel(rj, tronco, ROJO, AZUL, agota(0.34, 0.2), true, 11, 3.0);
        Gota tronco2 = Gota.curva(new Point2D.Double(T1.x + 8, T1.y), 22, TV1, new Point2D.Double(T2.x + 3, T2.y), 8, TV2, Perfil.radioMedio(14));
        pincel(rj, tronco2, AZUL, ROJO, seca(0.3, 0.12, 21), true, 31, 3.1);

        // ramas principales saliendo del tronco, y ramitas al final de cada una; las hojas cuelgan de las puntas
        double[][] puntas = new double[0][];
        java.util.List<double[]> pts = new java.util.ArrayList<>();
        double[] ts = { 0.42, 0.52, 0.6, 0.7, 0.78, 0.86, 0.93 };
        for (int i = 0; i < ts.length; i++) {
            Point2D.Double c1 = tronco(ts[i]);
            double lado = i % 2 == 0 ? -1 : 1, ang = Math.toRadians(-90 + lado * (40 + 25 * r.nextDouble())), largo = 120 + 90 * (1 - ts[i]) + 40 * r.nextDouble();
            double dx = Math.cos(ang), dy = Math.sin(ang), nx = -dy, ny = dx, b = lado * 0.35 * largo;
            Point2D.Double c2 = new Point2D.Double(c1.x + dx * largo, c1.y + dy * largo);
            double r1 = 11 - 5 * ts[i];
            pincel(rj, rama(c1, r1, c2, 2.4, new Vec(dx * largo * 0.45 + nx * b, dy * largo * 0.45 + ny * b), new Vec(-dx * largo * 0.3 + nx * b * 0.4, -dy * largo * 0.3 + ny * b * 0.4)), ROJO, AZUL, seca(0.3, 0.12, 40 + i), r1 > 6, 50 + 2 * i, 3.2);
            pts.add(new double[] { c2.x, c2.y });
            for (int k = 0; k < 2; k++) {
                double a2 = ang + (k == 0 ? -1 : 1) * Math.toRadians(35 + 20 * r.nextDouble()), l2 = 45 + 35 * r.nextDouble();
                Point2D.Double c3 = new Point2D.Double(c2.x + Math.cos(a2) * l2, c2.y + Math.sin(a2) * l2);
                pincel(rj, rama(c2, 2.6, c3, 0.8, new Vec(Math.cos(a2) * l2 * 0.4, Math.sin(a2) * l2 * 0.4), new Vec(-Math.cos(a2) * l2 * 0.3, -Math.sin(a2) * l2 * 0.3)), ROJO, AZUL, agota(0.24, 0.05), false, 0, 3.3);
                pts.add(new double[] { c3.x, c3.y });
            }
        }
        // copa: hojas en torno a las puntas, con los ejes hacia fuera y algo hacia abajo
        for (double[] p : pts) {
            int n = 30 + r.nextInt(14);
            for (int i = 0; i < n; i++) {
                double rad = 8 + 62 * Math.sqrt(r.nextDouble()), a = r.nextDouble() * 2 * Math.PI;
                double x = p[0] + Math.cos(a) * rad, y = p[1] + Math.sin(a) * rad * 0.8;
                double ang = Math.atan2(y - p[1], x - p[0]) * 0.5 + Math.PI / 2 * 0.5 + (r.nextDouble() - 0.5) * 1.8;
                hoja(rj, r, x, y, ang, 20 + 16 * r.nextDouble(), 5 + r.nextDouble() * 0.8);
            }
        }
        // hojas caídas sobre el suelo
        for (int i = 0; i < 110; i++) {
            double x = 40 + r.nextDouble() * 640, y = 805 + r.nextDouble() * 85;
            hoja(rj, r, x, y, (r.nextDouble() - 0.5) * 2.6, 14 + 12 * r.nextDouble(), 6 + r.nextDouble() * 0.5);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", new File(dir, "arce_by_claude.png"));
        System.out.printf("arce_by_claude.png: %.1f s, profundidad máxima %d%n", st.nanos() / 1e9, st.maxProfundidad());
    }
}
