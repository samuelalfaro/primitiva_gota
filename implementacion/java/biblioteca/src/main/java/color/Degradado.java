package color;


import color.Colores;

/**
 * Un degradado es una función x ∈ [0, 1] → color ARGB. Es la pieza común de todas las transiciones de color: no tiene
 * resolución ni ajustes propios, solo dice qué color corresponde a cada x. El ajuste fino de una transición (adelantar
 * o retrasar el punto medio) es una deformación de x que se aplica antes: {@link #ajustado(double)} o
 * {@link #deformado(java.util.function.DoubleUnaryOperator)}.
 *
 * <p>Se puede dar cualquier lambda propia, p. ej. una paleta: {@code x -> paleta[(int) (x * 255)]}. Las x fuera de
 * [0, 1] se recortan en las fábricas de esta interfaz, no en las lambdas propias.
 */
@FunctionalInterface
public interface Degradado {
    int en(double x);

    /**
     * El color en x como tres componentes del {@code modelo} y la opacidad ({@code out[3]}). Por defecto es el ARGB de {@link #en}
     * convertido; los degradados de {@link #entre} lo interpolan de forma nativa en el modelo, sin cuantizar.
     */
    default void en(double x, Modelo modelo, double[] out) { modelo.componentes(en(x), out); }

    /** Degradado de c0 (x = 0) a c1 (x = 1) con la mezcla dada. En {@link #en(double, Modelo, double[])} interpola en el modelo, no con la mezcla. */
    static Degradado entre(int c0, int c1, Mezcla m) {
        java.util.Objects.requireNonNull(m, "mezcla");
        return new Entre(c0, c1, m, java.util.function.DoubleUnaryOperator.identity());
    }

    /** Entre dos colores: conserva los extremos para poder mezclarlos de forma nativa aunque x se deforme. */
    final class Entre implements Degradado {
        private final int c0, c1;
        private final Mezcla m;
        private final java.util.function.DoubleUnaryOperator f;
        private volatile Extremos cache;

        private record Extremos(Modelo modelo, double[] a, double[] b) {}

        private Entre(int c0, int c1, Mezcla m, java.util.function.DoubleUnaryOperator f) { this.c0 = c0; this.c1 = c1; this.m = m; this.f = f; }

        private static double recorta(double x) { return x < 0 ? 0 : (x > 1 ? 1 : x); }

        @Override public int en(double x) { return m.mezclar(c0, c1, recorta(f.applyAsDouble(x))); }

        @Override public void en(double x, Modelo modelo, double[] out) {
            Extremos e = cache;
            if (e == null || e.modelo != modelo) {
                double[] a = new double[4], b = new double[4];
                modelo.componentes(c0, a);
                modelo.componentes(c1, b);
                cache = e = new Extremos(modelo, a, b);
            }
            modelo.mezcla(e.a, e.b, recorta(f.applyAsDouble(x)), out);
        }

        @Override public Degradado deformado(java.util.function.DoubleUnaryOperator g) {
            java.util.Objects.requireNonNull(g, "f");
            return new Entre(c0, c1, m, x -> f.applyAsDouble(g.applyAsDouble(x)));
        }
    }

    /** Color constante. */
    static Degradado constante(int c) { return x -> c; }

    /** El mismo degradado con x deformada por f (f debe llevar [0, 1] a [0, 1]). */
    default Degradado deformado(java.util.function.DoubleUnaryOperator f) {
        java.util.Objects.requireNonNull(f, "f");
        return x -> en(f.applyAsDouble(x));
    }

    /** Con el ajuste normalizado s ∈ [0, 1] de {@link Colores}: 0.5 neutro, menor adelanta, mayor retrasa. */
    default Degradado ajustado(double s) {
        if (!(s >= 0 && s <= 1)) throw new IllegalArgumentException("ajuste debe estar en [0, 1]");
        return s == 0.5 ? this : deformado(x -> Colores.transicion(x, s));
    }
}
