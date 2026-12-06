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
import javax.imageio.ImageIO;

/**
 * Estudio #86: la espina con color ({@link AporteE#gota}): la corrección de Coons se aplica también a la carga (K/S por banda, S y espesor).
 * Cinco pinceladas con los radios de azul (extremo 1) a amarillo (extremo 2): (A) sin espina; (B) espina = mezcla lineal de los extremos, que debe
 * dar píxel a píxel lo mismo que A (se comprueba); (C) espina con un 12 % de rojo a media pincelada (pesos de la carga con un seno en v); (D) el
 * rojo se agota de golpe a media pincelada (espina con un salto de la carga, para ver si el recorte deja un escalón); (E) espina con una carga
 * muy distinta (rojo puro en el medio) para forzar el recorte. Escribe {@code espina_color.png}.
 */
public class PruebaEspinaColor {
    static final int W = 1000, H = 700, FONDO = 0xFFF5F1E8;
    static final String[] ET = { "A. sin espina", "B. espina = mezcla lineal de los extremos (debe ser igual a A)", "C. espina con un 12 % de rojo a media pincelada", "D. el amarillo se corta de golpe a media pincelada", "E. espina de rojo puro en el medio (fuerza el recorte)" };

    static Gota recta(double y) { return Gota.lineal(new Point2D.Double(80, y), 28, new Point2D.Double(920, y), 28, Perfil.recto()); }

    static AporteE.Degradado k(double a, double m, double r) { return PruebaCarga.k(a, m, r, Carga.Concentracion.VOLUMEN); }

    static BufferedImage pinta(boolean soloAyB, int[] filas) {
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        AporteE.Degradado r1 = k(1, 0, 0), r2 = k(0, 1, 0);
        AporteE.ColorE c1 = r1.en(0), c2 = r2.en(0);
        for (int i : filas) {
            double y = 80 + i * 130; Gota g = recta(y);
            AporteE.Degradado espina = switch (i) {
                case 0 -> null;
                case 1 -> v -> AporteE.ColorE.mezcla(c1, c2, v);
                case 2 -> Carga.carga(PruebaCarga.P, v -> new double[] { 1 - v, v, 0.12 * Math.sin(Math.PI * v) }, Carga.Concentracion.VOLUMEN, x -> PruebaCarga.ESP);
                case 3 -> Carga.carga(PruebaCarga.P, v -> v < 0.5 ? new double[] { 1 - v, v, 0 } : new double[] { 1 - v, 0.02, 0 }, Carga.Concentracion.VOLUMEN, x -> PruebaCarga.ESP);
                default -> Carga.carga(PruebaCarga.P, v -> new double[] { (1 - v) * (1 - Math.sin(Math.PI * v)), v * (1 - Math.sin(Math.PI * v)), 2 * Math.sin(Math.PI * v) }, Carga.Concentracion.VOLUMEN, x -> PruebaCarga.ESP);
            };
            rj.aporta(AporteE.gota(g, r1, r1, espina, r2, r2, 1, Opciones.POR_DEFECTO));
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        rj.prensa(im);
        return im;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        BufferedImage im = pinta(false, new int[] { 0, 1, 2, 3, 4 });
        int max = 0;
        for (int y = 0; y < 60; y++) for (int x = 0; x < W; x++) {
            int a = im.getRGB(x, 80 - 30 + y), b = im.getRGB(x, 80 + 130 - 30 + y);
            for (int sh = 0; sh < 24; sh += 8) max = Math.max(max, Math.abs(((a >> sh) & 255) - ((b >> sh) & 255)));
        }
        System.out.printf("espina = mezcla lineal de los extremos frente a sin espina (A y B): diferencia máxima %d niveles%n", max);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        for (int i = 0; i < 5; i++) g.drawString(ET[i], 20, 80 + i * 130 - 38);
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "espina_color.png"));
    }
}
