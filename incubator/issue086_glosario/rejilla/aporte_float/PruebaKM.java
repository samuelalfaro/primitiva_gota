import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: pigmentos por capas con Kubelka-Munk (dos flujos, por canal en RGB lineal) frente a la composición src-over en Oklab.
 * El color del aporte es su reflectancia a espesor infinito y la opacidad se toma como espesor (× {@link RejillaF#XMAX});
 * cada capa se apila sobre la reflectancia de lo que hay debajo (al principio, el papel). Mismas escenas y mismos aportes en todas.
 * Fila de arriba: las ocho trazos y manchas de PruebaAcuarela; fila de abajo: las 16 gotas de PruebaPigmentoF.
 */
public class PruebaKM {
    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        DoubleUnaryOperator uno = x -> 1.0, oBorde = x -> 0.25 + 0.75 * x * x * x;
        String[] nom = { "src-over en Oklab", "Kubelka-Munk, XMAX=0,25", "Kubelka-Munk, XMAX=0,6" };
        BufferedImage[][] im = new BufferedImage[2][3];
        for (int k = 0; k < 3; k++) {
            RejillaF.XMAX = k == 2 ? 0.6 : 0.25;
            RejillaF.Modelo m = k == 0 ? RejillaF.Modelo.OKLAB : RejillaF.Modelo.KM;
            Rejilla.Estadisticas[] st = new Rejilla.Estadisticas[1];
            im[0][k] = PruebaAcuarela.pinta(m, uno, st);
            double t0 = st[0].nanos() / 1e9;
            im[1][k] = PruebaPigmentoF.pinta(m, uno, oBorde);
            System.out.printf("%s: acuarela %.1f s%n", nom[k], t0);
            for (int f = 0; f < 2; f++) ImageIO.write(im[f][k], "png", new File(dir, "km_" + f + "_" + k + ".png"));
        }
        int w = 400, h = 422;
        BufferedImage m = new BufferedImage(3 * w, 2 * h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = m.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, m.getWidth(), m.getHeight());
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for (int f = 0; f < 2; f++) for (int k = 0; k < 3; k++) {
            g.drawImage(im[f][k], k * w, f * h + 22, 400, 400, null);
            g.setColor(Color.DARK_GRAY); g.drawString(nom[k], k * w + 8, f * h + 15);
        }
        g.dispose();
        ImageIO.write(m, "png", new File(dir, "km_comparacion.png"));
    }
}
