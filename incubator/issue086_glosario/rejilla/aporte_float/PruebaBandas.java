import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Estudio #86: cuánto se pierde al reducir las 38 bandas (10 nm) de la mezcla espectral agrupándolas ({@link EspectralG}).
 * Para cada número de bandas mide (a) la distancia en Oklab (×100) al resultado de 38 bandas sobre las mezclas de los pares de
 * pigmentos de {@link PruebaMezclaKM} y sobre pares de colores sRGB aleatorios, y (b) el tiempo de una mezcla por muestra con los
 * pigmentos ya preparados. Genera además {@code bandas_franjas.png}. Referencia de orden de magnitud: en Oklab una diferencia
 * apenas visible ronda 2 (0,02 × 100), según la literatura citada de memoria.
 */
public class PruebaBandas {
    static final int[] G = { 1, 2, 3, 4, 5, 6, 8 };
    static final int[][] PIG = { { 0x1A33CC, 0xE6D91A }, { 0xD91A1A, 0x1A33CC }, { 0xD91A1A, 0xE6D91A }, { 0x0000FF, 0xFFFF00 } };
    static final String[] PAR = { "azul / amarillo", "rojo / azul", "rojo / amarillo", "azul / amarillo (primarios RGB puros)" };

    static double[] lin(int rgb) { return new double[] { Oklab.lin(((rgb >> 16) & 255) / 255.0), Oklab.lin(((rgb >> 8) & 255) / 255.0), Oklab.lin((rgb & 255) / 255.0) }; }
    static double c01(double v) { return Math.max(0, Math.min(1, v)); }
    static double[] ok(double[] l) { double[] o = new double[3]; Oklab.desdeLineal(c01(l[0]), c01(l[1]), c01(l[2]), o); return o; }
    static double de(double[] a, double[] b) {
        double[] x = ok(a), y = ok(b);
        return 100 * Math.sqrt((x[0] - y[0]) * (x[0] - y[0]) + (x[1] - y[1]) * (x[1] - y[1]) + (x[2] - y[2]) * (x[2] - y[2]));
    }
    static int srgb(double[] l) { int v = 0; for (int i = 0; i < 3; i++) v = v << 8 | (int) Math.round(255 * c01(Oklab.gam(c01(l[i])))); return v; }

    static String stats(double[] e) {
        double[] s = e.clone(); Arrays.sort(s);
        double m = 0; for (double v : s) m += v; m /= s.length;
        return String.format("media %5.2f  p95 %5.2f  máx %5.2f", m, s[(int) (0.95 * (s.length - 1))], s[s.length - 1]);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        EspectralG[] E = new EspectralG[G.length];
        for (int i = 0; i < G.length; i++) E[i] = new EspectralG(G[i]);

        // 0) con g = 1 debe coincidir con Espectral
        double dmax = 0;
        for (int[] p : PIG) for (double t = 0; t <= 1.0001; t += 0.1) {
            double[] a = Espectral.mezcla(lin(p[0]), lin(p[1]), 1 - t, t), b = E[0].mezcla(lin(p[0]), lin(p[1]), 1 - t, t);
            for (int k = 0; k < 3; k++) dmax = Math.max(dmax, Math.abs(a[k] - b[k]));
        }
        System.out.printf("g=1 frente a Espectral: diferencia máxima %.2e%n%n", dmax);

        // conjuntos de prueba
        int np = PIG.length * 19; double[][][] tubo = new double[np][3][];
        int q = 0;
        for (int[] p : PIG) for (int s = 1; s <= 19; s++) { double t = s / 20.0; tubo[q++] = new double[][] { lin(p[0]), lin(p[1]), { t } }; }
        Random rnd = new Random(86); int nr = 3000; double[][][] alea = new double[nr][3][];
        for (int i = 0; i < nr; i++) alea[i] = new double[][] { lin(rnd.nextInt(0x1000000)), lin(rnd.nextInt(0x1000000)), { 0.25 + 0.25 * rnd.nextInt(3) } };

        // 1) error frente a 38 bandas
        System.out.println("Distancia Oklab ×100 respecto a 38 bandas");
        double[][] refT = new double[np][], refA = new double[nr][];
        for (int i = 0; i < np; i++) refT[i] = E[0].mezcla(tubo[i][0], tubo[i][1], 1 - tubo[i][2][0], tubo[i][2][0]);
        for (int i = 0; i < nr; i++) refA[i] = E[0].mezcla(alea[i][0], alea[i][1], 1 - alea[i][2][0], alea[i][2][0]);
        for (int j = 1; j < G.length; j++) {
            double[] et = new double[np], ea = new double[nr];
            for (int i = 0; i < np; i++) et[i] = de(refT[i], E[j].mezcla(tubo[i][0], tubo[i][1], 1 - tubo[i][2][0], tubo[i][2][0]));
            for (int i = 0; i < nr; i++) ea[i] = de(refA[i], E[j].mezcla(alea[i][0], alea[i][1], 1 - alea[i][2][0], alea[i][2][0]));
            System.out.printf("%2d bandas | pares de tubo: %s | aleatorios (%d): %s%n", E[j].n, stats(et), nr, stats(ea));
        }

        // 2) tiempo por mezcla con pigmentos preparados
        System.out.println("\nTiempo por mezcla (pigmentos ya preparados, 1 hilo)");
        int M = 4000; EspectralG.Pig[] pa = new EspectralG.Pig[0];
        double[] out = new double[3];
        for (int j = 0; j < G.length; j++) {
            EspectralG e = E[j]; EspectralG.Pig a = e.prepara(lin(0x1A33CC)), b = e.prepara(lin(0xE6D91A));
            double acc = 0;
            for (int w = 0; w < 300000; w++) { e.mezcla(a, b, 0.3, 0.7, out); acc += out[0]; }
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 5; rep++) {
                long t0 = System.nanoTime();
                for (int w = 0; w < 1000000; w++) { double t = (w % M) / (double) M; e.mezcla(a, b, 1 - t, t, out); acc += out[1]; }
                best = Math.min(best, System.nanoTime() - t0);
            }
            System.out.printf("%2d bandas: %6.1f ns/mezcla  (%s)%n", e.n, best / 1e6, acc == 12345 ? "" : "ok");
        }

        // 3) imagen: por cada par, una franja por número de bandas
        int W = 520, X0 = 190, H = 26;
        BufferedImage im = new BufferedImage(X0 + W + 10, PIG.length * (G.length * (H + 4) + 26), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        g.setColor(new Color(0xF5F1E8)); g.fillRect(0, 0, im.getWidth(), im.getHeight());
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        int y = 0;
        for (int p = 0; p < PIG.length; p++) {
            g.setColor(Color.DARK_GRAY); g.drawString(PAR[p], 10, y + 16); y += 26;
            double[] la = lin(PIG[p][0]), lb = lin(PIG[p][1]);
            for (int j = 0; j < G.length; j++) {
                EspectralG.Pig a = E[j].prepara(la), b = E[j].prepara(lb);
                for (int x = 0; x < W; x++) { double t = x / (W - 1.0); E[j].mezcla(a, b, 1 - t, t, out); g.setColor(new Color(srgb(out))); g.fillRect(X0 + x, y, 1, H); }
                g.setColor(Color.DARK_GRAY); g.drawString(E[j].n + " bandas" + (j == 0 ? " (referencia)" : ""), 10, y + 18);
                y += H + 4;
            }
        }
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "bandas_franjas.png"));
    }
}
