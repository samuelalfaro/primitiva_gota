package utils;

import java.util.Random;
import java.util.function.DoubleBinaryOperator;
import utils.Ruido;

/**
 * PROTOTIPO #86: generador de ruido 2D configurable, independiente del modelo
 * de color, de los pigmentos y de los pinceles. Devuelve una función
 * {@code (x, y) → [0, 1]} (coordenadas en la unidad que se quiera; la longitud
 * de onda va en esa unidad) que cualquier degradado o textura puede aplicar al
 * canal que quiera. Dos tipos de ruido de gradientes: {@link Tipo#CUADRADO}
 * (ruido de Perlin sobre rejilla cuadrada, 1985/2002) y {@link Tipo#SIMPLEX}
 * (rejilla triangular, Perlin 2001; descripción de Gustavson 2005).
 * Implementaciones propias, con gradientes unitarios de ángulo aleatorio (ver
 * REFERENCIAS.md). La suma de octavas gira cada una {@code giro} grados para
 * disimular la rejilla. Con {@code igualar} el simplex se escala (longitud de
 * onda ×1,68, amplitud ×0,822) para que su grano y su amplitud coincidan con
 * los del cuadrado; esas dos constantes se midieron con 4 octavas, lacunaridad
 * 2,03 y giro 37° y solo valen para esa configuración.
 */
public final class Ruido2D {

    private Ruido2D() {
    }

    static final class Perlin implements Ruido {

        final int[] p = new int[512];
        final double[] ang = new double[256];

        Perlin(long semilla) {
            Random r = new Random(semilla);
            int[] t = new int[256];
            for (int i = 0; i < 256; i++) {
                t[i] = i;
            }
            for (int i = 255; i > 0; i--) {
                int j = r.nextInt(i + 1), a = t[i];
                t[i] = t[j];
                t[j] = a;
            }
            for (int i = 0; i < 512; i++) {
                p[i] = t[i & 255];
            }
            for (int i = 0; i < 256; i++) {
                ang[i] = r.nextDouble() * 2 * Math.PI;
            }
        }

        double grad(int ix, int iy, double dx, double dy) {
            double a = ang[p[(p[ix & 255] + iy) & 255]];
            return Math.cos(a) * dx + Math.sin(a) * dy;
        }

        double ruido(double x, double y) {
            int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
            double fx = x - ix, fy = y - iy, u = fx * fx * fx * (fx * (6 * fx - 15) + 10), v = fy * fy * fy * (fy * (6 * fy - 15) + 10);
            double a = grad(ix, iy, fx, fy), b = grad(ix + 1, iy, fx - 1, fy), c = grad(ix, iy + 1, fx, fy - 1), d = grad(ix + 1, iy + 1, fx - 1, fy - 1);
            return a + u * (b - a) + v * (c - a) + u * v * (a - b - c + d);   // ≈ [−0,7, 0,7]
        }

        /**
         * 4 octavas de frecuencia ×2,03, amplitud ×0,5 y giro de 37° por
         * octava; resultado en [0, 1].
         */
        @Override
        public double fbm(double x, double y, double longitudOnda) {
            double s = 0, amp = 1, tot = 0, f = 1 / longitudOnda;
            for (int o = 0; o < 4; o++) {
                double a = Math.toRadians(37 * o), c = Math.cos(a), sn = Math.sin(a);
                s += amp * ruido(f * (c * x - sn * y) + 17.3 * o, f * (sn * x + c * y) + 5.1 * o);
                tot += amp;
                amp *= 0.5;
                f *= 2.03;
            }
            return Math.max(0, Math.min(1, 0.5 + 0.5 * s / tot / 0.7));
        }
    }

    static final class Simplex implements Ruido {

        static final double F2 = 0.5 * (Math.sqrt(3) - 1), G2 = (3 - Math.sqrt(3)) / 6;
        final int[] p = new int[512];
        final double[] ang = new double[256];

        Simplex(long semilla) {
            Random r = new Random(semilla);
            int[] t = new int[256];
            for (int i = 0; i < 256; i++) {
                t[i] = i;
            }
            for (int i = 255; i > 0; i--) {
                int j = r.nextInt(i + 1), a = t[i];
                t[i] = t[j];
                t[j] = a;
            }
            for (int i = 0; i < 512; i++) {
                p[i] = t[i & 255];
            }
            for (int i = 0; i < 256; i++) {
                ang[i] = r.nextDouble() * 2 * Math.PI;
            }
        }

        double esquina(int i, int j, double x, double y) {
            double t = 0.5 - x * x - y * y;
            if (t < 0) {
                return 0;
            }
            double a = ang[p[(p[i & 255] + j) & 255]];
            t *= t;
            return t * t * (Math.cos(a) * x + Math.sin(a) * y);
        }

        /**
         * Una octava, aproximadamente en [−1, 1].
         */
        double ruido(double x, double y) {
            double s = (x + y) * F2;
            int i = (int) Math.floor(x + s), j = (int) Math.floor(y + s);
            double t = (i + j) * G2, x0 = x - (i - t), y0 = y - (j - t);
            int i1 = x0 > y0 ? 1 : 0, j1 = 1 - i1;
            return 70 * (esquina(i, j, x0, y0) + esquina(i + i1, j + j1, x0 - i1 + G2, y0 - j1 + G2) + esquina(i + 1, j + 1, x0 - 1 + 2 * G2, y0 - 1 + 2 * G2));
        }

        @Override
        public double fbm(double x, double y, double longitudOnda) {
            double s = 0, amp = 1, tot = 0, f = 1 / longitudOnda;
            for (int o = 0; o < 4; o++) {
                double a = Math.toRadians(37 * o), c = Math.cos(a), sn = Math.sin(a);
                s += amp * ruido(f * (c * x - sn * y) + 17.3 * o, f * (sn * x + c * y) + 5.1 * o);
                tot += amp;
                amp *= 0.5;
                f *= 2.03;
            }
            return Math.max(0, Math.min(1, 0.5 + 0.5 * s / tot));
        }
    }

    public enum Tipo {
        CUADRADO, SIMPLEX
    }

    public record Config(Tipo tipo, long semilla, double longitudOnda, int octavas, double lacunaridad, double ganancia, double giro, boolean igualar) {

        public static Config por(Tipo tipo, double longitudOnda) {
            return new Config(tipo, 86, longitudOnda, 4, 2.03, 0.5, 37, true);
        }

        public Config conGiro(double g) {
            return new Config(tipo, semilla, longitudOnda, octavas, lacunaridad, ganancia, g, igualar);
        }

        public Config conOctavas(int n) {
            return new Config(tipo, semilla, longitudOnda, n, lacunaridad, ganancia, giro, igualar);
        }
    }

    static final double GRANO_SIMPLEX = 1.68, AMPLITUD_SIMPLEX = 0.822;

    /**
     * Una octava del tipo pedido, aproximadamente en [−1, 1].
     */
    public static DoubleBinaryOperator octava(Tipo tipo, long semilla) {
        return switch (tipo) {
            case CUADRADO ->
                new Perlin(semilla)::ruido;
            case SIMPLEX ->
                new Simplex(semilla)::ruido;
        };
    }

    public static DoubleBinaryOperator crear(Config c) {
        final DoubleBinaryOperator base = octava(c.tipo(), c.semilla());
        final boolean ajusta = c.tipo() == Tipo.SIMPLEX && c.igualar();
        final double f0 = 1 / (c.longitudOnda() * (ajusta ? GRANO_SIMPLEX : 1));
        final double[] amp = new double[c.octavas()];
        double t0 = 0, a = 1;
        for (int o = 0; o < amp.length; o++) {
            amp[o] = a;
            t0 += a;
            a *= c.ganancia();
        }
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
