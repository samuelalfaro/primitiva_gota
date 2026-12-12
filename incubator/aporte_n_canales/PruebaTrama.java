import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Trama de puntos por placa. Colores a medias tintas para que se vea variar el radio. */
public class PruebaTrama {
    static final int N = 4, W = PruebaN.W, H = PruebaN.H;

    static RejillaN escena(boolean acumula) {
        RejillaN r = new RejillaN(N, () -> acumula ? Modelo.Cmyk.acumulativa() : new Modelo.Cmyk(true));
        float[][][] cmyk = { { { .7f, .3f, 0, 0 }, { .2f, .05f, 0, 0 } }, { { 0, .1f, .8f, 0 }, { 0, .25f, .8f, 0 } }, { { 0, .1f, .2f, 0 }, { 0, .9f, .9f, 0 } } };
        for (int k = 0; k < 3; k++) r.aporta(PruebaN.gota(k).bounds().getBounds(), PruebaN.tintas(PruebaN.gota(k), cmyk[k][0], cmyk[k][1], 0.65f, k));
        return r.aporta(PruebaN.gota(2).bounds().getBounds(), PruebaN.borde(PruebaN.gota(2), PruebaPlacas.SOLO_K));
    }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        lamina(false, new File(dir, "trama.png"));
        lamina(true, new File(dir, "trama_acumula.png"));
    }

    static void lamina(boolean acumula, File destino) throws Exception {
        Estampa.Ajuste cero = Estampa.Ajuste.NINGUNO;
        Estampa.Ajuste[] perfecto = { cero, cero, cero, cero };
        Estampa.Ajuste[] taller = { new Estampa.Ajuste(-4, -2, 0), new Estampa.Ajuste(4, 2, 0), new Estampa.Ajuste(1, -3, 0.4), cero };
        float[][] placas = escena(acumula).entinta(W, H);
        String[] rot = { "Tono continuo", "Trama de 7 px", "Trama de 7 px, desajustada", "Trama de 12 px, desajustada" };
        Estampa.Trama[][] tr = { null, Estampa.Trama.clasica(7), Estampa.Trama.clasica(7), Estampa.Trama.clasica(12) };
        Estampa.Ajuste[][] aj = { perfecto, perfecto, taller, taller };
        BufferedImage out = new BufferedImage(4 * W, 2 * (H + 24), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(PruebaN.FONDO)); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        // fila de arriba: las cuatro estampas; fila de abajo: las separaciones de «Trama de 7 px, desajustada», placa a placa
        String[] canal = { "Placa C", "Placa M", "Placa Y", "Placa K" };
        float[] vacia = new float[placas[0].length];
        for (int i = 0; i < 8; i++) {
            BufferedImage im = PruebaN.lienzo(PruebaN.FONDO);
            if (i < 4) Estampa.cmyk(placas, N, im, tr[i], aj[i]);
            else {
                float[][] sola = { vacia, vacia, vacia, vacia };
                sola[i - 4] = placas[i - 4];
                Estampa.cmyk(sola, N, im, tr[2], aj[2]);
            }
            int x = i % 4 * W, y = i / 4 * (H + 24);
            g.setColor(Color.DARK_GRAY); g.drawString(i < 4 ? rot[i] : canal[i - 4], x + 10, y + 18);
            g.drawImage(im, x, y + 24, null);
        }
        g.dispose();
        ImageIO.write(out, "png", destino);
    }
}
