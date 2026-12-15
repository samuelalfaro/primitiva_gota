package pintado;

import color.Relleno;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import geometria.Geometria;
import pintable.Pintable;
import pintable.composicion.Gota;
import java.awt.image.BufferedImage;
import java.awt.image.SinglePixelPackedSampleModel;

/**
 * Dibuja una gota en algún sitio: {@code plotter.plot(gota, relleno, opciones)}. Cada plotter es una forma distinta de hacerlo:
 * {@link #raster(BufferedImage)} la rasteriza en una imagen con antialiasing y composición alfa; el modo alambre y la exportación
 * a SVG serían otros plotters. La gota solo guarda sus parámetros: la máscara está en {@code Silueta}, las coordenadas en
 * {@code Coordenadas} y el color en {@link Relleno}; el plotter los ensambla (una gota con su relleno es una {@link Gota}, es decir, una geometría).
 *
 * <p>{@link PlotterAlambre} y {@link PlotterSvg} siguen la convención (prefijo {@code Plotter} y verbo {@code plot}) sin
 * implementar esta interfaz: no usan relleno ni opciones de costura. Se generalizará cuando se vean las necesidades de todos.
 */
public interface Plotter {

    /**
     * Dibuja una geometría: por cada píxel de su {@link Geometria#bounds()} (con un margen de 2 píxeles para el
     * antialiasing) compone, de abajo a arriba y en orden de altura, los aportes que ella entrega.
     */
    void plot(Pintable g, Opciones op);

    /** Igual, con las opciones por defecto. */
    default void plot(Pintable g) { plot(g, Opciones.POR_DEFECTO); }

    /**
     * Dibuja la gota con el relleno y las opciones dadas: una gota con su relleno es una {@link Gota}, que es una
     * geometría más. No hay un segundo camino de pintado.
     */
    default void plot(GeomGota g, Relleno relleno, Opciones op) { plot(Gota.de(g, relleno), op); }

    /** Dibuja la gota con las opciones por defecto. */
    default void plot(GeomGota g, Relleno relleno) { plot(g, relleno, Opciones.POR_DEFECTO); }

    /** Un plotter que rasteriza en {@code dst} (TYPE_INT_ARGB). */
    static Plotter raster(BufferedImage dst) { return new Raster(dst); }

    /**
     * Rasteriza en una imagen TYPE_INT_ARGB con antialiasing y composición alfa (src-over, no premultiplicado). No tiene
     * motor propio: cada {@code plot} es una {@link Rejilla} de una muestra por píxel (N=1) con una sola geometría, que
     * compone sus aportes por altura y los vuelca sobre lo que ya hubiera en la imagen.
     */
    final public class Raster implements Plotter {
        /** Filas de la imagen que se resuelven por tanda (con N=1 solo reparte el trabajo entre hilos). */
        private static final int FRANJA = 256;
        private final BufferedImage dst;

        public Raster(BufferedImage dst) {
            if (dst.getType() != BufferedImage.TYPE_INT_ARGB)
                throw new IllegalArgumentException("Se requiere TYPE_INT_ARGB");
            if (!(dst.getRaster().getSampleModel() instanceof SinglePixelPackedSampleModel))
                throw new IllegalArgumentException("Raster no soportado: se requiere INT_ARGB empaquetado");
            this.dst = dst;
        }

        @Override public void plot(Pintable g, Opciones op) {
            java.util.Objects.requireNonNull(g, "geometria");
            java.util.Objects.requireNonNull(op, "opciones");
            new Rejilla(1, FRANJA, Rejilla.Cobertura.TAL_CUAL, Rejilla.Filtro.SRGB).aporta(g, op).prensa(dst);
        }
    }
}
