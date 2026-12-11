package espectral;

import java.util.Random;

/**
 * Utilidades para pinceladas de espesor variable ({@link AporteE}): ruido de valores 1D ({@link #ruido}, {@link #v1}) y los
 * degradados radiales del pincel, uno liso ({@link #radial}) y otro con rayas de cerdas ({@link #cerdas}). Solo la espina varía
 * a lo largo de la pincelada (la única función de v); los radios dan el pigmento y el perfil transversal del espesor (cresta
 * en el centro, más fino hacia el borde). Antes eran el estudio #86 «espesor del trazo», del que solo quedan estas funciones.
 */
public final class Espesor {
    private Espesor() {}


    public static double[] ruido(int n, long semilla) {
        Random r = new Random(semilla); double[] k = new double[n + 3];
        for (int i = 0; i < k.length; i++) k[i] = r.nextDouble();
        return k;
    }

    /** Ruido de valores 1D con interpolación suave, en [0, 1]. */
    public static double v1(double[] k, double t) {
        int i = (int) Math.floor(t); double f = t - i; f = f * f * (3 - 2 * f);
        return k[i] * (1 - f) + k[i + 1] * f;
    }

    public static AporteE.Degradado radial(double[] r, double ec) {
        return x -> new AporteE.ColorE(r, 1, 1, ec * (1 - 0.65 * x * x));
    }

    /** Radial con rayas: h(0) = 1 (coincide con la espina en el centro) y las rayas crecen hacia el borde; cada extremo con su semilla. */
    public static AporteE.Degradado cerdas(double[] r, double ec, long semilla) {
        double[] k = ruido(30, semilla);
        return x -> new AporteE.ColorE(r, 1, 1, ec * (1 - 0.65 * x * x) * (1 - x * (1 - v1(k, 22 * x)) * 0.95));
    }
}
