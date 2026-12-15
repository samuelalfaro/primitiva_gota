package geometria;

import geometria.forma.Camino;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Lo puramente geométrico: límites, silueta, caminos y validación. No sabe nada de color ni de cómo se pinta: eso es de
 * {@link Pintable}, que es una geometría que además se puede preparar para pintarla en un modelo de color.
 */
public interface Geometria {
    Rectangle2D bounds();
    Shape silueta();                 // contorno: alambre, SVG, depuración, rechazo rápido
    String label();                  // metadato de depuración
    double altura();                 // nivel entre geometrías de un Grupo (0 por defecto)
    /**
     * {@code true} si todos los aportes que emite al pintarse llevan exactamente su {@link #altura()}: entonces un {@code Grupo} puede
     * ordenar esta geometría una sola vez entre sus hermanas en lugar de ordenar los aportes en cada punto. Por defecto {@code false}, que
     * siempre es correcto (el grupo ordena por punto); lo declaran {@code true} las geometrías que lo cumplen, que pueden cambiar
     * de altura entre consultas (el grupo lo comprueba) pero no dentro de una.
     */
    default boolean alturaUnica() { return false; }
    /** Recorrido por visitante: una hoja se entrega a {@link Visitante#hoja}; {@code Grupo} lo redefine para descender. */
    default void acepta(Visitante v) { v.hoja(this); }

    /** Los caminos de las gotas que forman esta geometría (vacío si no tiene), en orden. */
    default List<? extends Camino> caminos() { return List.of(); }

    /** Cada camino con la transformación acumulada hasta él (hoy siempre la identidad: aún no hay transformadas). */
    default void recorre(BiConsumer<Camino, AffineTransform> f) {
        acepta((Geometria g) -> {
            for (Camino c : g.caminos()) f.accept(c, new AffineTransform());
        });
    }

    /**
     * Comprueba que la geometría y su estilo están bien definidos y lanza {@link IllegalStateException} si no, sin pintar nada ni
     * reservar buffers: sirve para que un error de configuración salga antes de crear el lienzo y no a mitad de una escena grande.
     * Es idempotente y barato si nada ha cambiado; el fallo se repite hasta que se corrige. Por defecto no hay nada que comprobar;
     * {@code Grupo} lo pasa a todos sus miembros. Solo garantiza el estado en el momento de la llamada.
     */
    default void valida() {}

    /** {@code true} si no contiene otras geometrías. */
    default boolean esHoja() { return true; }

    /** Número de hijos directos (0 en una hoja). */
    default int nHijos() { return 0; }
}
