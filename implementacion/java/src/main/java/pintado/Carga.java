package pintado;

import color.EspectralG;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;

/**
 * PROTOTIPO #86: la «carga del pincel». Una función de orden superior: recibe pigmentos y proporciones y devuelve una clausura
 * ({@link AporteE.Degradado}) que captura el espectro ya mezclado. Si la carga es constante la mezcla se calcula una sola vez,
 * al crear la clausura; si varía con x (o con v) se calcula en cada llamada.
 */
public final class Carga {
    private Carga() {}

    /** Cómo se interpretan los pesos: proporción de volumen, o la concentración «percibida» de spectral.js (w² · tinte² · luminancia). */
    public enum Concentracion { VOLUMEN, PERCIBIDA }

    /** Pigmento de tubo: espectro, dispersión S y fuerza de tinte. */
    public record Pigmento(double[] r, double s, double tinte) {
        public static Pigmento de(int rgb, double s, double tinte) { return new Pigmento(TresPigmentosE_by_Claude.espectro(rgb), s, tinte); }
    }

    private static AporteE.ColorE mezcla(Pigmento[] p, double[] w, Concentracion c, double espesor) {
        double[][] r = new double[p.length][]; double[] s = new double[p.length], t = new double[p.length];
        for (int j = 0; j < p.length; j++) { r[j] = p[j].r(); s[j] = p[j].s(); t[j] = p[j].tinte(); }
        EspectralG.RS m = AporteE.ESP.mezclaN(r, w, s, t, c == Concentracion.PERCIBIDA);
        return new AporteE.ColorE(m.r(), m.s(), 1, espesor);
    }

    /**
     * Carga constante: la mezcla se hace aquí, una vez; la clausura solo pone el espesor (que puede depender de x). Los pesos deben ser &gt;= 0 y no
     * necesitan sumar 1 (se normalizan); si no, lanza {@link IllegalArgumentException}. El espesor es el de la capa: el óptico es S · espesor, y con un
     * S alto (el cadmio, 3,0) es fácil salirse de la zona sensible (~0,4) y saturar a pardo oscuro (ver PruebaEspesorTrazo).
     */
    public static AporteE.Degradado carga(Pigmento[] p, double[] pesos, Concentracion c, DoubleUnaryOperator espesor) {
        AporteE.ColorE base = mezcla(p, pesos, c, 1);
        return x -> new AporteE.ColorE(base.r(), base.s(), 1, espesor.applyAsDouble(x));
    }

    /** Carga que cambia con x: los pesos son una función, con las mismas condiciones; ojo con restar a un peso (cerdas): si cruza a negativo lanza. */
    public static AporteE.Degradado carga(Pigmento[] p, DoubleFunction<double[]> pesos, Concentracion c, DoubleUnaryOperator espesor) {
        return x -> mezcla(p, pesos.apply(x), c, espesor.applyAsDouble(x));
    }
}
