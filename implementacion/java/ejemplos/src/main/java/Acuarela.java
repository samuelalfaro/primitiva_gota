import color.Degradado;
import color.Modelo;
import color.Oklab;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import geometria.Perfil;
import pintable.Pintable;
import pintable.composicion.Grafo;
import pintado.Pigmento;
import pintado.Rejilla;
import pintado.RejillaF;
import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: acuarela con trazos curvos (Grafos en cadena, a modo de cintas), degradados a lo largo del trazo y manchas de
 * fondo (Gotas en float), todo en la RejillaF.
 * <p>
 * Reglas de color por nodo (cadena): cada nodo lleva su función radial (centro → contorno) y la espina entre nodos es la mezcla
 * de los dos centros, de modo que el degradado a lo largo del trazo sale de los colores de los nodos. Los Grafos usan lo que el
 * Grafo ya admite ({@code Nodo.radio(Degradado)}, funciones con ARGB de 8 bits) y entran tal cual en la rejilla;
 * las manchas usan el color en float. Los trazos son Grafos de verdad (unión de cobertura y un solo color por píxel: sin nudos).
 */
public class Acuarela {
    static final int W = 720, H = 720, FONDO = 0xFFF4F1EA;

    /** Pigmento ARGB: tono y luminosidad fijos, croma y opacidad como funciones de x (0 = centro, 1 = contorno). */
    static Degradado pigmento(int rgb, double a0, DoubleUnaryOperator croma, DoubleUnaryOperator opac) {
        return x -> {
            x = Math.max(0, Math.min(1, x));
            int a = (int) Math.round(255 * Math.max(0, Math.min(1, a0 * opac.applyAsDouble(x))));
            return a << 24 | conCroma(rgb, croma.applyAsDouble(x));
        };
    }

    /** Escala el croma (a, b de Oklab) de un color sRGB opaco; el resultado se recorta a 8 bits. */
    static int conCroma(int rgb, double k) {
        double[] ok = Oklab.desdeSrgb(rgb), lin = new double[3];
        Oklab.aLineal(ok[0], ok[1] * k, ok[2] * k, lin);
        int c = 0;
        for (double v : lin) c = c << 8 | (int) Math.round(255 * Math.max(0, Math.min(1, Oklab.gam(v))));
        return c;
    }

    static int hsb(double h, double s, double b) { return Color.HSBtoRGB((float) h, (float) s, (float) b) & 0xFFFFFF; }

    /** Un trazo: cadena de 4 nodos por una curva suave; el tono va de h0 a h1 a lo largo del trazo. */
    static Grafo trazo(Random r, double altura, double h0, double h1, DoubleUnaryOperator cPig) {
        DoubleUnaryOperator oBorde = x -> 0.25 + 0.75 * x * x * x;
        double x = 80 + r.nextDouble() * (W - 160), y = 80 + r.nextDouble() * (H - 160), ang = r.nextDouble() * 2 * Math.PI, giro = (r.nextDouble() - 0.5) * 1.3;
        double paso = 90 + r.nextDouble() * 50, a0 = 0.7 + 0.25 * r.nextDouble();
        double[] radios = { 6 + 3 * r.nextDouble(), 17 + 8 * r.nextDouble(), 15 + 8 * r.nextDouble(), 5 + 3 * r.nextDouble() };
        Grafo g = new Grafo();
        Grafo.Nodo prev = null;
        for (int i = 0; i < 4; i++) {
            double h = h0 + (h1 - h0) * i / 3.0;
            Grafo.Nodo nd = g.nodo(Math.max(30, Math.min(W - 30, x)), Math.max(30, Math.min(H - 30, y)), radios[i]);
            nd.radio(pigmento(hsb(h - Math.floor(h), 0.6 + 0.3 * r.nextDouble(), 0.75 + 0.2 * r.nextDouble()), a0, cPig, oBorde));
            if (prev != null) g.arista(prev, nd);
            prev = nd;
            ang += giro; x += paso * Math.cos(ang); y += paso * Math.sin(ang);
        }
        return g.altura(altura);
    }

    /** Mancha de fondo en float: croma que baja y opacidad pequeña, para el lavado. */
    static Pintable mancha(Random r, double altura, double hue) {
        double x = 120 + r.nextDouble() * (W - 240), y = 120 + r.nextDouble() * (H - 240), ang = r.nextDouble() * Math.PI, d = 60 + r.nextDouble() * 140;
        GeomGota g = GeomGota.lineal(new Point2D.Double(x, y), 60 + r.nextDouble() * 50, new Point2D.Double(x + d * Math.cos(ang), y + d * Math.sin(ang)), 50 + r.nextDouble() * 50, Perfil.recto());
        double[] ok = Oklab.desdeSrgb(hsb(hue, 0.35, 0.92));
        Pigmento.Degradado f = u -> { u = Math.max(0, Math.min(1, u)); double k = 1 - 0.5 * u * u; return new Pigmento(ok[0], ok[1] * k, ok[2] * k, 0.22 + 0.18 * u * u); };
        return Pigmento.gota(g, f, f, f, f, altura);
    }

    static BufferedImage pinta(Modelo modelo, DoubleUnaryOperator croma, Rejilla.Estadisticas[] st) {
        Random r = new Random(2026);
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, modelo);
        Opciones op = Opciones.POR_DEFECTO;
        for (int i = 0; i < 4; i++) rj.aporta(mancha(r, i * 0.5, 0.05 + 0.25 * i));
        double[][] tonos = { { 0.58, 0.72 }, { 0.95, 0.08 }, { 0.30, 0.50 }, { 0.75, 0.90 }, { 0.10, 0.02 }, { 0.50, 0.62 }, { 0.88, 0.78 }, { 0.38, 0.20 } };
        for (int i = 0; i < tonos.length; i++) rj.aporta(trazo(r, 3 + i * 0.8 + r.nextDouble() * 0.3, tonos[i][0], tonos[i][1], croma), op);
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        st[0] = rj.prensa(im);
        return im;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        // la opacidad (x³ hacia el borde) es la misma en los tres: solo cambia el croma del pigmento
        DoubleUnaryOperator[] croma = { x -> 0.35 + 0.65 * x * x, x -> 1.0, x -> 1.5 - 0.5 * x * x };
        String[] nom = { "croma menor en el centro (0,35 → 1)", "croma idéntica (1)", "croma mayor en el centro (1,5 → 1)" };
        BufferedImage[] im = new BufferedImage[3];
        for (int i = 0; i < 3; i++) {
            Rejilla.Estadisticas[] st = new Rejilla.Estadisticas[1];
            im[i] = pinta(Modelo.OKLAB, croma[i], st);
            ImageIO.write(im[i], "png", new File(dir, "acuarela_croma" + i + ".png"));
            System.out.printf("%s: %.1f s%n", nom[i], st[0].nanos() / 1e9);
        }
        int w = 480, h = 502;
        BufferedImage m = new BufferedImage(3 * w, h, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = m.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, m.getWidth(), m.getHeight());
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for (int i = 0; i < 3; i++) {
            g.drawImage(im[i], i * w, 22, 480, 480, null);
            g.setColor(Color.DARK_GRAY); g.drawString(nom[i], i * w + 8, 15);
        }
        g.dispose();
        ImageIO.write(m, "png", new File(dir, "acuarela_croma_comparacion.png"));
    }
}
