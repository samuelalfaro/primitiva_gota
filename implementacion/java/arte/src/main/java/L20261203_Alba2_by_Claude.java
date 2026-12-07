import forma.Gota.Vec;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.function.DoubleBinaryOperator;
import javax.imageio.ImageIO;
import pintado.Rejilla;
import pintado.RejillaE;
import utils.Ruido2D;

/**
 * L20261203_Alba2_by_Claude — lámina por encargo de Samuel: «algo que transmita esperanza tras un día duro». Un amanecer después de una noche cerrada:
 * el cielo pasa del azul-violeta de arriba al oro del horizonte, unas nubes oscuras se abren (pincel seco con el ruido simplex en uv, así
 * deja ver la luz de detrás), el sol asoma tras tres lomas de verde cada vez más oscuro y, delante, un brote pequeño con dos hojas iluminadas.
 * Segunda vuelta de L20261203_Alba_by_Claude, que dejó el cielo bien pero tres cosas flojas: las lomas eran bandas planas y translúcidas (el sol se veía a
 * través de la lejana), sus verdes salían azulados y el brote, que es lo que cuenta la lámina, era un trazo fino casi invisible. Aquí las lomas
 * llevan más espesor y colores más apagados, y el brote es el doble de grande, más grueso y con un verde más luminoso.
 * Escribe alba2_by_claude.png.
 */
public class L20261203_Alba2_by_Claude {
    static final int W = 900, H = 620, FONDO = 0xFFF5F1E8;
    static final double[] SIN = { 0, 0, 0 };

    static void trazo(RejillaE rj, Point2D a, double ra, Point2D b, double rb, Vec va, Vec vb, double[] w1, double[] w2, double[] extra,
                      double e0, double e1, DoubleBinaryOperator ruido, double desfase, double u0, double sube, double altura) {
        L20261203_Marea_by_Claude.pincel(rj, L20261203_Marea_by_Claude.curva(a, ra, b, rb, va, vb), a, b, w1, w2, extra, L20261203_Marea_by_Claude.agota(e0, e1), ruido, desfase, u0, sube, altura);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        DoubleBinaryOperator cielo = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 40));
        DoubleBinaryOperator loma = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 26));
        Vec cero = new Vec(0, 0);

        // cielo: de la noche (arriba) al oro (horizonte); más cálido a la derecha, de donde sale el sol
        double[] ys = { 40, 105, 170, 235, 300, 360 }, rs = { 62, 60, 58, 56, 54, 52 };
        double[][][] w = {
            { { 0.85, 0.0, 0.15 }, { 0.7, 0.05, 0.25 } }, { { 0.75, 0.0, 0.25 }, { 0.45, 0.1, 0.45 } }, { { 0.55, 0.05, 0.4 }, { 0.2, 0.25, 0.55 } },
            { { 0.3, 0.2, 0.5 }, { 0.0, 0.5, 0.5 } }, { { 0.1, 0.5, 0.4 }, { 0.0, 0.8, 0.2 } }, { { 0.0, 0.8, 0.2 }, { 0.0, 0.95, 0.05 } } };
        for (int i = 0; i < 6; i++) {
            Point2D a = new Point2D.Double(-70, ys[i]), b = new Point2D.Double(970, ys[i] + 3);
            trazo(rj, a, rs[i], b, rs[i] - 3, new Vec(260, -5), new Vec(-260, 5), w[i][0], w[i][1], new double[] { 0, 0.1, 0.15 }, 0.42, 0.2, cielo, 29 * i, 0.15, 0.4, 0.1 + 0.01 * i);
        }
        // sol que asoma y su halo
        Point2D h1 = new Point2D.Double(-60, 392), h2 = new Point2D.Double(960, 392);
        trazo(rj, h1, 40, h2, 40, new Vec(260, 0), new Vec(-260, 0), new double[] { 0, 0.85, 0.15 }, new double[] { 0, 0.95, 0.05 }, SIN, 0.15, 0.1, cielo, 7, 0.1, 0.5, 0.2);
        Point2D s1 = new Point2D.Double(640, 400), s2 = new Point2D.Double(640, 403);
        trazo(rj, s1, 74, s2, 74, cero, cero, new double[] { 0, 0.95, 0.05 }, new double[] { 0, 0.9, 0.1 }, SIN, 0.7, 0.7, null, 0, 0, 0, 0.3);
        // nubes oscuras que se abren: pocas pinceladas, muy secas, para que el oro se vea entre ellas
        double[][] nubes = { { 70, 780, 38, 0.5 }, { 140, 900, 34, 0.55 }, { 215, 700, 30, 0.6 }, { 285, 960, 26, 0.65 } };
        for (int i = 0; i < nubes.length; i++) {
            Point2D a = new Point2D.Double(-70, nubes[i][0]), b = new Point2D.Double(nubes[i][1] + 100, nubes[i][0] + 8);
            trazo(rj, a, nubes[i][2], b, nubes[i][2] * 0.6, new Vec(200, -12), new Vec(-200, 14), new double[] { 0.85, 0.0, 0.15 }, new double[] { 0.7, 0.05, 0.25 }, SIN, 0.45, 0.2, cielo, 61 * i + 5, nubes[i][3] * 0.6, 0.55, 0.4 + 0.01 * i);
        }
        // tres lomas, de la lejana azulada a la cercana verde oscuro
        double[][] ym = { { 428, 420 }, { 500, 512 }, { 575, 565 } }, rm = { { 44, 40 }, { 52, 56 }, { 62, 60 } };
        double[][][] wm = { { { 0.5, 0.25, 0.25 }, { 0.45, 0.3, 0.25 } }, { { 0.4, 0.4, 0.2 }, { 0.35, 0.45, 0.2 } }, { { 0.3, 0.4, 0.3 }, { 0.25, 0.5, 0.25 } } };
        for (int i = 0; i < 3; i++) {
            Point2D a = new Point2D.Double(-70, ym[i][0]), b = new Point2D.Double(970, ym[i][1]);
            trazo(rj, a, rm[i][0], b, rm[i][1], new Vec(250, -30 + 18 * i), new Vec(-250, 30 - 14 * i), wm[i][0], wm[i][1], new double[] { 0.0, 0.2, 0.0 }, 1.3, 1.0, loma, 83 * i, 0.12, 0.35, 0.5 + 0.05 * i);
        }
        // brote: tallo curvo y dos hojas con la luz del sol
        Point2D t1 = new Point2D.Double(320, 590), t2 = new Point2D.Double(326, 450);
        trazo(rj, t1, 8, t2, 3.5, new Vec(-8, -60), new Vec(0, 40), new double[] { 0.3, 0.7, 0.0 }, new double[] { 0.15, 0.85, 0.0 }, SIN, 1.0, 0.7, null, 0, 0, 0, 0.9);
        Point2D l1 = new Point2D.Double(326, 456), l2 = new Point2D.Double(415, 395), l3 = new Point2D.Double(240, 402);
        trazo(rj, l1, 7, l2, 1.5, new Vec(45, 8), new Vec(-34, 34), new double[] { 0.15, 0.85, 0.0 }, new double[] { 0.0, 1.0, 0.0 }, SIN, 0.9, 0.5, null, 0, 0, 0, 1.0);
        trazo(rj, l1, 7, l3, 1.5, new Vec(-45, 6), new Vec(34, 36), new double[] { 0.2, 0.8, 0.0 }, new double[] { 0.05, 0.95, 0.0 }, SIN, 0.9, 0.5, null, 0, 0, 0, 1.0);
        // hierbas pequeñas a los lados
        for (int i = 0; i < 6; i++) {
            double x = 130 + i * 120 + (i % 2) * 30, base = 590 - (i % 3) * 8;
            Point2D a = new Point2D.Double(x, base), b = new Point2D.Double(x + (i % 2 == 0 ? 14 : -12), base - 36 - 8 * (i % 3));
            if (Math.abs(x - 300) < 40) continue;
            trazo(rj, a, 2.6, b, 0.7, new Vec(0, -14), new Vec(0, 10), new double[] { 0.35, 0.6, 0.05 }, new double[] { 0.2, 0.75, 0.05 }, SIN, 0.35, 0.15, null, 0, 0, 0, 0.9);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", new File(dir, "alba2_by_claude.png"));
        System.out.printf("alba2_by_claude.png: %.1f s, profundidad máxima %d%n", st.nanos() / 1e9, st.maxProfundidad());
    }
}
