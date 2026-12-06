import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.DoubleBinaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: {@link Ruido3D} (simplex 3D, el tiempo como tercera coordenada). (1) Calibra la longitud de onda y la amplitud para que un corte
 * a t fijo tenga el mismo grano y la misma desviación que el ruido 2D de {@link Ruido2D} (el cuadrado, al que el simplex 2D se iguala). (2) Compara el corte a t = 0 y a t = 0,37 con
 * el 2D (grano, desviación, curtosis). (3) Mide la continuidad en el tiempo: diferencia media entre fotogramas consecutivos
 * frente al gradiente espacial. Escribe {@code ruido_3d.png}: seis fotogramas con t creciente, con y sin tiempo por octava.
 */
public class PruebaRuido3D {
    static final int N = PruebaRuidoGrano.N;

    static double[][] corte(Ruido3D.Campo c, double t) {
        double[][] f = new double[N][N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) f[y][x] = c.en(x + 1000.5, y + 1000.5, t);
        return f;
    }

    static void resumen(String et, double[][] f) {
        double m = PruebaRuidoGrano.media(f), sd = PruebaRuidoGrano.desv(f, m), k4 = 0;
        for (double[] r : f) for (double v : r) k4 += Math.pow(v - m, 4);
        k4 /= N * N;
        System.out.printf("%-34s grano %.2f px  media %.3f  desviación %.3f  curtosis %.2f%n", et, PruebaRuidoGrano.grano(f), m, sd, k4 / Math.pow(sd, 4));
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        // referencia: simplex 2D igualado
        DoubleBinaryOperator r2 = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.CUADRADO, 30));   // el cuadrado es la referencia de grano y amplitud
        double[][] ref = new double[N][N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) ref[y][x] = r2.applyAsDouble(x + 1000.5, y + 1000.5);
        resumen("referencia: 2D cuadrado", ref);
        // 3D sin calibrar a t = 0,37
        Ruido3D.GRANO = 1; Ruido3D.AMPLITUD = 1;
        double[][] f0 = corte(Ruido3D.crear(Ruido3D.Config.por(30)), 0.37);
        double g0 = PruebaRuidoGrano.grano(f0), gr = PruebaRuidoGrano.grano(ref);
        double s0 = PruebaRuidoGrano.desv(f0, PruebaRuidoGrano.media(f0)), sr = PruebaRuidoGrano.desv(ref, PruebaRuidoGrano.media(ref));
        resumen("3D sin calibrar, t = 0,37", f0);
        Ruido3D.GRANO = gr / g0;
        double[][] f1 = corte(Ruido3D.crear(Ruido3D.Config.por(30)), 0.37);
        Ruido3D.AMPLITUD = sr / PruebaRuidoGrano.desv(f1, PruebaRuidoGrano.media(f1));
        System.out.printf("calibración: longitud de onda ×%.3f, amplitud ×%.3f%n", Ruido3D.GRANO, Ruido3D.AMPLITUD);
        Ruido3D.Campo c = Ruido3D.crear(Ruido3D.Config.por(30));
        resumen("3D calibrado, t = 0", corte(c, 0));
        resumen("3D calibrado, t = 0,37", corte(c, 0.37));
        resumen("3D calibrado, t = 123,4", corte(c, 123.4));

        // continuidad: |f(t + dt) − f(t)| medio frente al gradiente espacial por píxel
        for (boolean tpo : new boolean[] { true, false }) {
            Ruido3D.Campo cc = Ruido3D.crear(Ruido3D.Config.por(30).conTiempoPorOctava(tpo));
            double[][] a = corte(cc, 10), b = corte(cc, 11); double dt = 0, ds = 0;
            for (int y = 0; y < N - 1; y++) for (int x = 0; x < N - 1; x++) { dt += Math.abs(b[y][x] - a[y][x]); ds += Math.hypot(a[y][x + 1] - a[y][x], a[y + 1][x] - a[y][x]); }
            System.out.printf("tiempo por octava %-5s: cambio medio por unidad de tiempo %.4f; gradiente espacial medio por píxel %.4f (cociente %.2f)%n", tpo, dt / (N * N), ds / (N * N), dt / ds);
        }

        // fotogramas
        int F = 6, step = 10;
        BufferedImage out = new BufferedImage(F * 128, 2 * 128 + 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics(); g.setColor(Color.WHITE); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        for (int fila = 0; fila < 2; fila++) {
            Ruido3D.Campo cc = Ruido3D.crear(Ruido3D.Config.por(30).conTiempoPorOctava(fila == 0));
            for (int k = 0; k < F; k++) for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                int v = (int) Math.round(255 * cc.en(1000.5 + x, 1000.5 + y, k * step)); out.setRGB(k * 128 + x, 20 + fila * 148 + y, v << 16 | v << 8 | v);
            }
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11)); g.setColor(Color.DARK_GRAY);
        g.drawString("arriba: tiempo por octava (las finas cambian más deprisa); abajo: mismo ritmo en todas. t = 0, 10, 20, … 50 (unidades de x, y)", 4, 14);
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "ruido_3d.png"));
    }
}
