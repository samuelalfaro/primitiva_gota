package utils;

/**
 * Ordenación estable de índices por una clave {@code double}, sin objetos (sin boxing ni comparadores) y pensada para
 * datos casi ordenados de tamaño desconocido, como la pila de aportes de un píxel:
 * <ul>
 *   <li>hasta {@link #UMBRAL} elementos, inserción estable: la más rápida con pilas pequeñas y O(n) si ya están
 *       ordenadas;</li>
 *   <li>por encima, mezcla natural: detecta los tramos ya ordenados y los fusiona de dos en dos. O(n) si todo viene
 *       ordenado, O(n log n) en el peor caso (no se degrada a O(n²) con pilas profundas).</li>
 * </ul>
 * Estable (los empates conservan su orden relativo) y con el mismo orden que {@link Double#compare} (-0.0 antes que 0.0,
 * NaN al final), que es el que da {@code Comparator.comparingDouble}.
 */
public final class Ordena {
    /** Hasta este tamaño se ordena por inserción. */
    public static final int UMBRAL = 32;

    private Ordena() {}

    /** Ordena {@code idx[0..n)} de menor a mayor {@code clave[idx[i]]}, de forma estable. La clave no se modifica. */
    public static void indices(int[] idx, int n, double[] clave) {
        if (n < 2) return;
        if (n <= UMBRAL) insercion(idx, 0, n, clave);
        else mezclaNatural(idx, n, clave);
    }

    /** Inserción estable de {@code idx[desde..hasta)}. */
    static void insercion(int[] idx, int desde, int hasta, double[] clave) {
        for (int i = desde + 1; i < hasta; i++) {
            final int v = idx[i];
            final double kv = clave[v];
            int j = i - 1;
            while (j >= desde && Double.compare(clave[idx[j]], kv) > 0) { idx[j + 1] = idx[j]; j--; }
            idx[j + 1] = v;
        }
    }

    /** Mezcla natural: tramos no decrecientes fusionados de dos en dos hasta quedar uno. */
    static void mezclaNatural(int[] idx, int n, double[] clave) {
        // Cuenta los tramos sin reservar nada: lo normal es que sea 1 y no haya que hacer más.
        int tramos = 1;
        for (int i = 1; i < n; i++) if (Double.compare(clave[idx[i - 1]], clave[idx[i]]) > 0) tramos++;
        if (tramos == 1) return;

        int[] lim = new int[tramos + 1];                                  // lim[t]..lim[t+1]: el tramo t
        int t = 0;
        lim[0] = 0;
        for (int i = 1; i < n; i++) if (Double.compare(clave[idx[i - 1]], clave[idx[i]]) > 0) lim[++t] = i;
        lim[tramos] = n;

        int[] src = idx, dst = new int[n];
        while (tramos > 1) {
            int nuevos = 0;
            for (int a = 0; a < tramos; a += 2) {
                final int i0 = lim[a], i1 = lim[a + 1];
                if (a + 1 == tramos) {                                    // tramo impar: pasa tal cual
                    System.arraycopy(src, i0, dst, i0, i1 - i0);
                    lim[nuevos++] = i0;
                    continue;
                }
                final int i2 = lim[a + 2];
                fusiona(src, dst, i0, i1, i2, clave);
                lim[nuevos++] = i0;
            }
            lim[nuevos] = n;
            tramos = nuevos;
            final int[] x = src; src = dst; dst = x;
        }
        if (src != idx) System.arraycopy(src, 0, idx, 0, n);
    }

    /** Fusiona estable {@code src[i0..i1)} y {@code src[i1..i2)} en {@code dst[i0..i2)}. */
    private static void fusiona(int[] src, int[] dst, int i0, int i1, int i2, double[] clave) {
        if (Double.compare(clave[src[i1 - 1]], clave[src[i1]]) <= 0) {   // ya en orden: copia directa
            System.arraycopy(src, i0, dst, i0, i2 - i0);
            return;
        }
        int a = i0, b = i1, o = i0;
        while (a < i1 && b < i2) dst[o++] = Double.compare(clave[src[a]], clave[src[b]]) <= 0 ? src[a++] : src[b++];
        while (a < i1) dst[o++] = src[a++];
        while (b < i2) dst[o++] = src[b++];
    }
}
