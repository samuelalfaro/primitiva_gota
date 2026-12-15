import color.Modelo;
import color.Oklab;
import espectral.AporteE;
import espectral.EspectralG;
import espectral.Pigmentos;
import espectral.RejillaE;
import pintado.Rejilla;
import geometria.coordenadas.Opciones;
import pintado.Pigmento;
import pintado.RejillaF;
import geometria.GeomGota;
import geometria.Perfil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/**
 * Estudio #86: degradado entre dos pigmentos según el espacio en que se mezcla (sRGB, Oklab, K/S de Kubelka-Munk).
 * Parte A: franjas de color (sin Rejilla). Parte B: tres gotas con un pigmento en cada extremo, mezcladas en Oklab y en K/S por
 * {@link Pigmento.Mezcla}, y compuestas en la RejillaF (la tercera, espectral, en la RejillaE). Pares: azul/amarillo, rojo/azul y rojo/amarillo con pigmentos
 * «de tubo» (reflectancias moderadas en los tres canales) y, como contraste, los primarios puros de RGB.
 */
public class MezclaKM {
    static final int FONDO = 0xFFF5F1E8;

    static final EspectralG BANDAS13 = new EspectralG(3), BANDAS38 = new EspectralG(1);

    static double[] lin(int rgb) { return new double[] { Oklab.lin(((rgb >> 16) & 255) / 255.0), Oklab.lin(((rgb >> 8) & 255) / 255.0), Oklab.lin((rgb & 255) / 255.0) }; }
    static int srgb(double[] l) { int v = 0; for (int i = 0; i < 3; i++) v = v << 8 | (int) Math.round(255 * Math.max(0, Math.min(1, Oklab.gam(l[i])))); return v; }

    /** t = 0 → a, t = 1 → b; modo 0 sRGB codificado, 1 Oklab, 2 K/S de 3 bandas, 3 K/S de 13 bandas, 4 K/S de 38 bandas. */
    static int mezcla(int a, int b, double t, int modo) {
        if (modo == 0) { int v = 0; for (int sh = 16; sh >= 0; sh -= 8) v |= (int) Math.round(((a >> sh) & 255) * (1 - t) + ((b >> sh) & 255) * t) << sh; return v; }
        double[] la = lin(a), lb = lin(b), o = new double[3];
        if (modo >= 3) return srgb((modo == 3 ? BANDAS13 : BANDAS38).mezcla(la, lb, 1 - t, t));
        if (modo == 1) { double[] x = Oklab.desdeSrgb(a), y = Oklab.desdeSrgb(b); Oklab.aLineal(x[0] + (y[0] - x[0]) * t, x[1] + (y[1] - x[1]) * t, x[2] + (y[2] - x[2]) * t, o); return srgb(o); }
        for (int i = 0; i < 3; i++) {
            double ra = Math.max(0.003, Math.min(0.997, la[i])), rb = Math.max(0.003, Math.min(0.997, lb[i]));
            double x = (1 - ra) * (1 - ra) / (2 * ra) * (1 - t) + (1 - rb) * (1 - rb) / (2 * rb) * t;
            o[i] = 1 + x - Math.sqrt(x * x + 2 * x);
        }
        return srgb(o);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        // de menos a más calidad: primarios RGB y pigmentos de la tabla, y en cada par, de la mezcla más simple a la más completa
        String[] par = { "Azul / Amarillo (primarios RGB)", "Azul / Amarillo (tabla actual)", "Amarillo / Rojo (primarios RGB)", "Amarillo / Rojo (tabla actual)",
                         "Rojo / Azul (primarios RGB)", "Rojo / Azul (tabla actual)" };
        int[][] pig = { { 0x0000FF, 0xFFFF00 }, { Pigmentos.AZUL, Pigmentos.AMARILLO }, { 0xFFFF00, 0xFF0000 }, { Pigmentos.AMARILLO, Pigmentos.ROJO },
                        { 0xFF0000, 0x0000FF }, { Pigmentos.ROJO, Pigmentos.AZUL } };
        String[] modo = { "RGB", "Oklab", "K/M 38 bandas", "K/M 13 bandas", "K/M 3 bandas" };
        int[] orden = { 0, 1, 4, 3, 2 };   // modo de mezcla() de cada fila: de más a menos bandas
        // Parte A: franjas
        BufferedImage fr = new BufferedImage(720, 6 * (5 * 34 + 24), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = fr.createGraphics();
        g.setColor(new Color(FONDO)); g.fillRect(0, 0, fr.getWidth(), fr.getHeight());
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        int y = 0;
        for (int p = 0; p < 6; p++) {
            g.setColor(Color.DARK_GRAY); g.drawString(par[p], 10, y + 16); y += 24;
            for (int m = 0; m < 5; m++) {
                for (int x = 0; x < 520; x++) { g.setColor(new Color(mezcla(pig[p][0], pig[p][1], x / 519.0, orden[m]))); g.fillRect(190 + x, y, 1, 28); }
                g.setColor(Color.DARK_GRAY); g.drawString(modo[m], 10, y + 19);
                y += 34;
            }
        }
        g.dispose();
        ImageIO.write(fr, "png", new File(dir, "mezcla_franjas.png"));
        // Parte B: tres gotas con pigmentos distintos en cada extremo, en Oklab y en K/S
        BufferedImage[] im = new BufferedImage[3];
        String[] suf = { "oklab", "km", "espectral" };
        for (int k = 0; k < 3; k++) {
            RejillaF rj = k < 2 ? new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, Modelo.OKLAB) : null;
            RejillaE re = k == 2 ? new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA) : null;
            for (int p = 0; p < 3; p++) {
                double yy = 110 + p * 140;
                GeomGota gota = GeomGota.lineal(new Point2D.Double(120, yy), 50, new Point2D.Double(600, yy), 50, Perfil.recto());
                if (k < 2) {
                    double[] a = Oklab.desdeSrgb(pig[2 * p + 1][0]), b = Oklab.desdeSrgb(pig[2 * p + 1][1]);
                    Pigmento.Degradado fa = x -> new Pigmento(a[0], a[1], a[2], 0.9), fb = x -> new Pigmento(b[0], b[1], b[2], 0.9);
                    rj.aporta(Pigmento.gota(gota, k == 0 ? Pigmento.Mezcla.OKLAB : Pigmento.Mezcla.KM, fa, fa, fb, fb, p));
                } else {
                    double[] ra = Pigmentos.espectro(pig[2 * p + 1][0]), rb = Pigmentos.espectro(pig[2 * p + 1][1]);
                    AporteE.Degradado fa = x -> new AporteE.ColorE(ra, 1, 1, 3), fb = x -> new AporteE.ColorE(rb, 1, 1, 3);
                    re.aporta(AporteE.gota(gota, fa, fa, fb, fb, p, Opciones.POR_DEFECTO));
                }
            }
            im[k] = new BufferedImage(720, 460, BufferedImage.TYPE_INT_ARGB);
            Arrays.fill(((DataBufferInt) im[k].getRaster().getDataBuffer()).getData(), FONDO);
            if (k < 2) rj.prensa(im[k]); else re.prensa(im[k]);
            ImageIO.write(im[k], "png", new File(dir, "mezcla_gotas_" + suf[k] + ".png"));
        }
        System.out.println("MezclaKM -> " + dir.getAbsolutePath());
    }
}
