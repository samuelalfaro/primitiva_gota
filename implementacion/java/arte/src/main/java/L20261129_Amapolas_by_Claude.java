import color.Degradado;
import color.Oklab;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import geometria.composicion.Grafo;
import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.Aporte;
import pintado.Rejilla;
import pintado.RejillaF;

/**
 * L20261129_Amapolas_by_Claude — lámina a la acuarela (primer intento, sin retoques) sobre la RejillaF del estudio #86.
 * <p>
 * Técnica «acuarela» de la comparativa de croma: el pigmento mantiene la croma de centro a contorno y la opacidad sube hacia el
 * borde (x³), así que cada mancha lleva el aro de pigmento acumulado. Tallos y hojas son Grafos en cadena (ancho en el medio,
 * fino en los extremos, un tono por nodo para el degradado a lo largo); los pétalos, el corazón y las salpicaduras son Gotas con
 * el color en float; los lavados de fondo, Gotas casi transparentes. El orden de apilado lo manda la altura, no el de emisión.
 * Escribe amapolas_by_claude.png.
 */
public class L20261129_Amapolas_by_Claude {
    static final int W = 720, H = 900, FONDO = 0xFFF5F1E8;
    static final DoubleUnaryOperator BORDE = x -> 0.25 + 0.75 * x * x * x;

    static int hsb(double h, double s, double b) { return Color.HSBtoRGB((float) h, (float) s, (float) b) & 0xFFFFFF; }

    /** Pigmento en float: croma constante, opacidad a0·BORDE(x). */
    static Aporte.Degradado pig(int rgb, double a0) {
        double[] ok = Oklab.desdeSrgb(rgb);
        return x -> { x = Math.max(0, Math.min(1, x)); return new Aporte.Color(ok[0], ok[1], ok[2], Math.min(1, a0 * BORDE.applyAsDouble(x))); };
    }

    /** Pigmento ARGB para los Grafos (el Grafo admite funciones por nodo; entran por el puente de 8 bits). */
    static Degradado pigArgb(int rgb, double a0) {
        return x -> { x = Math.max(0, Math.min(1, x)); return (int) Math.round(255 * Math.min(1, a0 * BORDE.applyAsDouble(x))) << 24 | rgb; };
    }

    static Aporte.GeometriaF mancha(double x1, double y1, double r1, double x2, double y2, double r2, int rgb, double a0, double altura) {
        Aporte.Degradado f = pig(rgb, a0);
        return Aporte.gota(Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto()), f, f, f, f, altura, Opciones.POR_DEFECTO);
    }

    /** Cadena de nodos (x, y, radio, tono); el degradado a lo largo sale de los tonos de los nodos. */
    static Grafo cadena(double[][] n, double sat, double val, double a0, double altura) {
        Grafo g = new Grafo();
        Grafo.Nodo prev = null;
        for (double[] p : n) {
            Grafo.Nodo nd = g.nodo(p[0], p[1], p[2]).radio(pigArgb(hsb(p[3], sat, val), a0));
            if (prev != null) g.arista(prev, nd);
            prev = nd;
        }
        return g.altura(altura);
    }

    static void flor(RejillaF rj, Random r, double cx, double cy, double escala, double altura0) {
        for (int k = 0; k < 6; k++) {
            double ang = (k + r.nextDouble() * 0.5) * 2 * Math.PI / 6 + 0.3;
            double ini = 10 * escala, largo = (62 + 22 * r.nextDouble()) * escala;
            double r2 = (40 + 12 * r.nextDouble()) * escala;
            int rgb = hsb(0.005 + 0.025 * r.nextDouble(), 0.8 + 0.15 * r.nextDouble(), 0.82 + 0.15 * r.nextDouble());
            rj.aporta(mancha(cx + ini * Math.cos(ang), cy + ini * Math.sin(ang), 9 * escala, cx + (ini + largo) * Math.cos(ang), cy + (ini + largo) * Math.sin(ang), r2, rgb, 0.55 + 0.25 * r.nextDouble(), altura0 + k * 0.25));
        }
        // corazón oscuro y estambres
        rj.aporta(mancha(cx - 3, cy - 2, 13 * escala, cx + 3, cy + 2, 11 * escala, hsb(0.78, 0.5, 0.25), 0.9, altura0 + 3));
        for (int k = 0; k < 14; k++) {
            double a = r.nextDouble() * 2 * Math.PI, d = (22 + 14 * r.nextDouble()) * escala;
            rj.aporta(mancha(cx + d * Math.cos(a), cy + d * Math.sin(a), 2.5, cx + d * Math.cos(a) + 1, cy + d * Math.sin(a) + 1, 2.5, hsb(0.75, 0.4, 0.2), 0.9, altura0 + 3.5));
        }
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(1129);
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, RejillaF.Modelo.OKLAB);
        Opciones op = Opciones.POR_DEFECTO;
        // lavados de fondo
        rj.aporta(mancha(360, 280, 190, 400, 340, 170, hsb(0.13, 0.35, 0.96), 0.45, 0.0));
        rj.aporta(mancha(120, 700, 120, 260, 780, 110, hsb(0.55, 0.30, 0.95), 0.40, 0.5));
        rj.aporta(mancha(600, 200, 100, 660, 330, 90, hsb(0.95, 0.25, 0.97), 0.40, 1.0));
        rj.aporta(mancha(500, 760, 120, 620, 700, 100, hsb(0.30, 0.30, 0.94), 0.35, 1.5));
        // tallos
        rj.aporta(Aporte.de(cadena(new double[][] { { 390, 330, 5, 0.30 }, { 372, 470, 5, 0.31 }, { 395, 650, 6, 0.33 }, { 380, 880, 7, 0.35 } }, 0.6, 0.6, 0.9, 3.0), op));
        rj.aporta(Aporte.de(cadena(new double[][] { { 190, 550, 5, 0.31 }, { 215, 660, 5, 0.33 }, { 250, 770, 6, 0.34 }, { 290, 890, 7, 0.36 } }, 0.6, 0.6, 0.9, 3.0), op));
        rj.aporta(Aporte.de(cadena(new double[][] { { 560, 500, 5, 0.30 }, { 545, 620, 5, 0.32 }, { 500, 740, 6, 0.33 }, { 470, 890, 7, 0.35 } }, 0.6, 0.6, 0.9, 3.0), op));
        // hojas
        rj.aporta(Aporte.de(cadena(new double[][] { { 378, 580, 3, 0.28 }, { 450, 530, 15, 0.31 }, { 540, 525, 12, 0.34 }, { 610, 470, 3, 0.37 } }, 0.65, 0.65, 0.8, 4.0), op));
        rj.aporta(Aporte.de(cadena(new double[][] { { 225, 705, 3, 0.30 }, { 160, 690, 14, 0.33 }, { 95, 715, 11, 0.36 }, { 40, 700, 3, 0.39 } }, 0.65, 0.62, 0.8, 4.0), op));
        rj.aporta(Aporte.de(cadena(new double[][] { { 508, 730, 3, 0.29 }, { 575, 705, 13, 0.32 }, { 640, 725, 10, 0.35 }, { 690, 690, 3, 0.38 } }, 0.65, 0.66, 0.8, 4.0), op));
        // flores
        flor(rj, r, 390, 300, 1.25, 6);
        flor(rj, r, 190, 520, 1.0, 8);
        flor(rj, r, 560, 470, 1.05, 10);
        // salpicaduras
        for (int i = 0; i < 18; i++) {
            double x = 40 + r.nextDouble() * (W - 80), y = 40 + r.nextDouble() * (H - 80), rr = 2 + 5 * r.nextDouble();
            boolean roja = r.nextBoolean();
            rj.aporta(mancha(x, y, rr, x + 1, y + 1, rr, roja ? hsb(0.01, 0.85, 0.85) : hsb(0.33, 0.6, 0.6), 0.75, 13));
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        File png = new File(dir, "amapolas_by_claude.png");
        ImageIO.write(im, "png", png);
        System.out.printf("L20261129_Amapolas_by_Claude -> %s (%.1f s, profundidad máxima %d)%n", png.getAbsolutePath(), st.nanos() / 1e9, st.maxProfundidad());
    }
}
