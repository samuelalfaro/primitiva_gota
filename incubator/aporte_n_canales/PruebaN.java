import coordenadas.Coordenadas;
import coordenadas.Opciones;
import espectral.*;
import forma.Gota;
import forma.Perfil;
import geometria.Geometria;
import pintado.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Compara la rejilla única con RejillaF (sRGB) y RejillaE (KM), y prueba N = 4 y N = 2. */
public class PruebaN {
    static final int FONDO = 0xFFF5F1E8, W = 420, H = 340, AZUL = 0x1F4E9C, AMARILLO = 0xF2C500, ROJO = 0xC8312B;

    static Gota gota(int k) {
        double[][] g = { { 70, 80, 45, 350, 230, 30 }, { 350, 80, 45, 70, 230, 30 }, { 210, 40, 25, 210, 280, 50 } };
        double[] p = g[k];
        return Gota.lineal(new Point2D.Double(p[0], p[1]), p[2], new Point2D.Double(p[3], p[4]), p[5], Perfil.recto());
    }

    static final double ESCALON = 0.84, DX = 7, DY = 5;

    /** La gota vertical, desplazada: solo se pinta su borde. */
    static Gota contorno() {
        return Gota.lineal(new Point2D.Double(210 + DX, 40 + DY), 25, new Point2D.Double(210 + DX, 280 + DY), 50, Perfil.recto());
    }

    /** Como {@link #tintas}, con escalón: transparente hasta ESCALON (0 = espina, 1 = borde) y opaco desde ahí. */
    static AporteN.Geo borde(Gota g, float[] c) {
        Opciones op = Opciones.POR_DEFECTO;
        var cortes = op.tira().cortes(g);
        return (x, y, out) -> op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
            var uv = capa.punto().uv();
            double[] d = Coordenadas.discoTapa(uv, cortes.c1(), cortes.c3());
            double r = d != null ? Math.hypot(d[0], d[1]) : Math.abs(2 * uv.u() - 1);
            if (r >= ESCALON) out.accept(new AporteN(c, 1, capa.cobertura(), 10));
        });
    }

    static BufferedImage lienzo(int fondo) {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), fondo);
        return im;
    }

    /** Geometría nativa de N canales: degradado de la tinta p (extremo 1) a la q (extremo 2). */
    static AporteN.Geo tintas(Gota g, float[] p, float[] q, float cantidad, double altura) {
        Opciones op = Opciones.POR_DEFECTO;
        var cortes = op.tira().cortes(g);
        return (x, y, out) -> op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
            var uv = capa.punto().uv();
            double v = Math.max(0, Math.min(1, (uv.v() - cortes.c1()) / (cortes.c3() - cortes.c1())));
            float[] c = new float[p.length];
            for (int i = 0; i < c.length; i++) c[i] = (float) (p[i] + (q[i] - p[i]) * v);
            out.accept(new AporteN(c, cantidad, capa.cobertura(), altura));
        });
    }

    static int[] diferencia(BufferedImage a, BufferedImage b) {
        int distintos = 0, max = 0;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int p = a.getRGB(x, y), q = b.getRGB(x, y);
            if (p != q) distintos++;
            for (int s = 0; s < 32; s += 8) max = Math.max(max, Math.abs(((p >> s) & 255) - ((q >> s) & 255)));
        }
        return new int[] { distintos, max };
    }

    public static void main(String[] args) throws Exception {
        int[][] par = { { AZUL, AZUL }, { AMARILLO, AMARILLO }, { ROJO, AMARILLO } };

        // sRGB: las mismas geometrías en las dos rejillas
        RejillaF f = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, color.Modelo.SRGB);
        RejillaN nRgb = new RejillaN(3, Modelo.Srgb::new);
        for (int k = 0; k < 3; k++) {
            int a = par[k][0], b = par[k][1];
            double[] ca = new double[3], cb = new double[3];
            color.Modelo.OKLAB.desdeArgb(a, ca); color.Modelo.OKLAB.desdeArgb(b, cb);
            Pigmento.Degradado fa = x -> new Pigmento(ca[0], ca[1], ca[2], 0.8), fb = x -> new Pigmento(cb[0], cb[1], cb[2], 0.8);
            Geometria g = Pigmento.gota(gota(k), fa, fa, fb, fb, k);
            f.aporta(g);
            nRgb.aporta(g.bounds(), (x, y, out) -> g.aporta(x, y, Opciones.POR_DEFECTO, color.Modelo.SRGB,
                    p -> out.accept(new AporteN(new float[] { p.c0(), p.c1(), p.c2() }, p.opacidad(), p.cobertura(), p.altura()))));
        }

        double[] negro = new double[3];
        color.Modelo.OKLAB.desdeArgb(0, negro);
        Pigmento.Degradado escalon = x -> new Pigmento(negro[0], negro[1], negro[2], x >= ESCALON ? 1 : 0);
        Geometria linea = Pigmento.gota(contorno(), escalon, escalon, escalon, escalon, 10);
        f.aporta(linea);
        nRgb.aporta(linea.bounds(), (x, y, out) -> linea.aporta(x, y, Opciones.POR_DEFECTO, color.Modelo.SRGB,
                p -> out.accept(new AporteN(new float[] { p.c0(), p.c1(), p.c2() }, p.opacidad(), p.cobertura(), p.altura()))));

        // KM: las mismas GeometriaE
        RejillaE e = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        RejillaN nKm = new RejillaN(3, () -> new Modelo.Km(AporteE.ESP));
        for (int k = 0; k < 3; k++) {
            double[] ra = Pigmentos.espectro(par[k][0]), rb = Pigmentos.espectro(par[k][1]);
            AporteE.Degradado fa = x -> new AporteE.ColorE(ra, 1, 1, 1.5), fb = x -> new AporteE.ColorE(rb, 1, 1, 1.5);
            var g = AporteE.gota(gota(k), fa, fa, fb, fb, k, Opciones.POR_DEFECTO);
            e.aporta(g);
            nKm.aporta(g.bounds(), (x, y, out) -> g.aporta(x, y, p -> {
                float[] c = new float[p.r().length];
                for (int i = 0; i < c.length; i++) c[i] = (float) p.r()[i];
                out.accept(new AporteN(c, (float) p.s() * (float) p.espesor(), p.cobertura(), p.altura()));
            }));
        }

        double[] rn = Pigmentos.espectro(0);
        AporteE.Degradado esc = x -> new AporteE.ColorE(rn, 1, 1, x >= ESCALON ? 20 : 0);
        var lineaE = AporteE.gota(contorno(), esc, esc, esc, esc, 10, Opciones.POR_DEFECTO);
        e.aporta(lineaE);
        nKm.aporta(lineaE.bounds(), (x, y, out) -> lineaE.aporta(x, y, p -> {
            float[] c = new float[p.r().length];
            for (int i = 0; i < c.length; i++) c[i] = (float) p.r()[i];
            out.accept(new AporteN(c, (float) p.s() * (float) p.espesor(), p.cobertura(), p.altura()));
        }));

        RejillaN nCmyk = new RejillaN(3, Modelo.Cmyk::new), nDuo = new RejillaN(3, () -> new Modelo.Duotono(AZUL, AMARILLO));
        float[][][] cmyk = { { { 1, .6f, 0, 0 }, { 1, .6f, 0, 0 } }, { { 0, .15f, 1, 0 }, { 0, .15f, 1, 0 } }, { { 0, .9f, .9f, 0 }, { 0, 0, 0, 1 } } };
        float[][][] duo = { { { 1, 0 }, { 1, 0 } }, { { 0, 1 }, { 0, 1 } }, { { 1, 0 }, { 0, 1 } } };
        for (int k = 0; k < 3; k++) {
            Rectangle b = gota(k).bounds().getBounds();
            nCmyk.aporta(b, tintas(gota(k), cmyk[k][0], cmyk[k][1], 0.8f, k));
            nDuo.aporta(b, tintas(gota(k), duo[k][0], duo[k][1], 0.8f, k));
        }

        Rectangle caja = contorno().bounds().getBounds();
        nCmyk.aporta(caja, borde(contorno(), new float[] { 0, 0, 0, 1 }));
        nDuo.aporta(caja, borde(contorno(), new float[] { 8, 8 }));          // no hay tinta negra: las dos, sobrecargadas

        RejillaN suma = new RejillaN(3, () -> new Modelo.Luz(false)), tapa = new RejillaN(3, () -> new Modelo.Luz(true));
        float[][] focos = { { 0.05f, 0.12f, 0.9f }, { 0.8f, 0.55f, 0 }, { 0.7f, 0.03f, 0.03f } };
        for (RejillaN luz : new RejillaN[] { suma, tapa }) {
            for (int k = 0; k < 3; k++) luz.aporta(gota(k).bounds().getBounds(), tintas(gota(k), focos[k], focos[k], 0.8f, k));
            luz.aporta(caja, borde(contorno(), new float[] { 0, 0, 0 }));
        }

        BufferedImage[] im = new BufferedImage[8];
        for (int i = 0; i < 8; i++) im[i] = lienzo(i < 6 ? FONDO : 0xFF16161C);
        f.prensa(im[0]); nRgb.prensa(im[1]); e.prensa(im[2]); nKm.prensa(im[3]); nCmyk.prensa(im[4]); nDuo.prensa(im[5]);
        suma.prensa(im[6]); tapa.prensa(im[7]);
        int[] r = diferencia(im[0], im[1]), k = diferencia(im[2], im[3]);
        System.out.printf("sRGB: %d px distintos, max %d%nKM:   %d px distintos, max %d%n", r[0], r[1], k[0], k[1]);

        String[] rot = { "RejillaF sRGB (N=3)", "RejillaN sRGB (N=3)", "RejillaE KM (N=" + AporteE.ESP.n + ")", "RejillaN KM (N=" + AporteE.ESP.n + ")",
                         "RejillaN CMYK (N=4)", "RejillaN duotono (N=2)",
                         "Luz que suma (N=3)", "Luz que suma y tapa (N=3)" };
        BufferedImage out = new BufferedImage(2 * W, 4 * (H + 24), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(FONDO)); g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        for (int i = 0; i < 8; i++) {
            int x = i % 2 * W, y = i / 2 * (H + 24);
            g.setColor(Color.DARK_GRAY); g.drawString(rot[i], x + 10, y + 18);
            g.drawImage(im[i], x, y + 24, null);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args.length > 0 ? args[0] : ".", "aporte_n.png"));
    }
}
