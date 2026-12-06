import java.util.Arrays;
import java.util.function.DoubleBinaryOperator;

/** Estudio #86: forma de la distribución y nitidez de los dos ruidos con grano y amplitud iguales (12 semillas, campos de 256 × 256 con
 * longitud de onda 30): desviación típica, percentiles 5 y 95, curtosis, y gradiente medio (nitidez de los bordes entre picos y valles). */
public class PruebaRuidoForma {
    static final int N = 256;
    public static void main(String[] args) {
        for (Ruido2D.Tipo t : Ruido2D.Tipo.values()) {
            double sd = 0, p5 = 0, p95 = 0, ku = 0, gr = 0, grn = 0; int S = 12;
            for (int s = 0; s < S; s++) {
                Ruido2D.Config c = new Ruido2D.Config(t, 100 + s, 30, 4, 2.03, 0.5, 37, true);
                DoubleBinaryOperator r = Ruido2D.crear(c);
                double[] f = new double[N * N]; double m = 0;
                for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) { f[y * N + x] = r.applyAsDouble(x + 1000.5, y + 1000.5); m += f[y * N + x]; }
                m /= f.length; double v = 0, k4 = 0, g = 0;
                for (double a : f) { v += (a - m) * (a - m); k4 += Math.pow(a - m, 4); }
                v /= f.length; k4 /= f.length;
                for (int y = 0; y < N - 1; y++) for (int x = 0; x < N - 1; x++) g += Math.hypot(f[y * N + x + 1] - f[y * N + x], f[(y + 1) * N + x] - f[y * N + x]);
                g /= (N - 1) * (N - 1);
                double[] o = f.clone(); Arrays.sort(o);
                sd += Math.sqrt(v); p5 += o[(int) (0.05 * o.length)]; p95 += o[(int) (0.95 * o.length)]; ku += k4 / (v * v); gr += g; grn += g / Math.sqrt(v);
            }
            System.out.printf("%-9s desviación %.3f  p5 %.3f  p95 %.3f  curtosis %.2f  gradiente medio %.4f  (gradiente/desviación %.3f)%n", t, sd / S, p5 / S, p95 / S, ku / S, gr / S, grn / S);
        }
    }
}
