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
 * Estudio #86: la carga del pincel ({@link Carga}). Escribe {@code carga_pincel.png}:
 * A. porcentajes de rojo (0–20 %) sobre una mezcla 50/50 de ultramar y amarillo, por volumen (izquierda) y percibida (derecha);
 * B. carga distinta en cada extremo de la pincelada, y carga que cambia a lo ancho (centro amarillo, borde azul);
 * C. pincel de dos colores (lado normal azul, lado contra amarillo, el centro comparte la mezcla);
 * D. tallos de azul a amarillo con 0, 5 y 10 % de rojo (volumen a la izquierda, percibida a la derecha).
 */
public class PruebaCarga {
    static final int W = 1000, H = 740, FONDO = 0xFFF5F1E8;
    static final Carga.Pigmento AZ = Carga.Pigmento.de(TresPigmentosE_by_Claude.AZUL, 0.4, 1.6), AM = Carga.Pigmento.de(TresPigmentosE_by_Claude.AMARILLO, 3, 0.8), RO = Carga.Pigmento.de(TresPigmentosE_by_Claude.ROJO, 1.5, 1);
    public static final Carga.Pigmento[] P = { AZ, AM, RO };
    public static final double ESP = 2;

    public static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    public static AporteE.Degradado k(double a, double m, double r, Carga.Concentracion c) {
        return Carga.carga(P, new double[] { a, m, r }, c, x -> ESP);
    }

    static void trazo(RejillaE rj, Gota g, AporteE.Degradado a, AporteE.Degradado b, double altura) {
        rj.aporta(AporteE.gota(g, a, a, b, b, altura, Opciones.POR_DEFECTO));
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        Carga.Concentracion V = Carga.Concentracion.VOLUMEN, Q = Carga.Concentracion.PERCIBIDA;
        double[] rojos = { 0, 0.02, 0.05, 0.1, 0.2 };
        // A
        for (int i = 0; i < 5; i++) {
            double y = 70 + i * 56, r = rojos[i];
            AporteE.Degradado v = k(0.5 * (1 - r), 0.5 * (1 - r), r, V), q = k(0.5 * (1 - r), 0.5 * (1 - r), r, Q);
            trazo(rj, recta(30, y, 20, 250, y, 20), v, v, 1);
            trazo(rj, recta(270, y, 20, 490, y, 20), q, q, 1);
        }
        // B1: carga distinta en cada extremo (azul → amarillo, sin y con 5 % de rojo)
        trazo(rj, recta(520, 70, 20, 980, 70, 20), k(1, 0, 0, V), k(0, 1, 0, V), 1);
        trazo(rj, recta(520, 126, 20, 980, 126, 20), k(0.95, 0, 0.05, V), k(0, 0.95, 0.05, V), 1);
        // B2: carga que cambia a lo ancho (centro amarillo, borde azul), y al revés
        AporteE.Degradado ancho1 = Carga.carga(P, x -> new double[] { x, 1 - x, 0.04 }, V, x -> ESP);
        AporteE.Degradado ancho2 = Carga.carga(P, x -> new double[] { 1 - x, x, 0.04 }, V, x -> ESP);
        trazo(rj, recta(520, 196, 26, 740, 196, 26), ancho1, ancho1, 1);
        trazo(rj, recta(760, 196, 26, 980, 196, 26), ancho2, ancho2, 1);
        // C: pincel de dos colores, el centro comparte la mezcla
        for (int i = 0; i < 2; i++) {
            double r = i == 0 ? 0.05 : 0, y = 290 + i * 70;
            AporteE.Degradado n = Carga.carga(P, x -> new double[] { 0.5 + 0.45 * x, 0.5 - 0.45 * x, r }, V, x -> ESP);
            AporteE.Degradado c = Carga.carga(P, x -> new double[] { 0.5 - 0.45 * x, 0.5 + 0.45 * x, r }, V, x -> ESP);
            rj.aporta(AporteE.gota(recta(520, y, 28, 980, y, 28), n, c, n, c, 1, Opciones.POR_DEFECTO));
        }
        // D: tallos
        double[] rd = { 0, 0.05, 0.1 };
        for (int m = 0; m < 2; m++) for (int i = 0; i < 3; i++) {
            double x = 545 + m * 230 + i * 80, r = rd[i];
            Carga.Concentracion c = m == 0 ? V : Q;
            trazo(rj, recta(x, 700, 20, x, 450, 14), k(1 - r, 0, r, c), k(0, 1 - r, r, c), 1);
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(Color.DARK_GRAY);
        g.drawString("A. 50/50 azul-amarillo + rojo: volumen | percibida", 30, 24);
        for (int i = 0; i < 5; i++) g.drawString(String.format("%d %% rojo", Math.round(rojos[i] * 100)), 30, 70 + i * 56 + 33);
        g.drawString("B. extremos distintos; centro amarillo / borde azul y al revés", 520, 24);
        g.drawString("0 % rojo", 520, 70 + 33); g.drawString("5 % rojo", 520, 126 + 33);
        g.drawString("C. pincel de dos colores (5 % rojo arriba, sin rojo abajo)", 520, 250);
        g.drawString("D. tallos azul → amarillo con 0 / 5 / 10 % de rojo: volumen | percibida", 520, 425);
        for (int m = 0; m < 2; m++) for (int i = 0; i < 3; i++) g.drawString(Math.round(rd[i] * 100) + " %", 535 + m * 230 + i * 80, 730);
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "carga_pincel.png"));
        System.out.printf("carga_pincel.png: %.1f s%n", st.nanos() / 1e9);
    }
}
