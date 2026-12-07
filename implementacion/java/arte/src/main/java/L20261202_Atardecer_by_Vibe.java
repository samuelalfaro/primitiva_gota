import pintado.PruebaCarga;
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
import pintado.Carga;
import pintado.PruebaEspesorTrazo;
import pintado.Rejilla;
import pintado.RejillaE;

/**
 * L20261202_Atardecer_by_Vibe — atardecer en la mar con la carga del pincel ({@link Carga}), para poner a prueba lo que los cuadros anteriores
 * dejaron a medias. Aquí cada pincelada lleva una carga (azul, amarillo, rojo) distinta en cada extremo, y hay tres usos que los
 * prototipos no habían combinado: la espina con leyes de pulso (el reflejo del sol son trazos que nacen y mueren sin pintura, en vez de
 * degradados que se agotan), cerdas que cambian la carga además del espesor (nubes y olas), y veladuras de cielo encima de la mar ya
 * pintada (el orden lo pone la altura, no el orden de llamada). El verde del mar y el pardo del casco salen de la mezcla espectral;
 * solo tres pigmentos más el papel. Primer intento, sin retoques. Escribe atardecer_by_mistral.png.
 */
public class L20261202_Atardecer_by_Vibe {
    static final int W = 960, H = 680, FONDO = 0xFFF5F1E8;
    static final Carga.Pigmento[] P = PruebaCarga.P;

    /** Carga constante de pesos (azul, amarillo, rojo) con espesor dado. */
    static AporteE.Degradado carga(double az, double am, double ro, DoubleUnaryOperator esp) {
        return Carga.carga(P, new double[] { az, am, ro }, Carga.Concentracion.VOLUMEN, esp);
    }

    /** Pulso: espesor que nace y muere en cero (para el reflejo del sol). */
    static DoubleUnaryOperator pulso(double e, double q) { return v -> e * Math.pow(Math.sin(Math.PI * v), q); }

    /** Se agota de a a b, frenando al final (los lavados del cielo). */
    static DoubleUnaryOperator agota(double a, double b) { return v -> b + (a - b) * Math.pow(1 - v, 1.4); }

    /** Pincelada: carga w1 en el extremo 1 y w2 en el 2, espesor(v) por la espina; con cerdas, la raya lleva más azul. */
    static void pincel(RejillaE rj, Gota g, double[] w1, double[] w2, DoubleUnaryOperator ley, boolean cerdas, long semilla, double altura) {
        AporteE.Degradado r1 = radial(w1, ley.applyAsDouble(0), cerdas, semilla), r2 = radial(w2, ley.applyAsDouble(1), cerdas, semilla + 1);
        final AporteE.ColorE c10 = r1.en(0), c20 = r2.en(0);
        AporteE.Degradado espina = v -> { var m = AporteE.ColorE.mezcla(c10, c20, v); return new AporteE.ColorE(m.r(), m.s(), m.tinte(), ley.applyAsDouble(v)); };
        rj.aporta(AporteE.gota(g, r1, r1, espina, r2, r2, altura, Opciones.POR_DEFECTO));
    }

    /** Radios: carga constante o con rayas (la profundidad de la raya h añade azul y quita amarillo). */
    static AporteE.Degradado radial(double[] w, double ec, boolean cerdas, long semilla) {
        if (!cerdas) return carga(w[0], w[1], w[2], x -> ec * (1 - 0.65 * x * x));
        double[] k = PruebaEspesorTrazo.ruido(30, semilla);
        return Carga.carga(P, x -> {
            double d = 0.35 * x * (1 - PruebaEspesorTrazo.v1(k, 22 * x)) * 0.95;
            return new double[] { Math.max(0, w[0] + d), Math.max(0, w[1] - d), w[2] };
        }, Carga.Concentracion.VOLUMEN, x -> ec * (1 - 0.65 * x * x) * (1 - x * (1 - PruebaEspesorTrazo.v1(k, 22 * x)) * 0.95));
    }

    static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(86);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        double SOLX = 690, HORIZONTE = 360;

        // cielo: lavados que bajan de azul a rojo y de rojo a amarillo hacia el horizonte; la carga varía a lo largo (más caliente hacia el sol)
        double[][] cielo = { { 55, 0.035 }, { 115, 0.033 }, { 175, 0.032 }, { 235, 0.03 }, { 290, 0.028 }, { 340, 0.026 } };
        for (int i = 0; i < cielo.length; i++) {
            double y = cielo[i][0], e = cielo[i][1], f = i / (cielo.length - 1.0), az = 0.5 - 0.47 * f, am = 0.1 + 0.75 * f, ro = 0.12 + 0.18 * f;
            pincel(rj, recta(-40, y, 120, 1000, y - 8, 105), new double[] { az, am, ro }, new double[] { az * 0.75, am, ro + 0.08 }, agota(e, e * 0.25), false, 0, 0.1 + i * 0.06);
        }
        // nubes: pinceladas oscuras con cerdas, y una veladura de sol por debajo (el orden lo pone la altura)
        double[][] nubes = { { 150, 130, 300 }, { 420, 95, 340 }, { 620, 150, 280 }, { 830, 110, 320 } };
        for (int i = 0; i < nubes.length; i++) {
            double[] n = nubes[i], w = { 0.3, 0.05, 0.32 };
            pincel(rj, recta(n[0], n[1], 14, n[0] + n[2], n[1] - 14, 10), w, new double[] { 0.22, 0.05, 0.26 }, agota(0.055, 0.012), true, 60 + i, 0.75 + i * 0.05);
            pincel(rj, recta(n[0] + 14, n[1] + 9, 8, n[0] + n[2] * 0.8, n[1] + 3, 6), new double[] { 0.02, 0.5, 0.1 }, new double[] { 0.02, 0.42, 0.08 }, agota(0.02, 0.006), false, 0, 0.72 + i * 0.05);
        }
        // sol: resplandor ancho y disco; el disco va encima de todo el cielo
        pincel(rj, recta(SOLX - 120, 296, 80, SOLX + 120, 300, 80), new double[] { 0, 0.55, 0.06 }, new double[] { 0, 0.55, 0.06 }, v -> 0.025, false, 0, 0.45);
        pincel(rj, recta(SOLX, 296, 36, SOLX, 302, 36), new double[] { 0, 0.8, 0.2 }, new double[] { 0, 0.75, 0.25 }, v -> 0.13, false, 0, 0.55);

        // mar: bandas anchas de azul y amarillo (el verde sale de la mezcla), más claras y cálidas bajo el sol
        double[][] mar = { { 372, 0.075, 1.0 }, { 420, 0.08, 1.6 }, { 480, 0.085, 2.2 }, { 550, 0.09, 2.8 }, { 625, 0.095, 3.4 } };
        for (int i = 0; i < mar.length; i++) {
            double y = mar[i][0], e = mar[i][1], cerca = i / (mar.length - 1.0);
            double[] w1 = { 0.42 - 0.1 * cerca, 0.28 + 0.1 * cerca, 0.03 }, w2 = { 0.38 - 0.1 * cerca, 0.32 + 0.12 * cerca, 0.04 };
            pincel(rj, recta(-30, y, 60 + 30 * cerca, 990, y + 6, 55 + 30 * cerca), w1, w2, i < 3 ? agota(e, e * 0.6) : v -> e * (0.8 + 0.2 * Math.sin(2 * Math.PI * 3 * v)), i > 2, 70 + i, mar[i][2]);
        }
        // reflejo del sol: trazos cortos que nacen y mueren sin pintura (espina pulso), cada vez más anchos y espaciados
        for (int i = 0; i < 46; i++) {
            double y = 368 + i * 6.4 + r.nextDouble() * 4, abre = (y - HORIZONTE) * 0.5;
            double x = SOLX + (r.nextDouble() - 0.5) * 2 * abre, largo = 18 + (y - HORIZONTE) * 0.22 + r.nextDouble() * 22;
            double e = 0.05 + 0.07 * r.nextDouble(), rad = 2.5 + (y - HORIZONTE) * 0.045;
            double ro = 0.05 + 0.3 * r.nextDouble();
            double[] w = { 0.03 + 0.05 * r.nextDouble(), 0.85 - ro, ro };
            pincel(rj, recta(x - largo / 2, y, rad, x + largo / 2, y + (r.nextDouble() - 0.5) * 3, rad * 0.8), w, w, pulso(e, 0.6 + r.nextDouble()), r.nextDouble() < 0.25, 80 + i, 3.6 + (y - HORIZONTE) / 320);
        }
        // olas: pinceladas secas oscuras cruzando el mar, con la carga más azul donde la raya es profunda
        for (int i = 0; i < 7; i++) {
            double y = 430 + i * 34 + r.nextDouble() * 12, x = 60 + r.nextDouble() * 300, largo = 200 + r.nextDouble() * 380;
            pincel(rj, recta(x, y, 7, x + largo, y + (r.nextDouble() - 0.5) * 8, 5), new double[] { 0.45, 0.12, 0.05 }, new double[] { 0.38, 0.14, 0.06 }, pulso(0.045 + 0.03 * r.nextDouble(), 1.2), true, 90 + i, 3.8 + i * 0.08);
        }
        // veladuras del cielo caídas sobre la mar lejana: niebla cálida sobre el horizonte
        pincel(rj, recta(-30, 366, 70, 990, 370, 65), new double[] { 0.05, 0.4, 0.1 }, new double[] { 0.05, 0.35, 0.12 }, agota(0.018, 0.004), false, 0, 1.2);

        // barca: casco pardo oscuro, mástil y vela a contraluz (papel casi sin tocar, amarillo muy fino)
        double bx = 440, by = 512;
        pincel(rj, recta(bx - 42, by, 6.5, bx + 38, by - 4, 5), new double[] { 0.24, 0.02, 0.38 }, new double[] { 0.2, 0.02, 0.34 }, agota(0.2, 0.14), false, 0, 4.4);
        pincel(rj, recta(bx + 2, by - 2, 1.6, bx + 6, by - 64, 1), new double[] { 0.2, 0.02, 0.3 }, new double[] { 0.16, 0.02, 0.26 }, v -> 0.12, false, 0, 4.5);
        pincel(rj, Gota.curva(new Point2D.Double(bx + 4, by - 62), 2, new Vec(26, 18), new Point2D.Double(bx + 2, by - 8), 4, new Vec(30, -6), Perfil.recto()), new double[] { 0, 0.32, 0.05 }, new double[] { 0, 0.28, 0.04 }, pulso(0.05, 0.8), false, 0, 4.6);
        pincel(rj, Gota.curva(new Point2D.Double(bx - 2, by - 58), 2, new Vec(-24, 16), new Point2D.Double(bx + 2, by - 10), 3, new Vec(-28, -4), Perfil.recto()), new double[] { 0, 0.26, 0.06 }, new double[] { 0, 0.22, 0.05 }, pulso(0.045, 0.8), false, 0, 4.55);
        for (int i = 0; i < 5; i++) {
            double x = bx - 30 + i * 16, y2 = by + 14 + r.nextDouble() * 6, largo = 12 + r.nextDouble() * 14;
            pincel(rj, recta(x, y2, 3, x + largo, y2 + 1, 2), new double[] { 0.3, 0.04, 0.2 }, new double[] { 0.26, 0.04, 0.18 }, pulso(0.05, 1), false, 0, 4.5);
        }
        // aves: trazos finos de pardo claro en lo alto
        for (int i = 0; i < 5; i++) {
            double x = 120 + r.nextDouble() * 600, y = 90 + r.nextDouble() * 130, l = 9 + r.nextDouble() * 7;
            pincel(rj, Gota.curva(new Point2D.Double(x, y), 1.6, new Vec(l * 0.5, -l * 0.3), new Point2D.Double(x + l, y - l * 0.2), 0.7, new Vec(-l * 0.3, -l * 0.3), Perfil.recto()), new double[] { 0.28, 0.06, 0.22 }, new double[] { 0.2, 0.05, 0.18 }, pulso(0.09, 0.9), false, 0, 0.9 + r.nextDouble() * 0.3);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", new File(dir, "atardecer_by_mistral.png"));
        System.out.printf("atardecer_by_mistral.png: %.1f s, profundidad máxima %d, máx. fragmentos por subfila %d%n", st.nanos() / 1e9, st.maxProfundidad(), RejillaE.MAXC);
    }
}
