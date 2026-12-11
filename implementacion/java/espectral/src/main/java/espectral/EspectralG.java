package espectral;

/**
 * PROTOTIPO #86: la mezcla espectral de {@code Espectral} (la mezcla de 38 bandas) con menos bandas. A partir de las tablas de 38 bandas (10 nm) se agrupan
 * {@code g} bandas contiguas: los espectros base se promedian (son reflectancias) y las funciones de igualación del color se suman
 * (son pesos de una integral), de modo que un blanco sigue dando blanco. Con {@code g = 1} es idéntica a {@code Espectral} (la mezcla de 38 bandas).
 * El resto del modelo (levantar a reflectancia, K/S por banda, concentración = factor² · luminancia, XYZ, RGB lineal) no cambia.
 * Los datos son los de {@link EspectralDatos} (spectral.js, MIT); no son pigmentos medidos.
 */
public final class EspectralG {
    /** Pigmento preparado: K/S por banda y luminancia. Se calcula una vez por color (p. ej. en {@code Relleno.para}). */
    public static final class Pig {
        final double[] ks; final double y;
        Pig(double[] ks, double y) { this.ks = ks; this.y = y; }
    }

    public final int g, n;
    private final double[][] base, cmf;

    public EspectralG(int g) {
        this.g = g;
        int s = EspectralDatos.SIZE;
        n = (s + g - 1) / g;
        base = new double[7][n]; cmf = new double[3][n];
        for (int i = 0; i < s; i++) {
            int j = i / g;
            for (int k = 0; k < 7; k++) base[k][j] += EspectralDatos.BASE[k][i];
            for (int k = 0; k < 3; k++) cmf[k][j] += EspectralDatos.CMF[k][i];
        }
        for (int j = 0; j < n; j++) {
            int cnt = Math.min(g, s - j * g);
            for (int k = 0; k < 7; k++) base[k][j] /= cnt;
        }
    }

    /** Resultado de mezclar dos pigmentos: reflectancia a espesor infinito (n bandas) y dispersión S resultante. */
    public record RS(double[] r, double s) {}

    /**
     * Mezcla de dos pigmentos con sus reflectancias (n bandas), dispersiones S (escalar por pigmento) y fuerzas de tinte. Como en
     * spectral.js (Ronald van Wijnen, MIT) la concentración es factor² · tinte² · luminancia. K y S se suman ponderados por esa
     * concentración (K = Σ c·K/S·S, S = Σ c·S), de modo que K/S de la mezcla es la media de K/S ponderada por c·S, y la S de la mezcla
     * es la media de S ponderada por c. Con S = 1 y tinte = 1 es la mezcla de siempre.
     */
    public RS mezclaRS(double[] ra, double[] rb, double fa, double fb, double sa, double sb, double ta, double tb) {
        double ca = fa * fa * ta * ta * Math.max(Math.ulp(1.0), luminancia(ra)), cb = fb * fb * tb * tb * Math.max(Math.ulp(1.0), luminancia(rb));
        double wa = ca * sa, wb = cb * sb, inv = 1 / (wa + wb);
        double[] o = new double[n];
        for (int i = 0; i < n; i++) {
            double ka = (1 - ra[i]) * (1 - ra[i]) / (2 * ra[i]), kb = (1 - rb[i]) * (1 - rb[i]) / (2 * rb[i]);
            double k = (ka * wa + kb * wb) * inv;
            o[i] = 1 + k - Math.sqrt(k * k + 2 * k);
        }
        return new RS(o, (wa + wb) / (ca + cb));
    }

    /**
     * Mezcla de n pigmentos con pesos {@code w}. Concentración de cada uno: si {@code percibida}, w²·tinte²·luminancia (como
     * spectral.js); si no, w·tinte (proporción de volumen). Después igual que {@link #mezclaRS}: K/S medio ponderado por c·S y S media
     * ponderada por c. Los pesos deben ser >= 0 y no hace falta que sumen 1 (se normaliza); con un peso negativo, NaN o una suma nula lanza {@link IllegalArgumentException}, en lugar de dar un NaN silencioso (issue #106). El resultado ya incluye el tinte, así que su RS va con tinte 1.
     */
    public RS mezclaN(double[][] r, double[] w, double[] s, double[] tinte, boolean percibida) {
        int m = r.length;
        double[] c = new double[m]; double sc = 0, sw = 0;
        for (int j = 0; j < m; j++)
            if (!(w[j] >= 0)) throw new IllegalArgumentException("pesos de la carga no válidos (deben ser >= 0 y no NaN): " + java.util.Arrays.toString(w));
        for (int j = 0; j < m; j++) {
            c[j] = percibida ? w[j] * w[j] * tinte[j] * tinte[j] * Math.max(Math.ulp(1.0), luminancia(r[j])) : w[j] * tinte[j];
            sc += c[j]; sw += c[j] * s[j];
        }
        if (!(sw > 0)) throw new IllegalArgumentException("carga sin pigmento (la suma de los pesos por S y tinte debe ser > 0): " + java.util.Arrays.toString(w));
        double inv = 1 / sw;
        double[] o = new double[n];
        for (int i = 0; i < n; i++) {
            double k = 0;
            for (int j = 0; j < m; j++) k += (1 - r[j][i]) * (1 - r[j][i]) / (2 * r[j][i]) * c[j] * s[j];
            k *= inv;
            o[i] = 1 + k - Math.sqrt(k * k + 2 * k);
        }
        return new RS(o, sw / sc);
    }

    /** Reflectancia (n bandas) → RGB lineal sin recortar. */
    public double[] aLineal(double[] R) {
        double x = 0, y = 0, z = 0;
        for (int i = 0; i < n; i++) { x += cmf[0][i] * R[i]; y += cmf[1][i] * R[i]; z += cmf[2][i] * R[i]; }
        double[][] M = EspectralDatos.XYZ_RGB;
        return new double[] { M[0][0] * x + M[0][1] * y + M[0][2] * z, M[1][0] * x + M[1][1] * y + M[1][2] * z, M[2][0] * x + M[2][1] * y + M[2][2] * z };
    }

    /** RGB lineal → reflectancia (n bandas). */
    public double[] reflectancia(double[] l) {
        double w = Math.min(l[0], Math.min(l[1], l[2]));
        double r0 = l[0] - w, g0 = l[1] - w, b0 = l[2] - w;
        double c = Math.min(g0, b0), m = Math.min(r0, b0), y = Math.min(r0, g0);
        double r = Math.max(0, Math.min(r0 - b0, r0 - g0)), gg = Math.max(0, Math.min(g0 - b0, g0 - r0)), b = Math.max(0, Math.min(b0 - g0, b0 - r0));
        double[] R = new double[n];
        for (int i = 0; i < n; i++)
            R[i] = Math.max(Math.ulp(1.0), w * base[0][i] + c * base[1][i] + m * base[2][i] + y * base[3][i] + r * base[4][i] + gg * base[5][i] + b * base[6][i]);
        return R;
    }

    double luminancia(double[] R) { double s = 0; for (int i = 0; i < n; i++) s += cmf[1][i] * R[i]; return s; }

    /** RGB lineal → pigmento preparado. */
    public Pig prepara(double[] l) {
        double[] R = reflectancia(l), ks = new double[n];
        for (int i = 0; i < n; i++) ks[i] = (1 - R[i]) * (1 - R[i]) / (2 * R[i]);
        return new Pig(ks, Math.max(Math.ulp(1.0), luminancia(R)));
    }

    /** Mezcla de dos pigmentos preparados; devuelve RGB lineal sin recortar en {@code out}. */
    public void mezcla(Pig a, Pig b, double fa, double fb, double[] out) {
        double ca = fa * fa * a.y, cb = fb * fb * b.y, inv = 1 / (ca + cb);
        double x = 0, y = 0, z = 0;
        for (int i = 0; i < n; i++) {
            double k = (a.ks[i] * ca + b.ks[i] * cb) * inv;
            double r = 1 + k - Math.sqrt(k * k + 2 * k);
            x += cmf[0][i] * r; y += cmf[1][i] * r; z += cmf[2][i] * r;
        }
        double[][] M = EspectralDatos.XYZ_RGB;
        for (int k = 0; k < 3; k++) out[k] = M[k][0] * x + M[k][1] * y + M[k][2] * z;
    }

    public double[] mezcla(double[] a, double[] b, double fa, double fb) {
        double[] o = new double[3];
        mezcla(prepara(a), prepara(b), fa, fb, o);
        return o;
    }
}
