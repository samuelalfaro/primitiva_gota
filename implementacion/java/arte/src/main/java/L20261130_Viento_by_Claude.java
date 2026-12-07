import color.Oklab;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import forma.Gota.Vec;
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
 * L20261130_Viento_by_Claude — lámina a la acuarela (primer intento, sin retoques) sobre la RejillaF del estudio #86.
 * <p>
 * Cada pincelada es UNA gota: la Bézier (los dos tiradores) lleva el movimiento del brazo, siguiendo las líneas de corriente de un
 * remolino con deriva, y los radios son la presión del pincel (extremos finos y vientre cargado con {@code Perfil.central}, o
 * un extremo grueso que se afina). Hay tres familias de trazos: barridos pálidos del aire, gestos oscuros de tinta que se afinan
 * y hojas con su estela. Técnica «acuarela»: croma constante y opacidad que sube hacia el borde (x³); el pigmento es más hondo
 * en un extremo de la gota que en el otro. Escribe viento_by_claude.png.
 */
public class L20261130_Viento_by_Claude {
    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final double CX = 360, CY = 470;
    static final DoubleUnaryOperator BORDE = x -> 0.25 + 0.75 * x * x * x;

    static int hsb(double h, double s, double b) { return Color.HSBtoRGB((float) (h - Math.floor(h)), (float) s, (float) b) & 0xFFFFFF; }

    static Aporte.Degradado pig(int rgb, double a0) {
        double[] ok = Oklab.desdeSrgb(rgb);
        return x -> { x = Math.max(0, Math.min(1, x)); return new Aporte.Color(ok[0], ok[1], ok[2], Math.min(1, a0 * BORDE.applyAsDouble(x))); };
    }

    /** Velocidad del aire: giro antihorario alrededor de (CX, CY), con un vaivén radial y una deriva hacia la derecha. */
    static double[] flujo(double x, double y) {
        double dx = x - CX, dy = y - CY, r = Math.max(1e-6, Math.hypot(dx, dy));
        double vx = -dy / r + 0.45 * Math.sin(r / 70) * dx / r + 0.22, vy = dx / r + 0.45 * Math.sin(r / 70) * dy / r - 0.10;
        double n = Math.hypot(vx, vy);
        return new double[] { vx / n, vy / n };
    }

    /** Una pincelada: gota cuyos centros y tiradores siguen la línea de corriente desde (x, y) durante {@code largo} píxeles. */
    static Gota trazo(double x, double y, double largo, int sentido, double r1, double r2, Perfil perfil) {
        double px = x, py = y, s = 0;
        double[] t0 = flujo(x, y);
        while (s < largo) {
            double[] v = flujo(px, py);
            px += sentido * v[0] * 4; py += sentido * v[1] * 4; s += 4;
        }
        double[] t1 = flujo(px, py);
        double k = largo / 3;
        Vec v1 = new Vec(sentido * t0[0] * k, sentido * t0[1] * k), v2 = new Vec(-sentido * t1[0] * k, -sentido * t1[1] * k);
        return Gota.curva(new Point2D.Double(x, y), r1, v1, new Point2D.Double(px, py), r2, v2, perfil);
    }

    static void pinta(RejillaF rj, Gota g, int base, int punta, double a0, double altura) {
        Aporte.Degradado fb = pig(base, a0);
        Aporte.Degradado fp = pig(punta, a0);
        rj.aporta(Aporte.gota(g, fb, fb, fp, fp, altura, Opciones.POR_DEFECTO));
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(1130);
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, RejillaF.Modelo.OKLAB);

        // lavados de fondo
        pinta(rj, Gota.lineal(new Point2D.Double(120, 160), 150, new Point2D.Double(520, 300), 140, Perfil.recto()), hsb(0.58, 0.22, 0.96), hsb(0.58, 0.22, 0.96), 0.40, 0.0);
        pinta(rj, Gota.lineal(new Point2D.Double(300, 700), 160, new Point2D.Double(640, 760), 130, Perfil.recto()), hsb(0.10, 0.30, 0.97), hsb(0.10, 0.30, 0.97), 0.40, 0.4);
        pinta(rj, Gota.lineal(new Point2D.Double(560, 120), 90, new Point2D.Double(660, 400), 120, Perfil.recto()), hsb(0.55, 0.18, 0.97), hsb(0.55, 0.18, 0.97), 0.35, 0.8);

        // barridos pálidos del aire: largos, con vientre (presión máxima en el medio)
        for (int i = 0; i < 18; i++) {
            double ang = r.nextDouble() * 2 * Math.PI, rad = 70 + r.nextDouble() * 300;
            double x = CX + rad * Math.cos(ang), y = CY + rad * Math.sin(ang);
            int c = hsb(0.57 + 0.04 * r.nextDouble(), 0.2 + 0.15 * r.nextDouble(), 0.9);
            pinta(rj, trazo(x, y, 260 + 220 * r.nextDouble(), 1, 2, 3, Perfil.central(9 + 8 * r.nextDouble())), c, hsb(0.58, 0.12, 0.97), 0.45, 1.5 + i * 0.05);
        }
        // gestos de tinta: gruesos al empezar y afinándose al final (presión que se suelta)
        for (int i = 0; i < 4; i++) {
            double ang = (i + r.nextDouble() * 0.6) * 2 * Math.PI / 4, rad = 120 + r.nextDouble() * 160;
            double x = CX + rad * Math.cos(ang), y = CY + rad * Math.sin(ang);
            pinta(rj, trazo(x, y, 330 + 120 * r.nextDouble(), 1, 15 + 6 * r.nextDouble(), 1.8, Perfil.recto()), hsb(0.60, 0.55, 0.32), hsb(0.60, 0.40, 0.5), 0.55, 3.0 + i * 0.1);
        }
        // hojas con su estela
        for (int i = 0; i < 46; i++) {
            double ang = r.nextDouble() * 2 * Math.PI, rad = 40 + Math.pow(r.nextDouble(), 0.7) * 330;
            double x = CX + rad * Math.cos(ang), y = CY + rad * Math.sin(ang);
            if (x < 20 || x > W - 20 || y < 20 || y > H - 20) continue;
            double h = 0.015 + 0.12 * r.nextDouble();
            int hondo = hsb(h - 0.01, 0.9, 0.62), vivo = hsb(h + 0.01, 0.8, 0.95);
            double alt = 4 + i * 0.05;
            // estela: fina, larga y pálida, detrás de la hoja (contra la corriente)
            pinta(rj, trazo(x, y, 70 + 110 * r.nextDouble(), -1, 3.5, 0.9, Perfil.recto()), hsb(h, 0.45, 0.9), hsb(h, 0.3, 0.97), 0.5, alt);
            // hoja: corta, con vientre, curvada por la corriente
            pinta(rj, trazo(x, y, 34 + 30 * r.nextDouble(), 1, 1.5, 1.5, Perfil.central(9 + 7 * r.nextDouble())), hondo, vivo, 0.7 + 0.2 * r.nextDouble(), alt + 0.5);
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        File png = new File(dir, "viento_by_claude.png");
        ImageIO.write(im, "png", png);
        System.out.printf("L20261130_Viento_by_Claude -> %s (%.1f s, profundidad máxima %d)%n", png.getAbsolutePath(), st.nanos() / 1e9, st.maxProfundidad());
    }
}
