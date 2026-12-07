import color.Degradado;
import color.Oklab;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import geometria.AporteR;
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
 * L20261129_Amapolas2_by_Claude — segunda lámina a la acuarela (nueva lámina, no retoque de L20261129_Amapolas_by_Claude) sobre la RejillaF del estudio #86.
 * Perfecciona la técnica: pétalos anchos en dos filas, pigmento más hondo en la base y más claro en la punta (las funciones de los dos
 * extremos de la gota son distintas), nervio sutil, hojas con un lado más oscuro (Nodo.radios) y lavados de fondo superpuestos.
 * <p>
 * Técnica «acuarela» de la comparativa de croma: el pigmento mantiene la croma de centro a contorno y la opacidad sube hacia el
 * borde (x³), así que cada mancha lleva el aro de pigmento acumulado. Tallos y hojas son Grafos en cadena (ancho en el medio,
 * fino en los extremos, un tono por nodo para el degradado a lo largo); los pétalos, el corazón y las salpicaduras son Gotas con
 * el color en float; los lavados de fondo, Gotas casi transparentes. El orden de apilado lo manda la altura, no el de emisión.
 * Escribe amapolas2_by_claude.png.
 */
public class L20261129_Amapolas2_by_Claude {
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

    static void petalo(RejillaF rj, Random r, double cx, double cy, double ang, double ini, double largo, double r1, double r2, double a0, double altura, double tono) {
        int base = hsb(tono - 0.015, 0.9, 0.62 + 0.08 * r.nextDouble()), punta = hsb(tono + 0.02, 0.78, 0.95);
        Aporte.Degradado fb = pig(base, a0);
        Aporte.Degradado fp = pig(punta, a0 * 0.9);
        double ca = Math.cos(ang), sa = Math.sin(ang);
        Gota g = Gota.lineal(new Point2D.Double(cx + ini * ca, cy + ini * sa), r1, new Point2D.Double(cx + (ini + largo) * ca, cy + (ini + largo) * sa), r2, Perfil.recto());
        rj.aporta(Aporte.gota(g, fb, fb, fp, fp, altura, Opciones.POR_DEFECTO));
        // nervio: trazo fino y oscuro a lo largo del eje
        rj.aporta(mancha(cx + (ini + 4) * ca, cy + (ini + 4) * sa, 1.6, cx + (ini + largo * 0.8) * ca, cy + (ini + largo * 0.8) * sa, 1.0, hsb(tono - 0.02, 0.9, 0.5), 0.35, altura + 0.05));
    }

    static void flor(RejillaF rj, Random r, double cx, double cy, double escala, double altura0) {
        double giro = r.nextDouble() * 2 * Math.PI;
        for (int k = 0; k < 5; k++) {       // fila exterior: cinco pétalos anchos, más pálidos y por debajo
            double ang = giro + (k + 0.3 * r.nextDouble()) * 2 * Math.PI / 5;
            petalo(rj, r, cx, cy, ang, 6 * escala, (48 + 14 * r.nextDouble()) * escala, 20 * escala, (46 + 8 * r.nextDouble()) * escala, 0.6 + 0.15 * r.nextDouble(), altura0 + k * 0.2, 0.012 + 0.015 * r.nextDouble());
        }
        for (int k = 0; k < 4; k++) {       // fila interior: cuatro pétalos más cortos, más hondos y por encima
            double ang = giro + 0.6 + (k + 0.4 * r.nextDouble()) * 2 * Math.PI / 4;
            petalo(rj, r, cx, cy, ang, 4 * escala, (30 + 10 * r.nextDouble()) * escala, 15 * escala, (32 + 6 * r.nextDouble()) * escala, 0.7 + 0.15 * r.nextDouble(), altura0 + 1.5 + k * 0.2, 0.005 + 0.01 * r.nextDouble());
        }
        rj.aporta(mancha(cx - 3, cy - 2, 13 * escala, cx + 3, cy + 2, 11 * escala, hsb(0.78, 0.5, 0.22), 0.92, altura0 + 3));
        for (int k = 0; k < 18; k++) {
            double a = r.nextDouble() * 2 * Math.PI, d = (20 + 14 * r.nextDouble()) * escala;
            rj.aporta(mancha(cx + d * Math.cos(a), cy + d * Math.sin(a), 2.6, cx + d * Math.cos(a) + 1, cy + d * Math.sin(a) + 1, 2.6, hsb(0.75, 0.4, 0.18), 0.9, altura0 + 3.5));
        }
    }

    /** Función de un lado de la hoja: el mismo centro en los dos lados (el centro es único) y el borde propio de cada lado. */
    static Degradado lado(int centro, int borde, double a0) {
        return x -> {
            x = Math.max(0, Math.min(1, x));
            int rgb = 0;
            for (int sh = 16; sh >= 0; sh -= 8)
                rgb |= (int) Math.round(((centro >> sh) & 255) * (1 - x) + ((borde >> sh) & 255) * x) << sh;
            return (int) Math.round(255 * Math.min(1, a0 * BORDE.applyAsDouble(x))) << 24 | rgb;
        };
    }

    /** Hoja: cadena con un lado más oscuro (en los nodos interiores, de grado 2, una función por lado). */
    static Grafo hoja(double[][] n, double altura) {
        Grafo g = new Grafo();
        Grafo.Nodo prev = null;
        for (int i = 0; i < n.length; i++) {
            double[] p = n[i];
            Grafo.Nodo nd = g.nodo(p[0], p[1], p[2]);
            int centro = hsb(p[3], 0.65, 0.66);
            if (i == 0 || i == n.length - 1) nd.radio(lado(centro, centro, 0.8));
            else nd.radios(lado(centro, hsb(p[3], 0.6, 0.82), 0.8), lado(centro, hsb(p[3] + 0.02, 0.8, 0.42), 0.8));
            if (prev != null) g.arista(prev, nd);
            prev = nd;
        }
        return g.altura(altura);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(1129);
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, RejillaF.Modelo.OKLAB);
        Opciones op = Opciones.POR_DEFECTO;
        // lavados de fondo, superpuestos
        rj.aporta(mancha(360, 280, 190, 400, 340, 170, hsb(0.12, 0.40, 0.97), 0.45, 0.0));
        rj.aporta(mancha(120, 700, 120, 260, 780, 110, hsb(0.55, 0.32, 0.95), 0.42, 0.4));
        rj.aporta(mancha(600, 200, 100, 660, 330, 90, hsb(0.95, 0.28, 0.97), 0.42, 0.8));
        rj.aporta(mancha(500, 760, 130, 620, 700, 100, hsb(0.30, 0.32, 0.94), 0.38, 1.2));
        rj.aporta(mancha(250, 150, 90, 120, 260, 70, hsb(0.58, 0.22, 0.97), 0.35, 1.6));
        rj.aporta(mancha(330, 620, 110, 440, 560, 90, hsb(0.08, 0.30, 0.97), 0.32, 2.0));
        // tallos
        rj.aporta(Aporte.de(cadena(new double[][] { { 390, 330, 7, 0.30 }, { 372, 470, 7, 0.32 }, { 395, 650, 8, 0.34 }, { 380, 880, 9, 0.36 } }, 0.7, 0.5, 0.95, 3.0), op));
        rj.aporta(Aporte.de(cadena(new double[][] { { 190, 550, 6, 0.31 }, { 215, 660, 7, 0.33 }, { 250, 770, 8, 0.35 }, { 290, 890, 9, 0.37 } }, 0.7, 0.5, 0.95, 3.0), op));
        rj.aporta(Aporte.de(cadena(new double[][] { { 560, 500, 6, 0.30 }, { 545, 620, 7, 0.32 }, { 500, 740, 8, 0.34 }, { 470, 890, 9, 0.36 } }, 0.7, 0.5, 0.95, 3.0), op));
        // hojas
        rj.aporta(Aporte.de(hoja(new double[][] { { 378, 580, 3, 0.28 }, { 450, 530, 17, 0.31 }, { 540, 525, 14, 0.34 }, { 610, 470, 3, 0.37 } }, 4.0), op));
        rj.aporta(Aporte.de(hoja(new double[][] { { 225, 705, 3, 0.30 }, { 160, 690, 16, 0.33 }, { 95, 715, 13, 0.36 }, { 40, 700, 3, 0.39 } }, 4.0), op));
        rj.aporta(Aporte.de(hoja(new double[][] { { 508, 730, 3, 0.29 }, { 575, 705, 15, 0.32 }, { 640, 725, 12, 0.35 }, { 690, 690, 3, 0.38 } }, 4.0), op));
        // flores
        flor(rj, r, 390, 300, 1.25, 6);
        flor(rj, r, 190, 520, 1.0, 8);
        flor(rj, r, 560, 470, 1.05, 10);
        // salpicaduras
        for (int i = 0; i < 12; i++) {
            double x = 40 + r.nextDouble() * (W - 80), y = 40 + r.nextDouble() * (H - 80), rr = 2 + 5 * r.nextDouble();
            boolean roja = true;
            rj.aporta(mancha(x, y, rr, x + 1, y + 1, rr, hsb(0.01, 0.85, 0.7), 0.75, 13));
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        File png = new File(dir, "amapolas2_by_claude.png");
        ImageIO.write(im, "png", png);
        System.out.printf("L20261129_Amapolas2_by_Claude -> %s (%.1f s, profundidad máxima %d)%n", png.getAbsolutePath(), st.nanos() / 1e9, st.maxProfundidad());
    }
}
