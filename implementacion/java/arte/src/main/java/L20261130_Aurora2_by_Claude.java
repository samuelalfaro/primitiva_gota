import color.Oklab;
import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.Aporte;
import pintado.Rejilla;
import pintado.RejillaF;

/**
 * L20261130_Aurora2_by_Claude — segunda aurora (nueva lámina, tema libre) tras corregir lo aprendido en Muestrario_by_Claude:
 * el radio del vientre se da con {@code Perfil.radioMedio} (absoluto) y no con {@code Perfil.central} (relativo), y las cortinas
 * son trazos finos de 14 a 22 px, con su reflejo tenue en el lago.
 * <p>
 * Cada pincelada es una gota: las cortinas de la aurora son gotas muy largas con los tiradores cruzados (curva en S extrema) y
 * vientre cargado, los rayos son trazos finos paralelos a la misma curva, las estrellas gotitas, los pinos un tronco y ramas de
 * una gota cada uno. El cielo es un lavado oscuro de opacidad pareja (guache); lo demás, técnica «acuarela» (croma constante y
 * opacidad que sube al borde). Las hojas de papel quedan como margen.
 Escribe aurora2_by_claude.png.
 */
public class L20261130_Aurora2_by_Claude {
    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final DoubleUnaryOperator BORDE = x -> 0.25 + 0.75 * x * x * x;

    static int hsb(double h, double s, double b) { return Color.HSBtoRGB((float) (h - Math.floor(h)), (float) s, (float) b) & 0xFFFFFF; }

    static Aporte.Degradado pig(int rgb, double a0) {
        double[] ok = Oklab.desdeSrgb(rgb);
        return x -> { x = Math.max(0, Math.min(1, x)); return new Aporte.Color(ok[0], ok[1], ok[2], Math.min(1, a0 * BORDE.applyAsDouble(x))); };
    }

    /** Opacidad pareja (para el cielo): el lavado cubre del centro al borde. */
    static Aporte.Degradado plano(int rgb, double a0) {
        double[] ok = Oklab.desdeSrgb(rgb);
        return x -> new Aporte.Color(ok[0], ok[1], ok[2], a0);
    }

    static void pinta(RejillaF rj, Gota g, Aporte.Degradado base, Aporte.Degradado punta, double altura) {
        rj.aporta(Aporte.gota(g, base, base, punta, punta, altura, Opciones.POR_DEFECTO));
    }

    static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(1131);
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, RejillaF.Modelo.OKLAB);

        // cielo: lavados oscuros que dejan un margen de papel
        double[][] cielo = { { 120, 130, 120, 600, 150, 110, 0.66, 0.85, 0.22 }, { 110, 400, 130, 610, 430, 120, 0.68, 0.8, 0.26 }, { 120, 680, 130, 600, 700, 120, 0.64, 0.8, 0.2 },
                             { 360, 300, 150, 380, 520, 150, 0.70, 0.7, 0.3 }, { 150, 250, 90, 560, 230, 90, 0.76, 0.6, 0.3 } };
        for (int i = 0; i < cielo.length; i++) {
            double[] c = cielo[i];
            Aporte.Degradado f = plano(hsb(c[6], c[7], c[8]), 0.85);
            pinta(rj, recta(c[0], c[1], c[2], c[3], c[4], c[5]), f, f, i * 0.3);
        }
        // lago: trazos horizontales turquesa pálidos
        for (int i = 0; i < 8; i++) {
            double y = 780 + i * 14 + r.nextDouble() * 6, x = 60 + r.nextDouble() * 250;
            Aporte.Degradado f = pig(hsb(0.48, 0.45, 0.6 + 0.2 * r.nextDouble()), 0.6);
            pinta(rj, recta(x, y, 3 + r.nextDouble() * 3, x + 250 + r.nextDouble() * 150, y + 3, 2), f, f, 2.5 + i * 0.05);
        }
        // cortinas de aurora: curva en S extrema, del horizonte hacia arriba; verde abajo y violeta arriba
        double[] tonos = { 0.38, 0.42, 0.36, 0.47, 0.40, 0.33, 0.45 };
        for (int i = 0; i < 7; i++) {
            double x0 = 95 + i * 88 + r.nextDouble() * 20, x1 = x0 + (r.nextDouble() - 0.5) * 160;
            double lado = r.nextBoolean() ? 1 : -1;
            Vec v1 = new Vec(lado * (110 + 60 * r.nextDouble()), -220), v2 = new Vec(-lado * (130 + 60 * r.nextDouble()), 190);
            double yt = 150 + 100 * r.nextDouble();
            Aporte.Degradado abajo = pig(hsb(tonos[i], 0.7, 0.92), 0.6);
            Aporte.Degradado arriba = pig(hsb(0.78 + 0.1 * r.nextDouble(), 0.5, 0.9), 0.5);
            Gota cortina = Gota.curva(new Point2D.Double(x0, 700), 3, v1, new Point2D.Double(x1, yt), 6, v2, Perfil.radioMedio(14 + 8 * r.nextDouble()));
            pinta(rj, cortina, abajo, arriba, 3 + i * 0.1);
            // reflejo en el lago: la misma cortina vuelta del revés, más corta y tenue
            Gota reflejo = Gota.curva(new Point2D.Double(x0, 790), 3, new Vec(v1.x() * 0.5, 55), new Point2D.Double(x1, 790 + (700 - yt) * 0.22), 4, new Vec(-v2.x() * 0.4, -35), Perfil.radioMedio(10));
            pinta(rj, reflejo, pig(hsb(tonos[i], 0.6, 0.8), 0.3), pig(hsb(0.7, 0.4, 0.7), 0.2), 2.8 + i * 0.05);
            // rayos finos paralelos a la misma curva
            for (int k = -4; k <= 4; k++) {
                if (r.nextDouble() < 0.25) continue;
                double dx = k * 8 + (r.nextDouble() - 0.5) * 4;
                Gota ray = Gota.curva(new Point2D.Double(x0 + dx, 690), 2.2, v1, new Point2D.Double(x1 + dx * 1.4, yt + 40 + 40 * r.nextDouble()), 1.1, v2, Perfil.recto());
                pinta(rj, ray, pig(hsb(tonos[i], 0.35, 0.98), 0.7), pig(hsb(0.55, 0.2, 1.0), 0.6), 5 + i * 0.1 + k * 0.01);
            }
        }
        // estrellas
        for (int i = 0; i < 90; i++) {
            double x = 50 + r.nextDouble() * (W - 100), y = 50 + r.nextDouble() * 560, rr = 1.2 + 2.2 * Math.pow(r.nextDouble(), 2);
            Aporte.Degradado f = pig(hsb(0.12, 0.25, 1.0), 0.95);
            pinta(rj, recta(x, y, rr, x + 0.5, y + 0.5, rr), f, f, 6);
        }
        // pinos: tronco y ramas, una gota por trazo
        for (int i = 0; i < 16; i++) {
            double x = 40 + i * 42 + r.nextDouble() * 20, alto = 70 + 110 * r.nextDouble(), base = 775 + 20 * r.nextDouble();
            Aporte.Degradado f = pig(hsb(0.62, 0.7, 0.14), 0.95);
            pinta(rj, recta(x, base, 3.5, x, base - alto, 1.0), f, f, 8);
            for (int k = 1; k <= 6; k++) {
                double y = base - alto * (0.12 + 0.13 * k), largo = 34 * (1 - 0.13 * k) + 5;
                for (int lado = -1; lado <= 1; lado += 2)
                    pinta(rj, Gota.curva(new Point2D.Double(x, y), 1.6, new Vec(lado * largo / 3, largo / 8), new Point2D.Double(x + lado * largo, y + largo * 0.45), 0.7, new Vec(-lado * largo / 3, -largo / 8), Perfil.recto()), f, f, 8.2);
            }
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        File png = new File(dir, "aurora2_by_claude.png");
        ImageIO.write(im, "png", png);
        System.out.printf("L20261130_Aurora2_by_Claude -> %s (%.1f s, profundidad máxima %d)%n", png.getAbsolutePath(), st.nanos() / 1e9, st.maxProfundidad());
    }
}
