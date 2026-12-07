import pintado.PruebaCarga;
import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import pintado.AporteE;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.Carga;
import pintado.PruebaEspesorTrazo;
import pintado.Rejilla;
import pintado.RejillaE;

/**
 * L20261202_PlumaSeca_by_Grok — una pluma construida con el sistema de Carga + AporteE.
 * El raquis se agota suavemente; las barbas usan ruido en coordenadas UV para
 * conseguir el efecto de pincel seco (la pintura se deshace de forma irregular
 * hacia los bordes y hacia la punta). Mezcla por volumen de ultramar + amarillo
 * + un poco de rojo. Escribe pluma_seca_by_grok.png.
 */
public class L20261202_PlumaSeca_by_Grok {

    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final Carga.Pigmento[] P = PruebaCarga.P;   // AZ, AM, RO

    static double[] carga(double a, double r) {
        return new double[] { a, 1 - a - r, r };
    }

    static DoubleUnaryOperator agota(double a, double b) {
        return v -> b + (a - b) * Math.pow(1 - v, 1.35);
    }

    static Gota curva(Point2D c1, double r1, Point2D c2, double r2, Vec v1, Vec v2) {
        return Gota.curva(c1, r1, v1, c2, r2, v2, Perfil.recto());
    }

    /**
     * Pincelada con carga casi constante y espesor que se agota.
     * Si se pide "seco", se aplica un umbral de ruido en UV que sube hacia la punta
     * y hacia los bordes (inspirado en PruebaPinceladaSeca variante E).
     */
    static void pincel(RejillaE rj, Gota g, double[] w, DoubleUnaryOperator ley,
                       boolean seco, long semilla, double altura) {

        double e0 = ley.applyAsDouble(0);
        double e1 = ley.applyAsDouble(1);

        AporteE.Degradado radio = Carga.carga(P, w, Carga.Concentracion.VOLUMEN,
                x -> e0 * (1 - 0.55 * x * x));   // más fino hacia el borde

        AporteE.Degradado espina = v -> new AporteE.ColorE(
                P[0].r(), 1, 1, ley.applyAsDouble(v));

        if (!seco) {
            rj.aporta(AporteE.gota(g, radio, radio, espina, radio, radio, altura, Opciones.POR_DEFECTO));
            return;
        }

        // Versión seca: geometría personalizada que combina el degradado de carga
        // con un umbral de ruido en UV.
        final var cortes = Opciones.POR_DEFECTO.tira().cortes(g);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        final double[] k = PruebaEspesorTrazo.ruido(40, semilla);

        AporteE.GeometriaE geo = new AporteE.GeometriaE() {
            @Override public java.awt.geom.Rectangle2D bounds() { return g.bounds(); }

            @Override public void aporta(double x, double y, java.util.function.Consumer<AporteE> out) {
                Opciones.POR_DEFECTO.solape().capas(g, coordenadas.Coordenadas.de(g, Opciones.POR_DEFECTO), x, y, capa -> {
                    var uv = capa.punto().uv();
                    double u = Math.max(0, Math.min(1, uv.u()));
                    double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1)));

                    // distancia lateral normalizada
                    double lat = Math.abs(u - 0.5) * 2;

                    // ruido suave en UV
                    double n = PruebaEspesorTrazo.v1(k, 18 * v + 9 * lat);

                    // umbral que sube hacia la punta y hacia los bordes
                    double thr = 0.28 + 0.38 * v + 0.22 * lat;
                    double mask = suave(thr - 0.05, thr + 0.05, n);

                    double e = ley.applyAsDouble(v) * (0.15 + 0.85 * mask) * (1 - 0.45 * lat * lat);
                    if (e < 0.008) return;

                    AporteE.ColorE c = Carga.carga(P, w, Carga.Concentracion.VOLUMEN, xx -> e).en(lat);
                    out.accept(new AporteE(c.r(), c.s(), c.espesor(), capa.cobertura(), altura));
                });
            }
        };
        rj.aporta(geo);
    }

    static double suave(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    public static void main(String[] args) throws Exception {
        AporteE.ignorarValidacionDeCentros(); // TODO: espina de solo espesor con espectro de relleno; que coincida con los centros
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(2026);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);

        // ---------- Raquis (eje central) ----------
        Point2D base = new Point2D.Double(360, 820);
        Point2D punta = new Point2D.Double(355, 90);
        Gota raquis = curva(base, 7.5, punta, 1.8,
                new Vec(-8, -280), new Vec(12, 220));

        // verde oliva suave
        double[] wRaquis = carga(0.32, 0.03);
        pincel(rj, raquis, wRaquis, agota(0.28, 0.04), false, 11, 2.0);

        // ---------- Barbas ----------
        int nBarbas = 38;
        for (int i = 0; i < nBarbas; i++) {
            double t = 0.12 + 0.78 * i / (nBarbas - 1.0);
            // punto aproximado a lo largo del raquis
            double u = 1 - t;
            double px = u*u*u*base.getX() + 3*u*u*t*(base.getX()-8) + 3*u*t*t*(punta.getX()+12) + t*t*t*punta.getX();
            double py = u*u*u*base.getY() + 3*u*u*t*(base.getY()-280) + 3*u*t*t*(punta.getY()+220) + t*t*t*punta.getY();

            double lado = (i % 2 == 0) ? 1 : -1;
            double ang = Math.toRadians(-90 + lado * (55 + 18 * r.nextDouble() + 25 * (1 - t)));
            double largo = (95 + 55 * (1 - t) + 25 * r.nextDouble()) * (0.75 + 0.25 * t);

            Point2D p1 = new Point2D.Double(px, py);
            Point2D p2 = new Point2D.Double(
                    px + Math.cos(ang) * largo,
                    py + Math.sin(ang) * largo);

            double r1 = 3.2 - 1.6 * t;
            Gota barba = curva(p1, r1, p2, 0.55,
                    new Vec(Math.cos(ang) * largo * 0.42, Math.sin(ang) * largo * 0.42),
                    new Vec(-Math.cos(ang) * largo * 0.28, -Math.sin(ang) * largo * 0.28));

            // variación de color a lo largo de la pluma
            double az = 0.26 + 0.14 * r.nextDouble() + 0.08 * (1 - t);
            double ro = 0.015 + 0.025 * r.nextDouble();
            double[] w = carga(az, ro);

            boolean seco = t > 0.35;          // las barbas medias y altas se secan
            pincel(rj, barba, w, agota(0.19 + 0.06 * (1 - t), 0.012), seco, 40 + i * 3, 2.4 + t);
        }

        // Algunas barbas más cortas y secas cerca de la punta
        for (int i = 0; i < 9; i++) {
            double t = 0.78 + 0.15 * r.nextDouble();
            double u = 1 - t;
            double px = u*u*u*base.getX() + 3*u*u*t*(base.getX()-8) + 3*u*t*t*(punta.getX()+12) + t*t*t*punta.getX();
            double py = u*u*u*base.getY() + 3*u*u*t*(base.getY()-280) + 3*u*t*t*(punta.getY()+220) + t*t*t*punta.getY();

            double lado = r.nextBoolean() ? 1 : -1;
            double ang = Math.toRadians(-90 + lado * (40 + 30 * r.nextDouble()));
            double largo = 28 + 22 * r.nextDouble();

            Point2D p1 = new Point2D.Double(px, py);
            Point2D p2 = new Point2D.Double(px + Math.cos(ang)*largo, py + Math.sin(ang)*largo);

            Gota corta = curva(p1, 1.6, p2, 0.4,
                    new Vec(Math.cos(ang)*largo*0.4, Math.sin(ang)*largo*0.4),
                    new Vec(-Math.cos(ang)*largo*0.3, -Math.sin(ang)*largo*0.3));

            pincel(rj, corta, carga(0.22 + 0.1*r.nextDouble(), 0.04),
                    agota(0.11, 0.008), true, 200 + i, 2.8);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", new File(dir, "pluma_seca_by_grok.png"));
        System.out.printf("pluma_seca_by_grok.png: %.1f s, profundidad máxima %d%n",
                st.nanos() / 1e9, st.maxProfundidad());
    }
}
