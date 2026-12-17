import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Trébol: spread (la tinta clara se extiende por debajo de la oscura) frente al choke, medido en huecos de papel. */
public class TrebolSpread {
    static final int[][] OSCURAS = {{1}, {}, {0, 1}};        // por plancha, las más oscuras bajo las que se extiende (C bajo M; Y bajo M y C)
    static Area dilata(Area p, double d) {
        Area st = new Area(new BasicStroke((float) (2 * d), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(p));
        st.add(p); return st;
    }
    static Area spread(int k, double d) {
        Area p = Trebol.placa(k);
        if (OSCURAS[k].length == 0) return p;
        Area dl = dilata(p, d), extra = new Area();
        for (int o : OSCURAS[k]) { Area t = Trebol.placa(o); t.intersect(dl); extra.add(t); }
        p.add(extra); return p;
    }
    static float[][] planchas(double[][] off, int modo, double d) {
        float[][] p = new float[Trebol.N][];
        for (int k = 0; k < Trebol.N; k++)
            p[k] = Trebol.rasteriza(modo == 1 ? spread(k, d) : Trebol.placaChoke(k, modo == 2), off[k][0], off[k][1]);
        return p;
    }
    public static void main(String[] a) throws Exception {
        File out = new File(a[0]); out.mkdirs();
        float[][] ref = Trebol.referencia();
        int W = Trebol.W, H = Trebol.H;
        double[] ds = {1.5, 3, 5};
        float[][] ideal = planchas(Trebol.CERO, 0, 0);
        String[] nom = {"desajuste solo", "spread", "choke 5 px"};
        // hueco = papel (sin tinta alguna) en un pixel que la figura ideal cubre con tinta o toca por dentro; se excluye el blanco de diseño (centro)
        java.util.function.Function<float[][], int[]> huecos = p -> {
            int n = 0, f = 0;
            for (int i = 0; i < W * H; i++) {
                boolean centro = ref[0][i] > 0.99 && ref[1][i] > 0.99 && ref[2][i] > 0.99;
                boolean dentro = ref[Trebol.N][i] > 0.99 && !centro;
                // hueco: pixel entero dentro de la figura, sin nada de tinta
                double tinta = Math.max(p[0][i], Math.max(p[1][i], p[2][i]));
                if (dentro && tinta < 0.5) n++;
                // papel visible junto al borde exterior: pixel de la figura casi vacío
                if (dentro && tinta < 0.9) f++;
            }
            return new int[]{n, f};
        };
        System.out.println("huecos de papel dentro de la figura (px con tinta<0.5 / <0.9)");
        int[] h0 = huecos.apply(Trebol.ruta3(Trebol.OFF, false)); System.out.println("desajuste solo : " + h0[0] + " / " + h0[1]);
        int[] h2 = huecos.apply(Trebol.ruta3(Trebol.OFF, true)); System.out.println("choke 5        : " + h2[0] + " / " + h2[1]);
        BufferedImage[] v = new BufferedImage[ds.length + 1];
        for (int q = 0; q < ds.length; q++) {
            float[][] sp = planchas(Trebol.OFF, 1, ds[q]);
            int[] h = huecos.apply(sp);
            float[][] si = planchas(Trebol.CERO, 1, ds[q]);
            int cambio = 0;
            for (int k = 0; k < 3; k++) for (int i = 0; i < W * H; i++) if (Math.abs(si[k][i] - ideal[k][i]) > 0.5) { cambio++; }
            System.out.printf(Locale.ROOT, "spread %.1f px  : %d / %d   (muestras de plancha que cambian en el ideal: %d)%n", ds[q], h[0], h[1], cambio);
            v[q] = Trebol.img(Trebol.compuesto(sp));
        }
        v[ds.length] = Trebol.img(Trebol.compuesto(planchas(Trebol.OFF, 2, 0)));
        BufferedImage base = Trebol.img(Trebol.compuesto(Trebol.ruta3(Trebol.OFF, false)));
        // vertice izquierdo (el mismo recorte que trebol_vertice) x4: desajuste | spread 1.5 | spread 3 | spread 5 | choke
        int[] caja = {85, 170, 60, 60}; int Z = 5, L = 60 * Z;
        BufferedImage[] col = {base, v[0], v[1], v[2], v[3]};
        String[] t = {"desajuste", "spread 1,5", "spread 3", "spread 5", "choke 5"};
        BufferedImage im = new BufferedImage(5 * L, L + 24, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics(); g.setColor(Color.WHITE); g.fillRect(0, 0, im.getWidth(), im.getHeight());
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        for (int c = 0; c < 5; c++) {
            g.drawImage(col[c].getSubimage(caja[0], caja[1], caja[2], caja[3]), c * L, 24, L, L, null);
            g.setColor(new Color(40, 40, 40)); g.drawString(t[c], c * L + 6, 17);
        }
        g.dispose();
        ImageIO.write(im, "png", new File(out, "trebol_spread.png"));
        // composición completa con spread 3
        ImageIO.write(v[1], "png", new File(out, "trebol_spread3_completo.png"));
    }
}
