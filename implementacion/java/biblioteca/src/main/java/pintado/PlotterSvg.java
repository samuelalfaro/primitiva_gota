package pintado;

import geometria.forma.Camino;
import geometria.GeomGota;
import geometria.Geometria;
import pintable.Grupo;
import geometria.Visitante;
import java.awt.Shape;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Dibuja gotas en modo alambre como un documento SVG. Cada trazo es un {@code <path>} con la clase de su
 * {@link Trazos.Rol}; el estilo va en un bloque {@code <style>} (generado desde el propio enum), de modo que se puede
 * retocar en el SVG sin regenerarlo.
 *
 * <p>Un SVG necesita su vista antes que su contenido, así que el plotter acumula los trazos y escribe el documento en
 * {@link #close()}; la vista es la unión de los límites de las gotas dibujadas, más un margen:
 * <pre>{@code
 * try (PlotterSvg svg = PlotterSvg.a(Path.of("gota.svg"))) {
 *     svg.plot(gota);
 * }
 * }</pre>
 *
 * Comparte con {@link Plotter} solo el prefijo del nombre y el verbo {@code plot}: no la implementa, a propósito, hasta que
 * se vean las necesidades de todos los plotters. Los trazos los calcula {@link Trazos}, igual que en {@link PlotterAlambre}.
 */
public final class PlotterSvg implements AutoCloseable {

    private static final double MARGEN = 30;

    private final Writer out;
    private final Trazos.Ajustes ajustes;
    private final StringBuilder cuerpo = new StringBuilder();
    private Rectangle2D vista;
    private boolean cerrado;

    /** Escribe en {@code out}, que se cierra con {@link #close()}. */
    public PlotterSvg(Writer out) {
        this(out, Trazos.Ajustes.POR_DEFECTO);
    }

    public PlotterSvg(Writer out, Trazos.Ajustes ajustes) {
        this.out = Objects.requireNonNull(out, "out");
        this.ajustes = Objects.requireNonNull(ajustes, "ajustes");
    }

    /** Escribe en el fichero {@code destino} (UTF-8), que se crea al cerrar el plotter. */
    public static PlotterSvg a(Path destino) throws IOException {
        return a(destino, Trazos.Ajustes.POR_DEFECTO);
    }

    public static PlotterSvg a(Path destino, Trazos.Ajustes ajustes) throws IOException {
        return new PlotterSvg(Files.newBufferedWriter(destino, StandardCharsets.UTF_8), ajustes);
    }

    /** Añade la gota con los ajustes de este plotter. */
    public void plot(GeomGota gota) {
        plot(gota, ajustes);
    }

    /** Añade la gota con los ajustes indicados (no cambian los del plotter). */
    public void plot(GeomGota gota, Trazos.Ajustes aj) {
        Objects.requireNonNull(gota, "gota");
        Objects.requireNonNull(aj, "ajustes");
        if (cerrado) throw new IllegalStateException("el plotter está cerrado");
        cuerpo.append(paths(Trazos.trazos(gota, aj)));
        amplia(gota.bounds());
    }

    /** Añade la geometría con los ajustes de este plotter. */
    public void plot(Geometria geometria) {
        plot(geometria, ajustes);
    }

    /**
     * Añade las gotas de la geometría con los ajustes indicados. Cada {@link Grupo} sale como un {@code <g>} (con su
     * {@code label} como {@code id}, si lo tiene) y cada hoja con {@code label} también, de modo que la estructura de la
     * composición se conserva en el SVG.
     */
    public void plot(Geometria geometria, Trazos.Ajustes aj) {
        Objects.requireNonNull(geometria, "geometria");
        Objects.requireNonNull(aj, "ajustes");
        if (cerrado) throw new IllegalStateException("el plotter está cerrado");
        geometria.acepta(new Visitante() {
            @Override public void hoja(Geometria h) {
                boolean g = h.label() != null;
                if (g) abre(h.label());
                for (Camino c : h.caminos()) cuerpo.append(paths(Trazos.trazos(c, aj)));
                if (g) cuerpo.append("</g>\n");
            }
            @Override public boolean entra(geometria.Geometria g) { abre(g.label()); return true; }
            @Override public void sale(geometria.Geometria g) { cuerpo.append("</g>\n"); }
        });
        amplia(geometria.bounds());
    }

    private void abre(String label) {
        cuerpo.append(label == null ? "<g>\n" : "<g id=\"" + atributo(label) + "\">\n");
    }

    private void amplia(Rectangle2D b) {
        if (b.isEmpty() && b.getWidth() == 0 && b.getHeight() == 0 && b.getX() == 0 && b.getY() == 0) return;   // grupo vacío
        if (vista == null) vista = new Rectangle2D.Double(b.getX(), b.getY(), b.getWidth(), b.getHeight()); else vista.add(b);
    }

    private static String atributo(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Escribe el documento y cierra el destino. Cerrar de nuevo no hace nada; sin gotas dibujadas no hay vista y falla. */
    @Override
    public void close() {
        if (cerrado) return;
        cerrado = true;
        try (Writer w = out) {
            if (vista == null) throw new IllegalStateException("no se ha dibujado ninguna gota");
            escribe(cuerpo.toString(), vista, w);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Escribe el SVG con la vista dada (en coordenadas de imagen) más un margen. */
    static void escribe(List<Trazos.Trazo> trazos, Rectangle2D vista, Writer out) throws IOException {
        escribe(paths(trazos), vista, out);
    }

    private static String paths(List<Trazos.Trazo> trazos) {
        StringBuilder sb = new StringBuilder();
        for (Trazos.Trazo t : trazos) {
            if (t.texto() != null)   // las etiquetas se escriben como texto SVG: no hacen falta fuentes del sistema para exportar
                sb.append("<text class=\"").append(t.rol().clase).append("\" x=\"").append(num(t.x())).append("\" y=\"").append(num(t.y()))
                  .append("\">").append(atributo(t.texto())).append("</text>\n");
            else
                sb.append("<path class=\"").append(t.rol().clase).append("\" d=\"").append(camino(t.forma())).append("\"/>\n");
        }
        return sb.toString();
    }

    private static void escribe(String cuerpo, Rectangle2D vista, Writer out) throws IOException {
        double x = vista.getX() - MARGEN, y = vista.getY() - MARGEN;
        double w = vista.getWidth() + 2 * MARGEN, h = vista.getHeight() + 2 * MARGEN;
        out.write(String.format(Locale.ROOT,
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"%s %s %s %s\" width=\"%s\" height=\"%s\">%n",
            num(x), num(y), num(w), num(h), num(w), num(h)));
        out.write("<style>\n");
        out.write("  path { fill: none; stroke-linecap: round; stroke-linejoin: round; }\n");
        out.write("  text { font: bold 11px sans-serif; text-anchor: middle; dominant-baseline: central; }\n");
        for (Trazos.Rol r : Trazos.Rol.values()) {
            String op = r.color.getAlpha() == 255 ? "" : " stroke-opacity: " + num(r.color.getAlpha() / 255.0) + ";";
            String fop = r.color.getAlpha() == 255 ? "" : " fill-opacity: " + num(r.color.getAlpha() / 255.0) + ";";
            out.write(String.format(Locale.ROOT, "  .%s { stroke: %s; stroke-width: %s;%s%s%s }%n", r.clase, rgb(r),
                num(r.ancho),
                r.guiones == null ? "" : " stroke-dasharray: " + num(r.guiones[0]) + " " + num(r.guiones[1]) + ";",
                op,
                r.relleno ? " fill: " + rgb(r) + ";" + fop : ""));
        }
        out.write("</style>\n");
        out.write(cuerpo);
        out.write("</svg>\n");
    }

    /** El atributo d de un Shape. */
    static String camino(Shape s) {
        StringBuilder sb = new StringBuilder();
        double[] c = new double[6];
        for (PathIterator it = s.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(c)) {
                case PathIterator.SEG_MOVETO -> sb.append('M')
                        .append(num(c[0])).append(' ').append(num(c[1]));
                case PathIterator.SEG_LINETO -> sb.append('L')
                        .append(num(c[0])).append(' ').append(num(c[1]));
                case PathIterator.SEG_QUADTO -> sb.append('Q')
                        .append(num(c[0])).append(' ').append(num(c[1]))
                        .append(' ')
                        .append(num(c[2])).append(' ').append(num(c[3]));
                case PathIterator.SEG_CUBICTO -> sb.append('C')
                        .append(num(c[0])).append(' ').append(num(c[1]))
                        .append(' ')
                        .append(num(c[2])).append(' ').append(num(c[3]))
                        .append(' ')
                        .append(num(c[4])).append(' ').append(num(c[5]));
                default -> sb.append('Z');
            }
        }
        return sb.toString();
    }

    private static String num(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        if (s.indexOf('.') >= 0) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.equals("-0") ? "0" : s;
    }

    private static String rgb(Trazos.Rol r) {
        return String.format("#%02x%02x%02x", r.color.getRed(), r.color.getGreen(), r.color.getBlue());
    }
}
