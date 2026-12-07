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
 * L20261201_Bambu_by_Claude — un bambusal entre la bruma, en tres planos, pintado con los pinceles de espesor variable de la Rejilla de 13 bandas
 * ({@link AporteE}, {@link RejillaE}). Lo que enseñó L20261201_Arce_by_Claude: las rayas del pincel seco van a lo largo del tallo, así que están en los
 * radios (cerdas) y no en la espina; los nudos, que sí son bandas cruzadas, son pinceladas cruzadas aparte; los espesores se escriben en la zona
 * sensible del modelo (espesor óptico ≲ 0,3); las hojas se afinan y se vuelven transparentes en la punta. Solo azul ultramar, amarillo y rojo más
 * el papel: el verde de cada tallo y de cada hoja sale de mezclar azul y amarillo a lo largo de la pincelada.
 * Primer intento, sin retoques. Escribe bambu_by_claude.png.
 */
public class L20261201_Bambu_by_Claude {
    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final int AZUL = TresPigmentosE_by_Claude.AZUL, AMARILLO = TresPigmentosE_by_Claude.AMARILLO, ROJO = TresPigmentosE_by_Claude.ROJO;

    /** Pincelada: pigmento pa en el extremo 1 y pb en el 2; espesor(v) por la espina; con cerdas, rayas a lo largo en los radios. */
    static void pincel(RejillaE rj, Gota g, int pa, int pb, DoubleUnaryOperator ley, boolean cerdas, long semilla, double altura) {
        double[] ra = TresPigmentosE_by_Claude.espectro(pa), rb = TresPigmentosE_by_Claude.espectro(pb);
        double e0 = ley.applyAsDouble(0), e1 = ley.applyAsDouble(1);
        AporteE.Degradado r1 = cerdas ? PruebaEspesorTrazo.cerdas(ra, e0, semilla) : PruebaEspesorTrazo.radial(ra, e0);
        AporteE.Degradado r2 = cerdas ? PruebaEspesorTrazo.cerdas(rb, e1, semilla + 1) : PruebaEspesorTrazo.radial(rb, e1);
        AporteE.Degradado espina = v -> { var m = AporteE.ColorE.mezcla(r1.en(0), r2.en(0), v); return new AporteE.ColorE(m.r(), m.s(), m.tinte(), ley.applyAsDouble(v)); };
        rj.aporta(AporteE.gota(g, r1, r1, espina, r2, r2, altura, Opciones.POR_DEFECTO));
    }

    static DoubleUnaryOperator agota(double a, double b) { return v -> b + (a - b) * Math.pow(1 - v, 1.4); }

    static Gota curva(Point2D c1, double r1, Point2D c2, double r2, Vec v1, Vec v2) {
        return Gota.curva(c1, r1, v1, c2, r2, v2, Perfil.recto());
    }

    /** Punto de la cúbica de un tallo (las asas son vectores desde cada centro hacia su punto de control). */
    static Point2D.Double bez(Point2D c1, Vec v1, Point2D c2, Vec v2, double t) {
        double u = 1 - t;
        return new Point2D.Double(u * u * u * c1.getX() + 3 * u * u * t * (c1.getX() + v1.x()) + 3 * u * t * t * (c2.getX() + v2.x()) + t * t * t * c2.getX(),
                                  u * u * u * c1.getY() + 3 * u * u * t * (c1.getY() + v1.y()) + 3 * u * t * t * (c2.getY() + v2.y()) + t * t * t * c2.getY());
    }

    /** Una hoja lanceolada, larga y estrecha: de la base a la punta se afina, se aclara y se vuelve transparente. */
    static void hoja(RejillaE rj, Random r, double x, double y, double ang, double largo, double ancho, double e, double alt) {
        double dx = Math.cos(ang), dy = Math.sin(ang), nx = -dy, ny = dx, b = (r.nextDouble() - 0.5) * 0.45 * largo;
        Point2D p1 = new Point2D.Double(x, y), p2 = new Point2D.Double(x + dx * largo, y + dy * largo + largo * 0.12);
        Gota g = curva(p1, ancho, p2, 0.5, new Vec(dx * largo * 0.4 + nx * b, dy * largo * 0.4 + ny * b), new Vec(-dx * largo * 0.35 + nx * b * 0.4, -dy * largo * 0.35 + ny * b * 0.4));
        double q = r.nextDouble();
        int pa = q < 0.88 ? AZUL : AMARILLO, pb = q < 0.88 ? AMARILLO : ROJO;
        pincel(rj, g, pa, pb, agota(e * (0.8 + 0.4 * r.nextDouble()), 0.01), false, 0, alt);
    }

    /** Un racimo de hojas que salen de un punto, abiertas en abanico hacia un lado. */
    static void racimo(RejillaE rj, Random r, double x, double y, double ang, int n, double escala, double e, double alt) {
        for (int i = 0; i < n; i++) {
            double a = ang + (i - (n - 1) / 2.0) * 0.38 + (r.nextDouble() - 0.5) * 0.25;
            hoja(rj, r, x, y, a, (70 + 40 * r.nextDouble()) * escala, 5.2 * escala + r.nextDouble(), e, alt + 0.01 * i);
        }
    }

    /** plano: 0 lejano, 1 medio, 2 cercano. */
    static void tallo(RejillaE rj, Random r, double x0, double x1, double rad, int plano, long semilla) {
        double[] espesor = { 0.09, 0.15, 0.24 }, escala = { 0.45, 0.7, 1.0 };
        double alt = 1 + plano * 2, e = espesor[plano];
        double lean = (x1 - x0) * 0.35;
        Point2D.Double c1 = new Point2D.Double(x0, H + 50), c2 = new Point2D.Double(x1, -50);
        Vec v1 = new Vec(lean * 0.6, -330), v2 = new Vec(-lean * 0.6 + 14 * (r.nextDouble() - 0.5), 330);
        pincel(rj, curva(c1, rad, c2, rad * 0.8, v1, v2), AZUL, AMARILLO, agota(e, e * 0.8), plano > 0, semilla, alt);
        // nudos: pinceladas cruzadas, más oscuras (azul que vira a rojo), cada ~110 px
        double y = H - 60 - r.nextDouble() * 50;
        double paso = 105 * (0.7 + 0.3 * (plano + 1) / 3.0);
        while (y > 10) {
            double t = (H + 50 - y) / (H + 100.0);
            Point2D.Double p = bez(c1, v1, c2, v2, t);
            double ancho = rad * (1.15 - 0.2 * t), incl = (r.nextDouble() - 0.5) * 0.12;
            Point2D a = new Point2D.Double(p.x - Math.cos(incl) * ancho, p.y - Math.sin(incl) * ancho), b = new Point2D.Double(p.x + Math.cos(incl) * ancho, p.y + Math.sin(incl) * ancho);
            pincel(rj, curva(a, 1.8 * escala[plano] + 0.8, b, 1.5 * escala[plano] + 0.6, new Vec(0, 0), new Vec(0, 0)), AZUL, ROJO, agota(e * 1.1, e * 0.5), false, 0, alt + 0.2);
            // ramitas y hojas en la mitad alta, salvo en cada primer nudo bajo
            if (y < H * 0.62 && r.nextDouble() < 0.85) {
                double lado = r.nextBoolean() ? 1 : -1, ang = Math.toRadians(-90 + lado * (48 + 18 * r.nextDouble())), l = (50 + 30 * r.nextDouble()) * escala[plano];
                Point2D.Double q = new Point2D.Double(p.x + Math.cos(ang) * l, p.y + Math.sin(ang) * l);
                pincel(rj, curva(p, 2.4 * escala[plano] + 0.4, q, 0.9, new Vec(Math.cos(ang) * l * 0.4, Math.sin(ang) * l * 0.4), new Vec(-Math.cos(ang) * l * 0.3, -Math.sin(ang) * l * 0.3)), AZUL, AMARILLO, agota(e * 0.8, e * 0.2), false, 0, alt + 0.3);
                racimo(rj, r, q.x, q.y, ang + lado * 0.5 + Math.PI * 0.12 * lado, 3 + r.nextInt(2), escala[plano], e * 1.1, alt + 0.4);
            }
            y -= paso * (0.8 + 0.4 * r.nextDouble());
        }
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(1201);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);

        // sol pálido detrás de la bruma y dos lavados de niebla (muy finos, que se agotan hacia un lado)
        pincel(rj, curva(new Point2D.Double(520, 250), 85, new Point2D.Double(520, 256), 85, new Vec(0, 0), new Vec(0, 0)), AMARILLO, AMARILLO, v -> 0.05, false, 0, 0.1);
        pincel(rj, curva(new Point2D.Double(-40, 430), 90, new Point2D.Double(780, 450), 70, new Vec(250, -20), new Vec(-250, 20)), AZUL, AMARILLO, agota(0.04, 0.008), false, 0, 0.2);
        pincel(rj, curva(new Point2D.Double(780, 700), 110, new Point2D.Double(-40, 720), 90, new Vec(-250, 20), new Vec(250, -10)), AMARILLO, AZUL, agota(0.045, 0.008), false, 0, 0.3);

        // tres planos: de lejos a cerca; cada tallo con su inclinación y su semilla de cerdas
        double[][] lejanos = { { 90, 100, 6 }, { 300, 285, 5.5 }, { 480, 495, 5 }, { 690, 700, 6 } };
        double[][] medios = { { 380, 365, 10 }, { 640, 600, 11 } };
        double[][] cercanos = { { 170, 225, 19 }, { 560, 510, 17 } };
        long s = 10;
        for (double[] t : lejanos) tallo(rj, r, t[0], t[1], t[2], 0, s += 17);
        for (double[] t : medios) tallo(rj, r, t[0], t[1], t[2], 1, s += 17);
        for (double[] t : cercanos) tallo(rj, r, t[0], t[1], t[2], 2, s += 17);

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", new File(dir, "bambu_by_claude.png"));
        System.out.printf("bambu_by_claude.png: %.1f s, profundidad máxima %d%n", st.nanos() / 1e9, st.maxProfundidad());
    }
}
