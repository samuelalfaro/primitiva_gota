import java.util.Random;
import java.util.function.DoubleBinaryOperator;

/**
 * PROTOTIPO #86: generador de ruido 2D configurable, independiente del modelo de color, de los pigmentos y de los pinceles. Devuelve una
 * función {@code (x, y) → [0, 1]} (coordenadas en la unidad que se quiera; la longitud de onda va en esa unidad) que cualquier degradado
 * o textura puede aplicar al canal que quiera. Dos tipos de ruido de gradientes: {@link Tipo#CUADRADO} (ruido de Perlin sobre rejilla
 * cuadrada, 1985/2002) y {@link Tipo#SIMPLEX} (rejilla triangular, Perlin 2001; descripción de Gustavson 2005). Implementaciones propias,
 * con gradientes unitarios de ángulo aleatorio (ver REFERENCIAS.md). La suma de octavas gira cada una {@code giro} grados para disimular la
 * rejilla. Con {@code igualar} el simplex se escala (longitud de onda ×1,68, amplitud ×0,822) para que su grano y su amplitud coincidan con
 * los del cuadrado; esas dos constantes se midieron con 4 octavas, lacunaridad 2,03 y giro 37° y solo valen para esa configuración.
 */
public final class Ruido2D {
    private Ruido2D() {}

    public enum Tipo { CUADRADO, SIMPLEX }

    public record Config(Tipo tipo, long semilla, double longitudOnda, int octavas, double lacunaridad, double ganancia, double giro, boolean igualar) {
        public static Config por(Tipo tipo, double longitudOnda) { return new Config(tipo, 86, longitudOnda, 4, 2.03, 0.5, 37, true); }
        public Config conGiro(double g) { return new Config(tipo, semilla, longitudOnda, octavas, lacunaridad, ganancia, g, igualar); }
        public Config conOctavas(int n) { return new Config(tipo, semilla, longitudOnda, n, lacunaridad, ganancia, giro, igualar); }
    }

    static final double GRANO_SIMPLEX = 1.68, AMPLITUD_SIMPLEX = 0.822;

    /** Una octava del tipo pedido, aproximadamente en [−1, 1]. */
    public static DoubleBinaryOperator octava(Tipo tipo, long semilla) {
        return switch (tipo) {
            case CUADRADO -> new PruebaRuidoGota.Perlin(semilla)::ruido;
            case SIMPLEX -> new PruebaRuidoSimplex.Simplex(semilla)::ruido;
        };
    }

    public static DoubleBinaryOperator crear(Config c) {
        final DoubleBinaryOperator base = octava(c.tipo(), c.semilla());
        final boolean ajusta = c.tipo() == Tipo.SIMPLEX && c.igualar();
        final double f0 = 1 / (c.longitudOnda() * (ajusta ? GRANO_SIMPLEX : 1));
        final double[] amp = new double[c.octavas()]; double t0 = 0, a = 1;
        for (int o = 0; o < amp.length; o++) { amp[o] = a; t0 += a; a *= c.ganancia(); }
        final double tot = t0;
        final double norma = c.tipo() == Tipo.CUADRADO ? 1 / 0.7 : 1, escala = ajusta ? AMPLITUD_SIMPLEX : 1;
        return (x, y) -> {
            double s = 0, f = f0;
            for (int o = 0; o < amp.length; o++) {
                double g = Math.toRadians(c.giro() * o), cs = Math.cos(g), sn = Math.sin(g);
                s += amp[o] * base.applyAsDouble(f * (cs * x - sn * y) + 17.3 * o, f * (sn * x + cs * y) + 5.1 * o);
                f *= c.lacunaridad();
            }
            return Math.max(0, Math.min(1, 0.5 + 0.5 * escala * norma * s / tot));
        };
    }
}
