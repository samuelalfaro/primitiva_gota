/**
 * PROTOTIPO #86: mezcla de pigmentos espectral con Kubelka-Munk de 38 bandas (380 a 750 nm), a la manera de spectral.js
 * (Ronald van Wijnen, MIT, https://github.com/rvanwijnen/spectral.js): un color de RGB lineal se «levanta» a una reflectancia como
 * combinación de 7 espectros base (blanco, cian, magenta, amarillo, rojo, verde, azul), se mezcla en K/S por banda con una
 * concentración = factor² · luminancia, y se vuelve a XYZ y a RGB lineal. Es un port a Java de esa idea para estudiar el modelo; los
 * datos están en {@link EspectralDatos}. No usa pigmentos reales: las reflectancias salen de colores sRGB.
 */
public final class Espectral {
    private Espectral() {}
    static final int N = EspectralDatos.SIZE;

    /** RGB lineal → reflectancia (N bandas). */
    public static double[] reflectancia(double[] l) {
        double w = Math.min(l[0], Math.min(l[1], l[2]));
        double r0 = l[0] - w, g0 = l[1] - w, b0 = l[2] - w;
        double c = Math.min(g0, b0), m = Math.min(r0, b0), y = Math.min(r0, g0);
        double r = Math.max(0, Math.min(r0 - b0, r0 - g0)), g = Math.max(0, Math.min(g0 - b0, g0 - r0)), b = Math.max(0, Math.min(b0 - g0, b0 - r0));
        double[][] B = EspectralDatos.BASE;
        double[] R = new double[N];
        for (int i = 0; i < N; i++)
            R[i] = Math.max(Math.ulp(1.0), w * B[0][i] + c * B[1][i] + m * B[2][i] + y * B[3][i] + r * B[4][i] + g * B[5][i] + b * B[6][i]);
        return R;
    }

    static double ks(double r) { return (1 - r) * (1 - r) / (2 * r); }
    static double km(double ks) { return 1 + ks - Math.sqrt(ks * ks + 2 * ks); }

    /** Reflectancia → XYZ. */
    static double[] xyz(double[] R) {
        double[] o = new double[3];
        for (int k = 0; k < 3; k++) { double s = 0; for (int i = 0; i < N; i++) s += EspectralDatos.CMF[k][i] * R[i]; o[k] = s; }
        return o;
    }

    /** Reflectancia → RGB lineal (sin recortar). */
    public static double[] aLineal(double[] R) {
        double[] x = xyz(R), o = new double[3];
        for (int k = 0; k < 3; k++) o[k] = EspectralDatos.XYZ_RGB[k][0] * x[0] + EspectralDatos.XYZ_RGB[k][1] * x[1] + EspectralDatos.XYZ_RGB[k][2] * x[2];
        return o;
    }

    /** Mezcla de dos colores (RGB lineal) con factores fa y fb: la misma regla que spectral.js ({@code mix}), con fuerza de tinte 1. */
    public static double[] mezcla(double[] a, double[] b, double fa, double fb) {
        double[] Ra = reflectancia(a), Rb = reflectancia(b);
        double ca = fa * fa * Math.max(Math.ulp(1.0), xyz(Ra)[1]), cb = fb * fb * Math.max(Math.ulp(1.0), xyz(Rb)[1]);
        double[] R = new double[N];
        for (int i = 0; i < N; i++) R[i] = km((ks(Ra[i]) * ca + ks(Rb[i]) * cb) / (ca + cb));
        return aLineal(R);
    }
}
