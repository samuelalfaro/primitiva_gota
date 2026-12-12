import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Placas CMYK desajustadas: el contorno en solo K (calado o sobreimpreso) frente a un negro compuesto. */
public class PruebaPlacas {
    static final int N = 3, W = PruebaN.W, H = PruebaN.H;
    static final float[] SOLO_K = { 0, 0, 0, 1 }, COMPUESTO = { 1, 1, 1, 0 };

    static RejillaN escena(float[] negro, boolean sobreimprime, boolean conColor) {
        RejillaN r = new RejillaN(N, () -> new Modelo.Cmyk(sobreimprime));
        float[][][] cmyk = { { { 1, .6f, 0, 0 }, { 1, .6f, 0, 0 } }, { { 0, .15f, 1, 0 }, { 0, .15f, 1, 0 } }, { { 0, .9f, .9f, 0 }, { 0, .15f, 1, 0 } } };
        if (conColor)
            for (int k = 0; k < 3; k++) r.aporta(PruebaN.gota(k).bounds().getBounds(), PruebaN.tintas(PruebaN.gota(k), cmyk[k][0], cmyk[k][1], 0.8f, k));
        return r.aporta(PruebaN.gota(2).bounds().getBounds(), PruebaN.borde(PruebaN.gota(2), negro));
    }

    public static void main(String[] args) throws Exception {
        Estampa.Ajuste cero = Estampa.Ajuste.NINGUNO;
        Estampa.Ajuste[] perfecto = { cero, cero, cero, cero };
        // C, M, Y, K: un desajuste cualquiera de taller
        Estampa.Ajuste[] taller = { new Estampa.Ajuste(-4, -2, 0), new Estampa.Ajuste(4, 2, 0), new Estampa.Ajuste(1, -3, 0.4), cero };
        // exagerado: cian y magenta en sentidos opuestos
        Estampa.Ajuste[] pop = { new Estampa.Ajuste(-7, -4, 0), new Estampa.Ajuste(7, 4, 0), cero, cero };

        // control: sin desajuste y sobre blanco, las placas deben dar lo mismo que la rejilla directa
        BufferedImage a = PruebaN.lienzo(0xFFFFFFFF), b = PruebaN.lienzo(0xFFFFFFFF);
        escena(SOLO_K, false, true).prensa(a);
        Estampa.cmyk(escena(SOLO_K, false, true).entinta(W, H), N, b, perfecto);
        int[] d = PruebaN.diferencia(a, b);
        System.out.printf("control: %d px distintos, max %d%n", d[0], d[1]);

        String[] rot = { "Registro perfecto", "Desajuste, contorno K calado", "Desajuste, contorno K sobreimpreso",
                         "Desajuste, contorno en negro compuesto", "Negro compuesto, C y M exagerados", "Solo K, C y M exagerados" };
        RejillaN[] esc = { escena(SOLO_K, true, true), escena(SOLO_K, false, true), escena(SOLO_K, true, true),
                           escena(COMPUESTO, false, true), escena(COMPUESTO, false, false), escena(SOLO_K, false, false) };
        Estampa.Ajuste[][] aj = { perfecto, taller, taller, taller, pop, pop };
        BufferedImage out = new BufferedImage(2 * W, 3 * (H + 24), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(PruebaN.FONDO)); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        for (int i = 0; i < 6; i++) {
            BufferedImage im = PruebaN.lienzo(PruebaN.FONDO);
            Estampa.cmyk(esc[i].entinta(W, H), N, im, aj[i]);
            int x = i % 2 * W, y = i / 2 * (H + 24);
            g.setColor(Color.DARK_GRAY); g.drawString(rot[i], x + 10, y + 18);
            g.drawImage(im, x, y + 24, null);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args.length > 0 ? args[0] : ".", "placas.png"));
    }
}
