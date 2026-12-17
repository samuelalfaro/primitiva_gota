import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Trébol RGB aditivo (tres discos, centro blanco) -> planchas vectoriales CMY.
 * Planchas ideales: C = ¬R, M = ¬G, Y = ¬B, es decir, la plancha k = (disco a ∪ disco b) \ disco k.
 * Cuatro caminos para obtenerlas:
 *   1. Raster con calados (RejillaN + Modelo.Placas, sumar discos a y b, calar el disco k).
 *   2. Campo implícito (union = min, diferencia = max(a,-b)).
 *   3. java.awt.geom.Area (booleanas vectoriales).
 *   4. SVG con multiply (el renderizador hace las booleanas).
 * Y el efecto del desajuste de planchas con y sin "choke" (trapping).
 */
public class Trebol {
    static final int W = 560, H = 560, N = 3, S = 6;           // S: muestras por lado para los caminos 2 y 3
    static final double R = 170, D = 105, CX = 280, CY = 300, TRAP = 5;
    static final double[][] C = {
        {CX, CY - D},
        {CX + D * Math.cos(Math.PI / 6), CY + D * 0.5},
        {CX - D * Math.cos(Math.PI / 6), CY + D * 0.5}};
    static final double[][] OFF = {{-2, -1.5}, {2.5, 1.5}, {0, -3}};
    static final double[][] CERO = {{0, 0}, {0, 0}, {0, 0}};
    static final int[][] CLARAS = {{2}, {2, 0}, {}};            // por plancha, las planchas más claras (Y < C < M)
    static final String[] NOM = {"C", "M", "Y"};
    static final int[][] TINTA = {{0, 255, 255}, {255, 0, 255}, {255, 255, 0}};

    // ---------- camino 2: implícito ----------
    static double s(int i, double x, double y) { return Math.hypot(x - C[i][0], y - C[i][1]) - R; }
    static double fPlaca(int k, double x, double y) {
        int a = (k + 1) % 3, b = (k + 2) % 3;
        return Math.max(Math.min(s(a, x, y), s(b, x, y)), -s(k, x, y));
    }
    static double banda(double f, double d) { return Math.max(f, -f - d); }
    static double fChoke(int k, double x, double y, boolean choke) {
        double f = fPlaca(k, x, y);
        if (!choke || CLARAS[k].length == 0) return f;
        double bk = banda(f, TRAP), fd = Double.POSITIVE_INFINITY;
        for (int l : CLARAS[k]) fd = Math.min(fd, Math.max(bk, banda(fPlaca(l, x, y), TRAP)));
        return Math.max(f, -fd);
    }
    static float[][] ruta2(double[][] off, boolean choke) {
        float[][] p = new float[N][W * H];
        java.util.stream.IntStream.range(0, H).parallel().forEach(j -> {
            for (int i = 0; i < W; i++) for (int k = 0; k < N; k++) {
                int c = 0;
                for (int sy = 0; sy < S; sy++) for (int sx = 0; sx < S; sx++) {
                    double x = i + (sx + 0.5) / S - off[k][0], y = j + (sy + 0.5) / S - off[k][1];
                    if (fChoke(k, x, y, choke) <= 0) c++;
                }
                p[k][j * W + i] = c / (float) (S * S);
            }
        });
        return p;
    }

    // ---------- camino 1: raster con calados ----------
    static double cl(double v) { return Math.max(0, Math.min(1, v)); }
    static float[][] ruta1(double[][] off) {
        RejillaN r = new RejillaN(N, () -> new Modelo.Placas(N));
        for (int k = 0; k < N; k++) {
            final int kk = k, a = (k + 1) % 3, b = (k + 2) % 3;
            final float[] pone = new float[N], cala = new float[N];
            Arrays.fill(pone, Float.NaN); Arrays.fill(cala, Float.NaN);
            pone[k] = 1; cala[k] = 0;
            final double dx = off[k][0], dy = off[k][1];
            r.aporta(new Rectangle2D.Double(0, 0, W, H), (x, y, out) -> {
                double xx = x - dx, yy = y - dy;
                out.accept(new AporteN(pone, 1f, cl(0.5 - s(a, xx, yy)), 1));
                out.accept(new AporteN(pone, 1f, cl(0.5 - s(b, xx, yy)), 1));
                out.accept(new AporteN(cala, -1f, cl(0.5 - s(kk, xx, yy)), 2));
            });
        }
        float[][] m = r.entinta(W, H);
        float[][] p = new float[N][W * H];
        for (int k = 0; k < N; k++) for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
            double t = 0;
            for (int sy = 0; sy < N; sy++) for (int sx = 0; sx < N; sx++) t += m[k][(j * N + sy) * W * N + i * N + sx];
            p[k][j * W + i] = (float) (t / (N * N));
        }
        return p;
    }

    // ---------- camino 3: Area ----------
    static Area disco(int i) { return new Area(new Ellipse2D.Double(C[i][0] - R, C[i][1] - R, 2 * R, 2 * R)); }
    static Area placa(int k) {
        Area a = disco((k + 1) % 3); a.add(disco((k + 2) % 3)); a.subtract(disco(k)); return a;
    }
    static Area bandaA(Area p, double d) {
        Area st = new Area(new BasicStroke((float) (2 * d), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(p));
        st.intersect(p); return st;
    }
    static Area placaChoke(int k, boolean choke) {
        Area p = placa(k);
        if (!choke || CLARAS[k].length == 0) return p;
        Area bk = bandaA(p, TRAP), d = new Area();
        for (int l : CLARAS[k]) { Area t = bandaA(placa(l), TRAP); t.intersect(bk); d.add(t); }
        p.subtract(d); return p;
    }
    static float[] rasteriza(Shape f, double dx, double dy) {
        BufferedImage im = new BufferedImage(W * S, H * S, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = im.createGraphics();
        g.setColor(Color.WHITE);
        g.scale(S, S); g.translate(dx, dy);
        g.fill(f); g.dispose();
        byte[] d = ((java.awt.image.DataBufferByte) im.getRaster().getDataBuffer()).getData();
        float[] p = new float[W * H];
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
            int c = 0;
            for (int sy = 0; sy < S; sy++) for (int sx = 0; sx < S; sx++) if (d[(j * S + sy) * W * S + i * S + sx] != 0) c++;
            p[j * W + i] = c / (float) (S * S);
        }
        return p;
    }
    static float[][] ruta3(double[][] off, boolean choke) {
        float[][] p = new float[N][];
        for (int k = 0; k < N; k++) p[k] = rasteriza(placaChoke(k, choke), off[k][0], off[k][1]);
        return p;
    }

    // ---------- camino 4: SVG ----------
    static String trazo(Shape f) {
        StringBuilder sb = new StringBuilder();
        double[] c = new double[6];
        for (PathIterator it = f.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(c)) {
                case PathIterator.SEG_MOVETO -> sb.append(String.format(Locale.ROOT, "M%.3f %.3f", c[0], c[1]));
                case PathIterator.SEG_LINETO -> sb.append(String.format(Locale.ROOT, "L%.3f %.3f", c[0], c[1]));
                case PathIterator.SEG_QUADTO -> sb.append(String.format(Locale.ROOT, "Q%.3f %.3f %.3f %.3f", c[0], c[1], c[2], c[3]));
                case PathIterator.SEG_CUBICTO -> sb.append(String.format(Locale.ROOT, "C%.3f %.3f %.3f %.3f %.3f %.3f", c[0], c[1], c[2], c[3], c[4], c[5]));
                case PathIterator.SEG_CLOSE -> sb.append('Z');
            }
        }
        return sb.toString();
    }
    static void svg(File dst, double[][] off, boolean choke) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\" width=\"%d\" height=\"%d\">\n", W, H, W, H));
        sb.append("<g style=\"isolation:isolate\">\n<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/>\n");
        for (int k = 0; k < N; k++) {
            Area a = placaChoke(k, choke);
            sb.append(String.format(Locale.ROOT, "<path id=\"%s\" fill=\"#%02x%02x%02x\" fill-rule=\"evenodd\" style=\"mix-blend-mode:multiply\" transform=\"translate(%.2f %.2f)\" d=\"%s\"/>\n",
                NOM[k], TINTA[k][0], TINTA[k][1], TINTA[k][2], off[k][0], off[k][1], trazo(a)));
        }
        sb.append("</g>\n</svg>\n");
        try (Writer w = new FileWriter(dst)) { w.write(sb.toString()); }
    }

    // ---------- utilidades ----------
    static int[] compuesto(float[][] p) {
        int[] rgb = new int[W * H];
        for (int i = 0; i < W * H; i++) {
            int r = Math.round(255 * (1 - p[0][i])), g = Math.round(255 * (1 - p[1][i])), b = Math.round(255 * (1 - p[2][i]));
            rgb[i] = (r << 16) | (g << 8) | b;
        }
        return rgb;
    }
    static float[][] referencia() {            // trébol de luz sobre negro: canal i = cobertura del disco i; y u = cobertura de la unión
        float[][] r = new float[N + 1][W * H];
        java.util.stream.IntStream.range(0, H).parallel().forEach(j -> {
            for (int i = 0; i < W; i++) {
                int[] c = new int[N + 1];
                for (int sy = 0; sy < S; sy++) for (int sx = 0; sx < S; sx++) {
                    double x = i + (sx + 0.5) / S, y = j + (sy + 0.5) / S;
                    boolean u = false;
                    for (int k = 0; k < N; k++) if (s(k, x, y) <= 0) { c[k]++; u = true; }
                    if (u) c[N]++;
                }
                for (int k = 0; k <= N; k++) r[k][j * W + i] = c[k] / (float) (S * S);
            }
        });
        return r;
    }
    static String dif(String nom, float[][] a, float[][] b) {
        double mx = 0; int n = 0; double suma = 0;
        for (int k = 0; k < N; k++) for (int i = 0; i < W * H; i++) {
            double d = Math.abs(a[k][i] - b[k][i]);
            mx = Math.max(mx, d); suma += d; if (d > 1e-6) n++;
        }
        return String.format(Locale.ROOT, "%-34s max=%.4f  px_distintos(plano)=%d  media=%.2e", nom, mx, n, suma / (N * W * H));
    }
    static BufferedImage img(int[] rgb) {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        im.setRGB(0, 0, W, H, rgb, 0, W); return im;
    }
    static BufferedImage imgPlaca(float[] p, int k) {
        int[] rgb = new int[W * H];
        for (int i = 0; i < W * H; i++) {
            int r = (int) Math.round(255 * (1 - p[i]) + TINTA[k][0] * p[i]);
            int g = (int) Math.round(255 * (1 - p[i]) + TINTA[k][1] * p[i]);
            int b = (int) Math.round(255 * (1 - p[i]) + TINTA[k][2] * p[i]);
            rgb[i] = (r << 16) | (g << 8) | b;
        }
        return img(rgb);
    }
    static void celda(Graphics2D g, BufferedImage im, int x, int y, int lado, String t) {
        g.drawImage(im, x, y + 26, lado, lado, null);
        g.setColor(new Color(40, 40, 40)); g.drawString(t, x + 6, y + 18);
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a.length > 0 ? a[0] : "."); out.mkdirs();
        long t0 = System.currentTimeMillis();
        float[][] ref = referencia();

        float[][] i1 = ruta1(CERO), i2 = ruta2(CERO, false), i3 = ruta3(CERO, false);
        float[][] d2 = ruta2(OFF, false), d3 = ruta3(OFF, false), d1 = ruta1(OFF);
        float[][] t2 = ruta2(OFF, true), t3 = ruta3(OFF, true);
        System.out.println("calculado en " + (System.currentTimeMillis() - t0) + " ms");

        // identidad: comp_canal = ref_canal + (1-u)
        for (var par : new Object[][] {{"camino 1 (raster)", i1}, {"camino 2 (implicito)", i2}, {"camino 3 (Area)", i3}}) {
            float[][] p = (float[][]) par[1];
            double mx = 0;
            for (int k = 0; k < N; k++) for (int i = 0; i < W * H; i++)
                mx = Math.max(mx, Math.abs((1 - p[k][i]) - (ref[k][i] + (1 - ref[N][i]))));
            System.out.printf(Locale.ROOT, "identidad comp = ref + (1-u)  %-22s max|err| = %.4f%n", par[0], mx);
        }
        System.out.println("--- planchas ideales");
        System.out.println(dif("1 vs 2", i1, i2));
        System.out.println(dif("1 vs 3", i1, i3));
        System.out.println(dif("2 vs 3", i2, i3));
        System.out.println("--- planchas desajustadas");
        System.out.println(dif("1 vs 2", d1, d2));
        System.out.println(dif("2 vs 3", d2, d3));
        System.out.println("--- desajuste + choke");
        System.out.println(dif("2 vs 3", t2, t3));

        svg(new File(out, "trebol_planchas.svg"), CERO, false);
        svg(new File(out, "trebol_planchas_desajuste.svg"), OFF, false);
        svg(new File(out, "trebol_planchas_choke.svg"), OFF, true);

        // referencia de composicion (camino 3) para comparar con Chromium
        ImageIO.write(img(compuesto(i3)), "png", new File(out, "ref_ideal.png"));
        ImageIO.write(img(compuesto(d3)), "png", new File(out, "ref_desajuste.png"));
        ImageIO.write(img(compuesto(t3)), "png", new File(out, "ref_choke.png"));

        // lamina 1
        int L = 420, hh = L + 26;
        BufferedImage lam = new BufferedImage(4 * L, 2 * hh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = lam.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, lam.getWidth(), lam.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        int[] rl = new int[W * H];
        for (int i = 0; i < W * H; i++)
            rl[i] = (Math.round(255 * ref[0][i]) << 16) | (Math.round(255 * ref[1][i]) << 8) | Math.round(255 * ref[2][i]);
        celda(g, img(rl), 0, 0, L, "RGB aditivo (luz sobre negro)");
        for (int k = 0; k < N; k++) celda(g, imgPlaca(i3[k], k), (k + 1) * L, 0, L, "plancha " + NOM[k] + " = " + "(" + "GBR".charAt(k) + "∪" + "BRG".charAt(k) + ")\\" + "RGB".charAt(k));
        celda(g, img(compuesto(i3)), 0, hh, L, "CMY compuesto, ideal");
        celda(g, img(compuesto(d3)), L, hh, L, "con desajuste de planchas");
        celda(g, img(compuesto(t3)), 2 * L, hh, L, "desajuste + choke de " + TRAP + " px");
        int[] rem = new int[W * H];
        for (int i = 0; i < W * H; i++) {
            double r = 235, gg = 235, b = 235;
            for (int k = 0; k < N; k++) {
                double q = Math.max(0, d3[k][i] - t3[k][i]);
                r = r * (1 - q) + TINTA[k][0] * q * 0.8; gg = gg * (1 - q) + TINTA[k][1] * q * 0.8; b = b * (1 - q) + TINTA[k][2] * q * 0.8;
            }
            rem[i] = ((int) r << 16) | ((int) gg << 8) | (int) b;
        }
        celda(g, img(rem), 3 * L, hh, L, "tinta que quita el choke");
        g.dispose();
        ImageIO.write(lam, "png", new File(out, "trebol_planchas.png"));

        // zoom
        int[][] cajas = {{220, 8, 120, 120}, {220, 240, 120, 120}};
        int Z = 4;
        BufferedImage[] v = {img(compuesto(i3)), img(compuesto(d3)), img(compuesto(t3))};
        String[] tit = {"ideal", "desajuste", "desajuste + choke"};
        BufferedImage zm = new BufferedImage(3 * 120 * Z, 2 * (120 * Z + 26), BufferedImage.TYPE_INT_RGB);
        g = zm.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, zm.getWidth(), zm.getHeight());
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        for (int f = 0; f < 2; f++) for (int c = 0; c < 3; c++) {
            BufferedImage sub = v[c].getSubimage(cajas[f][0], cajas[f][1], cajas[f][2], cajas[f][3]);
            int x = c * 120 * Z, y = f * (120 * Z + 26);
            g.drawImage(sub, x, y + 26, 120 * Z, 120 * Z, null);
            g.setColor(new Color(40, 40, 40)); g.drawString((f == 0 ? "arco exterior: " : "centro: ") + tit[c], x + 6, y + 18);
        }
        g.dispose();
        ImageIO.write(zm, "png", new File(out, "trebol_zoom.png"));
        System.out.println("listo " + (System.currentTimeMillis() - t0) + " ms");
    }
}
