import espectral.AporteE;
import espectral.EspectralG;
import espectral.Pigmentos;
import espectral.RejillaE;
import pintado.Rejilla;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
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
import javax.imageio.ImageIO;

/**
 * Estudio #86: los tres parámetros de pigmento que llegan a la {@link RejillaE} (dispersión S, espesor) o al degradado (fuerza de
 * tinte). Escribe {@code parametros_km.png}, con tres columnas:
 * <ul>
 * <li>A. Dispersión: muestras de un mismo pigmento (azul ultramar y amarillo) con espesor fijo 0,4 y S = 0,25 … 4, sobre una banda
 * negra (prueba de poder cubriente de las cartas de color: la banda se ve a través de lo transparente).</li>
 * <li>B. Espesor: S = 1 y espesor 0,1 … 1,6, es decir el mismo espesor óptico S · espesor que en A, de modo que las muestras deben
 * coincidir una a una con las de A (para una sola capa solo cuenta el producto).</li>
 * <li>C. Mezcla: degradado azul → amarillo con fuerzas de tinte (0,5/2 … 2/0,5), y con dispersiones distintas (3/0,33, 1/1, 0,33/3),
 * donde se ve que la fuerza de tinte y S desplazan el verde.</li>
 * </ul>
 */
public class ParametrosKM {
    static final int W = 1000, H = 600, FONDO = 0xFFF5F1E8, NEGRO = 0x151515;

    static AporteE.Degradado col(int rgb, double s, double tinte, double espesor) {
        double[] r = Pigmentos.espectro(rgb);
        return x -> new AporteE.ColorE(r, s, tinte, espesor);
    }

    static GeomGota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return GeomGota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    static void trazo(RejillaE rj, GeomGota g, AporteE.Degradado a, AporteE.Degradado b, double altura) {
        rj.aporta(AporteE.gota(g, a, a, b, b, altura, Opciones.POR_DEFECTO));
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        int[] pig = { Pigmentos.AZUL, Pigmentos.AMARILLO };
        double[] ss = { 0.25, 0.5, 1, 2, 4 }, es = { 0.1, 0.2, 0.4, 0.8, 1.6 };
        double[][] tintes = { { 0.5, 2 }, { 0.7, 1.4 }, { 1, 1 }, { 1.4, 0.7 }, { 2, 0.5 } }, disp = { { 3, 1 / 3.0 }, { 1, 1 }, { 1 / 3.0, 3 } };
        // A y B: muestras verticales cruzando una banda negra
        for (int col = 0; col < 2; col++) {
            double x0 = 30 + col * 320;
            for (int fila = 0; fila < 2; fila++) {
                double top = 60 + fila * 230;
                trazo(rj, recta(x0 + 18, top + 100, 18, x0 + 282, top + 100, 18), col(NEGRO, 1, 1, 6), col(NEGRO, 1, 1, 6), 0);
                for (int i = 0; i < 5; i++) {
                    double x = x0 + 30 + i * 60;
                    AporteE.Degradado c = col == 0 ? col(pig[fila], ss[i], 1, 0.4) : col(pig[fila], 1, 1, es[i]);
                    trazo(rj, recta(x, top + 30, 22, x, top + 170, 22), c, c, 1 + i * 0.01);
                }
            }
        }
        // C: degradados azul → amarillo con distinta fuerza de tinte y distinta dispersión
        int xc = 670;
        for (int i = 0; i < 5; i++) {
            double y = 80 + i * 54;
            trazo(rj, recta(xc + 18, y, 18, xc + 282, y, 18), col(Pigmentos.AZUL, 1, tintes[i][0], 3), col(Pigmentos.AMARILLO, 1, tintes[i][1], 3), 1);
        }
        for (int i = 0; i < 3; i++) {
            double y = 400 + i * 54;
            trazo(rj, recta(xc + 18, y, 18, xc + 282, y, 18), col(Pigmentos.AZUL, disp[i][0], 1, 3), col(Pigmentos.AMARILLO, disp[i][1], 1, 3), 1);
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(Color.DARK_GRAY);
        g.drawString("A. Dispersión S (espesor 0,4)", 30, 24);
        g.drawString("B. Espesor (S = 1)", 350, 24);
        g.drawString("C. Mezcla azul → amarillo", 670, 24);
        for (int col = 0; col < 2; col++) for (int fila = 0; fila < 2; fila++) for (int i = 0; i < 5; i++)
            g.drawString((col == 0 ? "S " + ss[i] : "e " + es[i]).replace('.', ','), (int) (30 + col * 320 + 30 + i * 60 - 14), 60 + fila * 230 + 205);
        g.drawString("fuerza de tinte azul / amarillo", xc, 56);
        for (int i = 0; i < 5; i++) g.drawString((tintes[i][0] + " / " + tintes[i][1]).replace('.', ','), xc, 80 + i * 54 + 32);
        g.drawString("dispersión S azul / amarillo", xc, 376);
        String[] et = { "3 / 0,33", "1 / 1", "0,33 / 3" };
        for (int i = 0; i < 3; i++) g.drawString(et[i], xc, 400 + i * 54 + 32);
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "parametros_km.png"));
        System.out.printf("parametros_km.png: %.1f s%n", st.nanos() / 1e9);
    }
}
