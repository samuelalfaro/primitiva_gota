package geometria;

import common.Fuentes;
import pintado.Trazos;
import pintado.PlotterAlambre;
import pintado.PlotterSvg;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import geometria.Perfil;

/**
 * Matriz de gotas en modo alambre. Misma batería que {@link SiluetaMatriz} y {@link ColoresMatriz}:
 *
 * Filas: separación horizontal d = 5, 4, 3 de dos centros, con la espina recta,
 * en Bézier suave, en S y en ჲ (un bucle).
 * Columnas: r1 crece de 0 a 4 y r2 decrece de 4 a 0 (r1 + r2 = 4).
 *
 * Cada celda se dibuja con {@link PlotterAlambre}: contorno, pocas costillas grises,
 * radios de las dos tapas, corte central (tm) y envolvente oculta. Sin etiquetas.
 *
 * Deja la imagen en {@code alambre_matriz.png}. Las comprobaciones son mínimas
 * (la gota se construye, se traza y deja huella).
 */
public class SuiteMatriz_01_Alambre {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        if (!ok) System.out.printf("%-60s FALLA  %s%n", n, d);
    }

    static final double[] SEPARACIONES = { 5, 4, 3 };
    static final String[] FORMAS = { "recta", "suave", "S", "ჲ" };
    static final double[][] RADIOS = {
        { 0, 4 }, { 0.5, 3.5 }, { 1, 3 }, { 1.5, 2.5 }, { 2, 2 },
        { 2.5, 1.5 }, { 3, 1 }, { 3.5, 0.5 }, { 4, 0 }
    };

    static final double ESCALA = 22;          // píxeles por unidad
    public static final int CW = 300, CH = 260;      // tamaño de celda
    static final int MARGEN_X = 70, MARGEN_Y = 30;

    /** Fondo de celda (mismo tono que AlambreDemo). */
    static final Color FONDO = new Color(0xF4F1EA);

    /**
     * Contorno, pocas costillas, radios de las dos tapas, corte central (tm)
     * y envolvente oculta. Tiradores en gris suave. Sin etiquetas ni contactos.
     */
    static final Trazos.Ajustes AJUSTES = Trazos.Ajustes.POR_DEFECTO
            .conEtiquetas(false)
            .conOcultas(false)
            .conSecciones(2)     // Sin círculos intermedios
            .conRadios(true)     // r1 y r2 de las tapas
            .conContactos(true);

    /** Vectores de control (relativos a cada centro) de cada forma; y hacia arriba. */
    static GeomGota.Vec[] controles(String forma, double d) {
        return switch (forma) {
            case "suave" -> new GeomGota.Vec[] { new GeomGota.Vec(d / 3, d / 2), new GeomGota.Vec(-d / 3, d / 2) };
            case "S"     -> new GeomGota.Vec[] { new GeomGota.Vec(d / 3, d / 2), new GeomGota.Vec(-d / 3, -d / 2) };
            case "ჲ"     -> new GeomGota.Vec[] { new GeomGota.Vec(1.5 * d, 1.2 * d), new GeomGota.Vec(-1.5 * d, 1.2 * d) };
            default      -> null;
        };
    }

    public static GeomGota gota(String forma, double d, double r1, double r2, double ox, double oy) {
        Point2D c1 = new Point2D.Double(ox, oy), c2 = new Point2D.Double(ox + d * ESCALA, oy);
        GeomGota.Vec[] v = controles(forma, d);
        if (v == null) return GeomGota.lineal(c1, r1 * ESCALA, c2, r2 * ESCALA, Perfil.recto());
        return GeomGota.curva(c1, r1 * ESCALA, new GeomGota.Vec(v[0].x() * ESCALA, -v[0].y() * ESCALA),
                          c2, r2 * ESCALA, new GeomGota.Vec(v[1].x() * ESCALA, -v[1].y() * ESCALA), Perfil.recto());
    }

    /**
     * En una forma rígida el contorno del alambre es su silueta: un único trazo cerrado (un moveTo y un close), y los puntos
     * muestreados sobre él son el borde de la máscara (algo hacia un lado está dentro y hacia el otro, fuera).
     */
    static void contornoRigido(String nombre, GeomGota g) {
        var contornos = Trazos.trazos(g, AJUSTES).stream().filter(t -> t.rol() == Trazos.Rol.CONTORNO).toList();
        comprueba(nombre + ": un solo contorno", contornos.size() == 1, contornos.size() + " contornos");
        if (contornos.size() != 1) return;
        double[] c = new double[6];
        int moves = 0, closes = 0;
        for (var it = contornos.get(0).forma().getPathIterator(null); !it.isDone(); it.next()) {
            int seg = it.currentSegment(c);
            if (seg == java.awt.geom.PathIterator.SEG_MOVETO) moves++;
            if (seg == java.awt.geom.PathIterator.SEG_CLOSE) closes++;
        }
        comprueba(nombre + ": contorno cerrado", moves == 1 && closes == 1, moves + " moveTo, " + closes + " close");
        java.util.List<double[]> pts = new java.util.ArrayList<>();
        double[] ant = null;
        for (var it = new java.awt.geom.FlatteningPathIterator(contornos.get(0).forma().getPathIterator(null), 0.2); !it.isDone(); it.next()) {
            if (it.currentSegment(c) == java.awt.geom.PathIterator.SEG_CLOSE) break;
            double[] q = { c[0], c[1] };
            if (ant != null) pts.add(new double[] { (q[0] + ant[0]) / 2, (q[1] + ant[1]) / 2, q[0] - ant[0], q[1] - ant[1] });
            ant = q;
        }
        int malos = 0, n = 0;
        for (double[] p : pts) {
            double l = Math.hypot(p[2], p[3]);
            if (l < 1e-6) continue;
            double nx = -p[3] / l, ny = p[2] / l;
            boolean a = g.mascara().contiene(p[0] + 0.8 * nx, p[1] + 0.8 * ny), b = g.mascara().contiene(p[0] - 0.8 * nx, p[1] - 0.8 * ny);
            n++;
            if (a == b) malos++;
        }
        comprueba(nombre + ": el contorno es el borde de la máscara", n > 0 && malos <= Math.max(2, n / 100), malos + " de " + n + " puntos no son borde");
    }

    /** Ancho del viewBox de un SVG (tercer número del atributo). */
    static double anchoVista(String svg) {
        int i = svg.indexOf("viewBox=\"") + 9;
        return Double.parseDouble(svg.substring(i, svg.indexOf('"', i)).split(" ")[2]);
    }

    /** PlotterSvg: documento completo, vista que crece con las gotas y ciclo de vida del plotter. */
    static void svg() {
        GeomGota a = gota("suave", 5, 2, 2, 90, 100), b = gota("S", 3, 1, 3, 400, 100);
        java.io.StringWriter w1 = new java.io.StringWriter(), w2 = new java.io.StringWriter();
        try (PlotterSvg ps = new PlotterSvg(w1, AJUSTES)) { ps.plot(a); }
        try (PlotterSvg ps = new PlotterSvg(w2, AJUSTES)) { ps.plot(a); ps.plot(b); }
        String s1 = w1.toString(), s2 = w2.toString();
        comprueba("PlotterSvg: documento completo", s1.startsWith("<svg ") && s1.contains("class=\"contorno\"") && s1.trim().endsWith("</svg>"), s1.substring(0, Math.min(80, s1.length())));
        comprueba("PlotterSvg: la vista abarca todas las gotas", anchoVista(s2) > anchoVista(s1), anchoVista(s1) + " frente a " + anchoVista(s2));
        PlotterSvg vacio = new PlotterSvg(new java.io.StringWriter(), AJUSTES);   // sin etiquetas: este ciclo de vida corre también sin fuentes
        boolean lanza = false;
        try { vacio.close(); } catch (IllegalStateException e) { lanza = true; }
        comprueba("PlotterSvg: sin gotas no hay documento", lanza, "no lanza");
        PlotterSvg cerrado = new PlotterSvg(new java.io.StringWriter(), AJUSTES);
        cerrado.plot(a);
        cerrado.close();
        cerrado.close();
        lanza = false;
        try { cerrado.plot(b); } catch (IllegalStateException e) { lanza = true; }
        comprueba("PlotterSvg: cerrar dos veces vale, dibujar cerrado no", lanza, "no lanza");
    }

    public static void main(String[] args) throws Exception {
        int filas = SEPARACIONES.length * FORMAS.length, cols = RADIOS.length;
        int w = MARGEN_X + cols * CW, h = MARGEN_Y + filas * CH;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, w, h);
        g2.dispose();

        int fila = 0;
        for (String forma : FORMAS) {
            for (double d : SEPARACIONES) {
                for (int c = 0; c < cols; c++) {
                    double r1 = RADIOS[c][0], r2 = RADIOS[c][1];
                    int x0 = MARGEN_X + c * CW, y0 = MARGEN_Y + fila * CH;
                    BufferedImage celda = new BufferedImage(CW, CH, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D gc = celda.createGraphics();
                    gc.setColor(FONDO);
                    gc.fillRect(0, 0, CW, CH);
                    gc.dispose();

                    String nombre = String.format("%s d=%.0f r1=%.1f r2=%.1f", forma, d, r1, r2);
                    try {
                        GeomGota g = gota(forma, d, r1, r2, 90, CH * 0.62);
                        PlotterAlambre.sobre(celda, AJUSTES).plot(g);
                        int opacos = 0;
                        for (int y = 0; y < CH; y++)
                            for (int x = 0; x < CW; x++)
                                if ((celda.getRGB(x, y) >>> 24) != 0
                                        && (celda.getRGB(x, y) & 0xFFFFFF) != (FONDO.getRGB() & 0xFFFFFF))
                                    opacos++;
                        comprueba(nombre + ": deja huella", opacos > 0, "sin trazos");
                        if (g.arcos() != null) contornoRigido(nombre, g);
                    } catch (RuntimeException e) {
                        comprueba(nombre + ": se construye y se traza", false, e.toString());
                    }
                    Graphics2D gg = img.createGraphics();
                    gg.drawImage(celda, x0, y0, null);
                    gg.setColor(new Color(0xCCCCCC));
                    gg.drawRect(x0, y0, CW - 1, CH - 1);
                    gg.dispose();
                }
                Graphics2D gg = img.createGraphics();
                gg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                if (Fuentes.hay()) {
                    gg.setColor(Color.DARK_GRAY);
                    gg.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
                    gg.drawString(forma, 6, MARGEN_Y + fila * CH + 16);
                    gg.drawString("d = " + (int) d, 6, MARGEN_Y + fila * CH + 32);
                }
                gg.dispose();
                fila++;
            }
        }
        Graphics2D gg = img.createGraphics();
        gg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (Fuentes.hay()) {
            gg.setColor(Color.DARK_GRAY);
            gg.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            for (int c = 0; c < cols; c++)
                gg.drawString(String.format("r1 = %.1f   r2 = %.1f", RADIOS[c][0], RADIOS[c][1]),
                        MARGEN_X + c * CW + 8, 18);
        }
        gg.dispose();

        ImageIO.write(img, "png", new File("suite_matriz_01_alambre.png"));

        svg();

        System.out.printf("%n%d pruebas, %d fallos%n", pruebas, fallos);
        if (fallos > 0) System.exit(1);
    }
}
