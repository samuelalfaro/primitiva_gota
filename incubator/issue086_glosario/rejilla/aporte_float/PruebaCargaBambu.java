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
 * Estudio #86: rango fino de rojo (0–3 %, lectura por volumen) para el verde apagado del bambú. Fila superior: carga constante
 * (azul 35 % / amarillo 65 % menos el rojo), el verde de un tallo. Fila inferior: tallos de azul a amarillo con el mismo rojo en ambos
 * extremos. Escribe {@code carga_bambu.png}.
 */
public class PruebaCargaBambu {
    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        int W = 900, H = 640;
        double[] rojos = { 0, 0.005, 0.01, 0.02, 0.03 };
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        for (int i = 0; i < rojos.length; i++) {
            double r = rojos[i], x = 90 + i * 180;
            var V = Carga.Concentracion.VOLUMEN;
            var fija = PruebaCarga.k(0.35 * (1 - r), 0.65 * (1 - r), r, V);
            Gota a = PruebaCarga.recta(x, 290, 22, x, 40, 22), b = PruebaCarga.recta(x, 600, 18, x, 360, 12);
            rj.aporta(AporteE.gota(a, fija, fija, fija, fija, 1, Opciones.POR_DEFECTO));
            var c1 = PruebaCarga.k(1 - r, 0, r, V); var c2 = PruebaCarga.k(0, 1 - r, r, V);
            rj.aporta(AporteE.gota(b, c1, c1, c2, c2, 1, Opciones.POR_DEFECTO));
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), PruebaCarga.FONDO);
        rj.prensa(im);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        g.drawString("carga constante 35/65 azul-amarillo + rojo (volumen)", 20, 18);
        g.drawString("azul → amarillo con el mismo rojo en ambos extremos", 20, 346);
        for (int i = 0; i < rojos.length; i++) {
            String t = (rojos[i] * 100 + " %").replace('.', ',').replace(",0 ", " ");
            g.drawString(t, 70 + i * 180, 318); g.drawString(t, 70 + i * 180, 626);
        }
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "carga_bambu.png"));
    }
}
