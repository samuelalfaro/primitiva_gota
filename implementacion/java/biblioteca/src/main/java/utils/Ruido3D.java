package utils;

import java.util.Random;

/**
 * PROTOTIPO #86: ruido simplex 3D para texturas 2D animables: las dos primeras
 * coordenadas son el plano y la tercera es el tiempo. Mismo enfoque que
 * {@link Ruido2D}: función {@code (x, y, t) → [0, 1]} independiente del color,
 * con octavas. Sin giros entre octavas: para no alinear las rejillas se usa una
 * lacunaridad no entera y un desplazamiento distinto por octava y por eje (con
 * simplex, ver el estudio de alineación de octavas en el README). El simplex 3D
 * usa una rejilla de tetraedros (Perlin 2001; descripción de Gustavson 2005);
 * implementación propia con gradientes unitarios aleatorios sobre la esfera.
 * <p>
 * El tiempo se mide en las mismas unidades que x e y: con
 * {@code tiempoPorOctava} las octavas finas evolucionan más deprisa (t se
 * multiplica por la lacunaridad como x e y); si no, todas a la vez. Con
 * {@code igualar} la longitud de onda y la amplitud se escalan para que un
 * corte a t fijo tenga el mismo grano y la misma amplitud que {@link Ruido2D}
 * (simplex, 4 octavas, lacunaridad 2,03): las constantes se midieron con esa
 * configuración.
 */
public final class Ruido3D {

    private Ruido3D() {
    }

    public record Config(long semilla, double longitudOnda, int octavas, double lacunaridad, double ganancia, boolean tiempoPorOctava, boolean igualar) {

        public static Config por(double longitudOnda) {
            return new Config(86, longitudOnda, 4, 2.03, 0.5, true, true);
        }

        public Config conTiempoPorOctava(boolean b) {
            return new Config(semilla, longitudOnda, octavas, lacunaridad, ganancia, b, igualar);
        }
    }

    /**
     * Se calibran en PruebaRuido3D frente a {@link Ruido2D} (simplex igualado).
     */
    static double GRANO = 1.0, AMPLITUD = 1.0;

    static final double F3 = 1.0 / 3, G3 = 1.0 / 6;

    public static final class Simplex3 {

        final int[] p = new int[512];
        final double[][] g = new double[256][3];

        Simplex3(long semilla) {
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
            for (int i = 0; i < 256; i++) {   // dirección uniforme sobre la esfera
                double z = 2 * r.nextDouble() - 1, a = 2 * Math.PI * r.nextDouble(), s = Math.sqrt(1 - z * z);
                g[i][0] = s * Math.cos(a);
                g[i][1] = s * Math.sin(a);
                g[i][2] = z;
            }
        }

        double esquina(int i, int j, int k, double x, double y, double z) {
            double t = 0.6 - x * x - y * y - z * z;
            if (t < 0) {
                return 0;
            }
            double[] gr = g[p[(p[(p[i & 255] + j) & 255] + k) & 255]];
            t *= t;
            return t * t * (gr[0] * x + gr[1] * y + gr[2] * z);
        }

        /**
         * Una octava, aproximadamente en [−1, 1].
         */
        double ruido(double x, double y, double z) {
            double s = (x + y + z) * F3;
            int i = (int) Math.floor(x + s), j = (int) Math.floor(y + s), k = (int) Math.floor(z + s);
            double t = (i + j + k) * G3, x0 = x - (i - t), y0 = y - (j - t), z0 = z - (k - t);
            int i1, j1, k1, i2, j2, k2;
            if (x0 >= y0) {
                if (y0 >= z0) {
                    i1 = 1;
                    j1 = 0;
                    k1 = 0;
                    i2 = 1;
                    j2 = 1;
                    k2 = 0;
                } else if (x0 >= z0) {
                    i1 = 1;
                    j1 = 0;
                    k1 = 0;
                    i2 = 1;
                    j2 = 0;
                    k2 = 1;
                } else {
                    i1 = 0;
                    j1 = 0;
                    k1 = 1;
                    i2 = 1;
                    j2 = 0;
                    k2 = 1;
                }
            } else {
                if (y0 < z0) {
                    i1 = 0;
                    j1 = 0;
                    k1 = 1;
                    i2 = 0;
                    j2 = 1;
                    k2 = 1;
                } else if (x0 < z0) {
                    i1 = 0;
                    j1 = 1;
                    k1 = 0;
                    i2 = 0;
                    j2 = 1;
                    k2 = 1;
                } else {
                    i1 = 0;
                    j1 = 1;
                    k1 = 0;
                    i2 = 1;
                    j2 = 1;
                    k2 = 0;
                }
            }
            return 32 * (esquina(i, j, k, x0, y0, z0)
                    + esquina(i + i1, j + j1, k + k1, x0 - i1 + G3, y0 - j1 + G3, z0 - k1 + G3)
                    + esquina(i + i2, j + j2, k + k2, x0 - i2 + 2 * G3, y0 - j2 + 2 * G3, z0 - k2 + 2 * G3)
                    + esquina(i + 1, j + 1, k + 1, x0 - 1 + 3 * G3, y0 - 1 + 3 * G3, z0 - 1 + 3 * G3));
        }
    }

    @FunctionalInterface
    public interface Campo {

        double en(double x, double y, double t);
    }

    public static Campo crear(Config c) {
        final Simplex3 base = new Simplex3(c.semilla());
        final double f0 = 1 / (c.longitudOnda() * (c.igualar() ? GRANO : 1)), escala = c.igualar() ? AMPLITUD : 1;
        final double[] amp = new double[c.octavas()];
        double t0 = 0, a = 1;
        for (int o = 0; o < amp.length; o++) {
            amp[o] = a;
            t0 += a;
            a *= c.ganancia();
        }
        final double tot = t0;
        return (x, y, t) -> {
            double s = 0, f = f0;
            for (int o = 0; o < amp.length; o++) {
                double ft = c.tiempoPorOctava() ? f : f0;
                s += amp[o] * base.ruido(f * x + 17.3 * o, f * y + 5.1 * o, ft * t + 11.7 * o);
                f *= c.lacunaridad();
            }
            return Math.max(0, Math.min(1, 0.5 + 0.5 * escala * s / tot));
        };
    }
}
