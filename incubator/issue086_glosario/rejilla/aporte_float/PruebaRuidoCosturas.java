import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Estudio #86: el ruido de {@link PruebaRuidoGota} solo, en una gota con los centros cerca (d = 5) y radios 3 y 1 (escala ×45 px), donde
 * las costuras entre tapas y cinta se notan: d &gt; r1 + r2 = 4, así que hay envolvente y la cinta es un tronco de cono. Cuatro paneles:
 * el ruido en coordenadas del plano (control), en uv física, las zonas (tapa 1, cinta, tapa 2) y la diferencia entre los dos primeros
 * (×4). Escribe {@code ruido_costuras.png} e imprime la diferencia por zona.
 */
public class PruebaRuidoCosturas {
    public static final int PW = 440, PH = 340, FONDO = 0xFFF5F1E8;
    static final double E = 45, X1 = 150, X2 = X1 + 5 * E, Y0 = 170, R1 = 3 * E, R2 = 1 * E, L = 5 * E;

    /** modo 0: plano; 1: uv; 2: zonas; 3: marco de la espina (muestra). */
    static AporteE.GeometriaE geo(Gota g, PruebaRuidoGota.Ruido n, int modo, double[][] pig, double signo, Opciones op) {
        final var cortes = op.tira().cortes(g);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        return new AporteE.GeometriaE() {
            @Override public Rectangle2D bounds() { return g.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
                    var uv = capa.punto().uv();
                    double[] d = Coordenadas.discoTapa(uv, a1, a3);
                    int zona = d == null ? 1 : (d[2] == 0 ? 0 : 2);
                    double along, lat;
                    if (modo == 0) { along = x - X1; lat = y - Y0; }
                    else if (modo == 3) {   // marco de la espina por la muestra: a lo largo = t·L + axial·r(t), a lo ancho = lateral·r(t)
                        var m = capa.punto().muestra();
                        double r = R1 + (R2 - R1) * m.t();
                        along = m.t() * L + m.axial() * r; lat = signo * m.lateral() * r;
                    }
                    else if (d != null) { double r = zona == 0 ? R1 : R2; along = zona == 0 ? -r * d[1] : L + r * d[1]; lat = signo * r * d[0]; }
                    else {
                        double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1))), u = Math.max(0, Math.min(1, uv.u()));
                        along = v * L; lat = signo * (2 * u - 1) * (R1 + (R2 - R1) * v);
                    }
                    double esp = modo == 2 ? 1.5 : 0.03 + 0.37 * n.fbm(along, lat, 30);
                    out.accept(new AporteE(pig[modo == 2 ? zona : 0], 1, esp, capa.cobertura(), 1));
                });
            }
        };
    }

    public static BufferedImage panel(int modo, double signo, PruebaRuidoGota.Ruido n) {
        Gota g = Gota.lineal(new Point2D.Double(X1, Y0), R1, new Point2D.Double(X2, Y0), R2, Perfil.recto());
        double[][] pig = { TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.AZUL), TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.AMARILLO), TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.ROJO) };
        // zonas: tapa 1 roja, cinta amarilla, tapa 2 azul
        double[][] zp = { pig[2], pig[1], pig[0] };
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        rj.aporta(geo(g, n, modo, modo == 2 ? zp : pig, signo, Opciones.POR_DEFECTO));
        BufferedImage im = new BufferedImage(PW, PH, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        rj.prensa(im);
        return im;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        BufferedImage plano = panel(0, 1, new PruebaRuidoGota.Perlin(86)), zonas = panel(2, 1, new PruebaRuidoGota.Perlin(86));
        BufferedImage[] uv = { panel(1, 1, new PruebaRuidoGota.Perlin(86)), panel(1, -1, new PruebaRuidoGota.Perlin(86)) }, ms = { panel(3, 1, new PruebaRuidoGota.Perlin(86)), panel(3, -1, new PruebaRuidoGota.Perlin(86)) };
        BufferedImage im2 = mejor(plano, zonas, uv), im3 = mejor(plano, zonas, ms);
        System.out.println("uv (cinta y tapas por discoTapa):"); BufferedImage d2 = difPorZona(plano, zonas, im2);
        System.out.println("marco de la espina (muestra):"); BufferedImage d3 = difPorZona(plano, zonas, im3);
        BufferedImage out = new BufferedImage(3 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(plano, 0, 0, null); g.drawImage(im2, PW, 0, null); g.drawImage(im3, 2 * PW, 0, null);
        g.drawImage(zonas, 0, PH, null); g.drawImage(d2, PW, PH, null); g.drawImage(d3, 2 * PW, PH, null);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        g.drawString("ruido en coordenadas del plano (control)", 10, 16); g.drawString("uv física: discoTapa + cinta (d = 5, r 3 y 1)", PW + 10, 16);
        g.drawString("marco de la espina: t · L + axial · r, lateral · r", 2 * PW + 10, 16);
        g.drawString("zonas: tapa 1 roja, cinta amarilla, tapa 2 azul", 10, PH + 16); g.drawString("diferencia con el control ×4 (blanco = igual)", PW + 10, PH + 16);
        g.drawString("diferencia con el control ×4", 2 * PW + 10, PH + 16);
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "ruido_costuras.png"));
    }

    /** De los dos signos del lado, el de menor diferencia media con el control. */
    public static BufferedImage mejor(BufferedImage plano, BufferedImage zonas, BufferedImage[] c) {
        double[] med = new double[2];
        for (int k = 0; k < 2; k++) { double s = 0; long n = 0; for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) { if ((zonas.getRGB(x, y) & 0xFFFFFF) == (FONDO & 0xFFFFFF)) continue; s += dif(plano.getRGB(x, y), c[k].getRGB(x, y)); n++; } med[k] = s / n; }
        return med[0] <= med[1] ? c[0] : c[1];
    }

    /** Imprime la diferencia por zona (el color del panel de zonas dice a cuál pertenece cada píxel) y devuelve la imagen de diferencias ×4. */
    static BufferedImage difPorZona(BufferedImage plano, BufferedImage zonas, BufferedImage im2) {
        double[] sum = new double[3]; int[] max = new int[3]; long[] cnt = new long[3];
        BufferedImage dif = new BufferedImage(PW, PH, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < PH; y++) for (int x = 0; x < PW; x++) {
            int z = zonas.getRGB(x, y), p = plano.getRGB(x, y), q = im2.getRGB(x, y);
            if ((z & 0xFFFFFF) == (FONDO & 0xFFFFFF)) { dif.setRGB(x, y, FONDO); continue; }
            int r = (z >> 16) & 255, gg = (z >> 8) & 255, b = z & 255;
            int zona = r > 150 && b < 100 && gg < 100 ? 0 : (b > r ? 2 : 1);
            int dd = dif(p, q); sum[zona] += dd; max[zona] = Math.max(max[zona], dd); cnt[zona]++;
            int v = Math.max(0, 255 - Math.min(255, 4 * dd)); dif.setRGB(x, y, 0xFF000000 | v << 16 | v << 8 | v);
        }
        String[] nz = { "tapa 1 (r 3)", "cinta", "tapa 2 (r 1)" };
        for (int i = 0; i < 3; i++) System.out.printf("  %-13s media %.2f  máxima %d niveles (%d píxeles)%n", nz[i], sum[i] / Math.max(1, cnt[i]), max[i], cnt[i]);
        return dif;
    }

    static int dif(int a, int b) { int m = 0; for (int sh = 0; sh < 24; sh += 8) m = Math.max(m, Math.abs(((a >> sh) & 255) - ((b >> sh) & 255))); return m; }
}
