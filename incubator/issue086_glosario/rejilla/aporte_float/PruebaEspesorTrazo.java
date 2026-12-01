import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: fluctuación del espesor a lo largo de una pincelada (una sola gota), manteniendo las características del pigmento.
 * Solo la espina (la única función de v) varía; los radios dan el pigmento y el perfil transversal del espesor
 * (cresta en el centro, más fino hacia el borde) y las tapas son constantes. Escribe {@code espesor_trazo.png}: seis pinceladas de
 * ultramar con distintas leyes de espesor(v). Además comprueba que una espina «lineal» (espesor entre los dos centros) da píxel a
 * píxel lo mismo que no usar espina.
 */
public class PruebaEspesorTrazo {
    static final int W = 1000, H = 810, FONDO = 0xFFF5F1E8;
    static final String[] NOMBRE = { "constante 0,6", "se agota (1,5 → 0,1)", "cargada al arrancar (exponencial)", "presión que oscila", "ruido suave", "pincel seco (huecos)", "cerdas: rayas en los radios (x) + se agota en la espina (v)" };

    static double[] ruido(int n, long semilla) {
        Random r = new Random(semilla); double[] k = new double[n + 3];
        for (int i = 0; i < k.length; i++) k[i] = r.nextDouble();
        return k;
    }

    /** Ruido de valores 1D con interpolación suave, en [0, 1]. */
    static double v1(double[] k, double t) {
        int i = (int) Math.floor(t); double f = t - i; f = f * f * (3 - 2 * f);
        return k[i] * (1 - f) + k[i + 1] * f;
    }

    static DoubleUnaryOperator ley(int i) {
        double[] k = ruido(20, 7), k2 = ruido(60, 11);
        return switch (i) {
            case 0 -> v -> 0.6;
            case 1 -> v -> 1.5 - 1.4 * v;
            case 2 -> v -> 0.15 + 1.35 * Math.exp(-3.5 * v);
            case 3 -> v -> 0.7 + 0.4 * Math.sin(2 * Math.PI * 5 * v);
            case 4 -> v -> 0.15 + 1.2 * v1(k, 14 * v);
            case 6 -> v -> 1.5 - 1.4 * v;
            default -> v -> {  // el pincel se queda sin pintura: espesor que baja y a trozos casi nulo
                double base = 1.3 * (1 - 0.8 * v), seco = v1(k2, 55 * v);
                return base * (seco < 0.35 ? 0.03 : 0.3 + 0.7 * seco);
            };
        };
    }

    static AporteE.Degradado radial(double[] r, double ec) {
        return x -> new AporteE.ColorE(r, 1, 1, ec * (1 - 0.65 * x * x));
    }

    /** Radial con rayas: h(0) = 1 (coincide con la espina en el centro) y las rayas crecen hacia el borde; cada extremo con su semilla. */
    static AporteE.Degradado cerdas(double[] r, double ec, long semilla) {
        double[] k = ruido(30, semilla);
        return x -> new AporteE.ColorE(r, 1, 1, ec * (1 - 0.65 * x * x) * (1 - x * (1 - v1(k, 22 * x)) * 0.95));
    }

    static BufferedImage pinta(boolean primeraConEspina, double escala) {
        double[] azul = TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.AZUL);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        for (int i = 0; i < NOMBRE.length; i++) {
            double y = 85 + i * 105;
            DoubleUnaryOperator base = ley(i), f = v -> escala * base.applyAsDouble(v);
            Gota g = Gota.lineal(new Point2D.Double(80, y), 26, new Point2D.Double(920, y), 15, Perfil.recto());
            AporteE.Degradado r1 = i == 6 ? cerdas(azul, f.applyAsDouble(0), 3) : radial(azul, f.applyAsDouble(0)), r2 = i == 6 ? cerdas(azul, f.applyAsDouble(1), 5) : radial(azul, f.applyAsDouble(1));
            AporteE.Degradado espina = v -> new AporteE.ColorE(azul, 1, 1, f.applyAsDouble(v));
            if (i == 0 && !primeraConEspina) rj.aporta(AporteE.gota(g, r1, r1, r2, r2, 1, Opciones.POR_DEFECTO));
            else rj.aporta(AporteE.gota(g, r1, r1, espina, r2, r2, 1, Opciones.POR_DEFECTO));
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        rj.prensa(im);
        return im;
    }

    static void escribe(BufferedImage im, File f, String sufijo) throws Exception {
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(Color.DARK_GRAY);
        for (int i = 0; i < NOMBRE.length; i++) g.drawString(NOMBRE[i] + sufijo, 20, 85 + i * 105 - 36);
        g.dispose();
        ImageIO.write(im, "png", f);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        BufferedImage im = pinta(true, 1), sin = pinta(false, 1);
        int max = 0;
        for (int y = 40; y < 140; y++) for (int x = 0; x < W; x++) {
            int a = im.getRGB(x, y), b = sin.getRGB(x, y);
            for (int sh = 0; sh < 24; sh += 8) max = Math.max(max, Math.abs(((a >> sh) & 255) - ((b >> sh) & 255)));
        }
        System.out.printf("espina constante frente a sin espina (fila 1): diferencia máxima %d niveles%n", max);
        escribe(im, new File(dir, "espesor_trazo.png"), "");
        escribe(pinta(true, 0.2), new File(dir, "espesor_trazo_fino.png"), " (×0,2)");
    }
}
