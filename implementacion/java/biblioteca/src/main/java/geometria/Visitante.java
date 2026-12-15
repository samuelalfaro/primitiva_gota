package geometria;

/**
 * Recorrido de una estructura de {@link Geometria}: cada hoja (gota con relleno, grafo...) se entrega a
 * {@link #hoja(Geometria)}, y cada grupo (una geometría con hijos, ver {@link Geometria#esHoja()}) se anuncia con {@link #entra(Geometria)} antes de
 * sus hijos y con {@link #sale(Geometria)} después. Sirve para lo que necesita bajar por la estructura (alambre, SVG con
 * {@code <g>}, recuentos) sin que la estructura exponga sus hijos.
 */
public interface Visitante {
    /** Una geometría que no es un grupo. */
    void hoja(Geometria g);

    /** Se entra en un grupo; si devuelve {@code false} no se visitan sus hijos (pero {@link #sale} sí se llama). */
    default boolean entra(Geometria g) { return true; }

    /** Se sale de un grupo, siempre que se haya llamado a {@link #entra} para él. */
    default void sale(Geometria g) {}
}
