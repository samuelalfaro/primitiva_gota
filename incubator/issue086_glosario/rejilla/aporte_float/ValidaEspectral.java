/** Comprueba el port Espectral.java contra las cifras de spectral.js (mismas mezclas, RGB lineal). Valores de referencia obtenidos con node. */
public class ValidaEspectral {
    static double[] lin(int rgb) { return new double[] { Oklab.lin(((rgb >> 16) & 255) / 255.0), Oklab.lin(((rgb >> 8) & 255) / 255.0), Oklab.lin((rgb & 255) / 255.0) }; }

    public static void main(String[] args) {
        int[][] par = { { 0x1A33CC, 0xE6D91A }, { 0xD91A1A, 0x1A33CC }, { 0xD91A1A, 0xE6D91A }, { 0x0000FF, 0xFFFF00 } };
        double[][][] ref = {
            { { -0.00249, 0.11669, 0.10619 }, { 0.10632, 0.30580, 0.06204 }, { 0.44895, 0.57283, 0.02922 } },
            { { 0.27745, 0.02096, 0.01860 }, { 0.07823, 0.02284, 0.03168 }, { 0.02882, 0.03192, 0.10051 } },
            { { 0.73718, 0.02122, 0.01176 }, { 0.83851, 0.08725, 0.01726 }, { 0.87429, 0.32320, 0.02083 } },
            { { -0.03914, 0.10496, 0.12207 }, { 0.04052, 0.27453, 0.08840 }, { 0.38378, 0.60141, 0.05284 } } };
        double max = 0;
        for (int p = 0; p < 4; p++) for (int k = 0; k < 3; k++) {
            double t = 0.25 * (k + 1);
            double[] m = Espectral.mezcla(lin(par[p][0]), lin(par[p][1]), 1 - t, t);
            for (int i = 0; i < 3; i++) max = Math.max(max, Math.abs(m[i] - ref[p][k][i]));
        }
        System.out.printf("diferencia máxima con spectral.js (RGB lineal, 12 mezclas): %.6f%n", max);
    }
}
