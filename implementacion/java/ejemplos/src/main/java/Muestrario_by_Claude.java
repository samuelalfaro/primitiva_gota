import color.Oklab;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import geometria.GeomGota.Vec;
import geometria.Perfil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import color.Modelo;
import pintado.Pigmento;
import pintado.Rejilla;
import pintado.RejillaF;

/**
 * Muestrario_by_Claude — lámina de aprendizaje (primer intento corregido una vez) para poner a prueba una conclusión de L20261130_Aurora_by_Claude.
 * <p>
 * Hipótesis de Aurora: «con curvas extremas, un radio mayor que la curvatura local pliega la pincelada y la hincha». Un primer
 * muestrario con {@code Perfil.central(r)} la refutó: ahí {@code central} es RELATIVO (rm = central·(r1+r2)/2), así que los
 * «radios 32–46» de Aurora eran en realidad 64–92 px y las cortinas eran enormes por eso y no por un pliegue. Esta versión usa
 * {@code Perfil.radioMedio(rm)} (radio absoluto en el medio) para ver si el pliegue aparece de verdad.
 * <p>
 * Seis pinceladas de una gota por fila, con la misma S y radio central creciente (6 … 60 px), en tres filas de curva cada vez más
 * cerrada. Debajo de cada trazo va el radio y, a la izquierda de cada fila, el radio de curvatura mínimo de la Bézier (calculado
 * numéricamente). Escribe muestrario_by_claude.png y una tabla en la salida estándar.
 */
public class Muestrario_by_Claude {
    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final DoubleUnaryOperator BORDE = x -> 0.25 + 0.75 * x * x * x;

    static int hsb(double h, double s, double b) { return Color.HSBtoRGB((float) h, (float) s, (float) b) & 0xFFFFFF; }

    static Pigmento.Degradado pig(int rgb, double a0) {
        double[] ok = Oklab.desdeSrgb(rgb);
        return x -> { x = Math.max(0, Math.min(1, x)); return new Pigmento(ok[0], ok[1], ok[2], Math.min(1, a0 * BORDE.applyAsDouble(x))); };
    }

    /** Radio de curvatura mínimo de la cúbica P0..P3 (muestreo fino). */
    static double rhoMin(double[][] p) {
        double min = Double.MAX_VALUE;
        for (int i = 1; i < 1000; i++) {
            double t = i / 1000.0, u = 1 - t;
            double dx = 3 * u * u * (p[1][0] - p[0][0]) + 6 * u * t * (p[2][0] - p[1][0]) + 3 * t * t * (p[3][0] - p[2][0]);
            double dy = 3 * u * u * (p[1][1] - p[0][1]) + 6 * u * t * (p[2][1] - p[1][1]) + 3 * t * t * (p[3][1] - p[2][1]);
            double ex = 6 * u * (p[2][0] - 2 * p[1][0] + p[0][0]) + 6 * t * (p[3][0] - 2 * p[2][0] + p[1][0]);
            double ey = 6 * u * (p[2][1] - 2 * p[1][1] + p[0][1]) + 6 * t * (p[3][1] - 2 * p[2][1] + p[1][1]);
            double k = Math.abs(dx * ey - dy * ex) / Math.pow(Math.hypot(dx, dy), 3);
            if (k > 1e-12) min = Math.min(min, 1 / k);
        }
        return min;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, Modelo.OKLAB);
        double[] radios = { 6, 12, 20, 30, 45, 60 }, lateral = { 50, 90, 130 };
        double alto = 230;
        double[][] rho = new double[3][];
        StringBuilder tabla = new StringBuilder("fila  d    rho_min   radios 6 12 20 30 45 60 (radio/rho)\n");
        for (int f = 0; f < 3; f++) {
            double yb = 290 + f * 290 - 30, yt = yb - alto, d = lateral[f];
            for (int c = 0; c < 6; c++) {
                double cx = 150 + c * 100;
                Vec v1 = new Vec(d, -alto / 3), v2 = new Vec(-d, alto / 3);
                double[][] p = { { cx, yb }, { cx + d, yb - alto / 3 }, { cx - d, yt + alto / 3 }, { cx, yt } };
                if (c == 0) { rho[f] = new double[] { rhoMin(p) }; tabla.append(String.format("%d   %3.0f   %6.1f   ", f, d, rho[f][0])); }
                tabla.append(String.format("%.2f ", radios[c] / rho[f][0]));
                Pigmento.Degradado base = pig(hsb(0.02 + 0.13 * c, 0.85, 0.7), 0.75);
                Pigmento.Degradado punta = pig(hsb(0.06 + 0.13 * c, 0.7, 0.95), 0.75);
                GeomGota g = GeomGota.curva(new Point2D.Double(cx, yb), 2, v1, new Point2D.Double(cx, yt), 2, v2, Perfil.radioMedio(radios[c]));
                rj.aporta(Pigmento.gota(g, base, base, punta, punta, f * 10 + c * 0.1));
            }
            tabla.append('\n');
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(new Color(0x555555));
        for (int f = 0; f < 3; f++) {
            double yb = 290 + f * 290 - 30;
            g.drawString(String.format("ρmín = %.0f px", rho[f][0]), 8, (int) (yb - alto / 2));
            for (int c = 0; c < 6; c++) g.drawString("r=" + (int) radios[c], 138 + c * 100, (int) yb + 22);
        }
        g.dispose();
        File png = new File(dir, "muestrario_by_claude.png");
        ImageIO.write(im, "png", png);
        System.out.print(tabla);
        System.out.printf("Muestrario_by_Claude -> %s (%.1f s)%n", png.getAbsolutePath(), st.nanos() / 1e9);
    }
}
