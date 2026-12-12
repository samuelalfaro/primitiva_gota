import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Trama de puntos por placa. Colores a medias tintas para que se vea variar el radio. */
public class PruebaTrama {
    static final int N = 4, W = PruebaN.W, H = PruebaN.H;

    static RejillaN escena() {
        RejillaN r = new RejillaN(N, () -> new Modelo.Cmyk(true));
        float[][][] cmyk = { { { .7f, .3f, 0, 0 }, { .2f, .05f, 0, 0 } }, { { 0, .1f, .8f, 0 }, { 0, .25f, .8f, 0 } }, { { 0, .1f, .2f, 0 }, { 0, .9f, .9f, 0 } } };
        for (int k = 0; k < 3; k++) r.aporta(PruebaN.gota(k).bounds().getBounds(), PruebaN.tintas(PruebaN.gota(k), cmyk[k][0], cmyk[k][1], 1, k));
        return r.aporta(PruebaN.gota(2).bounds().getBounds(), PruebaN.borde(PruebaN.gota(2), PruebaPlacas.SOLO_K));
    }

    public static void main(String[] args) throws Exception {
        Estampa.Ajuste cero = Estampa.Ajuste.NINGUNO;
        Estampa.Ajuste[] perfecto = { cero, cero, cero, cero };
        Estampa.Ajuste[] taller = { new Estampa.Ajuste(-4, -2, 0), new Estampa.Ajuste(4, 2, 0), new Estampa.Ajuste(1, -3, 0.4), cero };
        float[][] placas = escena().entinta(W, H);
        String[] rot = { "Tono continuo", "Trama de 7 px", "Trama de 7 px, desajustada", "Trama de 12 px, desajustada" };
        Estampa.Trama[][] tr = { null, Estampa.Trama.clasica(7), Estampa.Trama.clasica(7), Estampa.Trama.clasica(12) };
        Estampa.Ajuste[][] aj = { perfecto, perfecto, taller, taller };
        BufferedImage out = new BufferedImage(2 * W, 2 * (H + 24), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(PruebaN.FONDO)); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        for (int i = 0; i < 4; i++) {
            BufferedImage im = PruebaN.lienzo(PruebaN.FONDO);
            Estampa.cmyk(placas, N, im, tr[i], aj[i]);
            int x = i % 2 * W, y = i / 2 * (H + 24);
            g.setColor(Color.DARK_GRAY); g.drawString(rot[i], x + 10, y + 18);
            g.drawImage(im, x, y + 24, null);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args.length > 0 ? args[0] : ".", "trama.png"));
    }
}
