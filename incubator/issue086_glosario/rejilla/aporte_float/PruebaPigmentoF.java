import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: el pigmento de PruebaPigmento (croma PIGMENTO + alfa que SUBE) con el prototipo de Aporte en float.
 * Comprueba (1) que con el modelo sRGB sale casi igual que la versión de enteros (diferencia = cuantización y recorte de gamut),
 * (2) qué cambia el modelo de composición (sRGB / lineal / Oklab) y (3) la opacidad como canal propio con otra curva.
 * Uso: {@code PruebaPigmentoF <dir> [pigmento_4.png de PruebaPigmento]}.
 */
public class PruebaPigmentoF {
    static final int W = 640, H = 640, FONDO = 0xFFF4F1EA, N = 16;

    /** Pigmento: croma(x) y opacidad(x) independientes; L y tono fijos. */
    static Aporte.Degradado pigmento(double[] ok, double a0, DoubleUnaryOperator croma, DoubleUnaryOperator opac) {
        return x -> { x = Math.max(0, Math.min(1, x)); double k = croma.applyAsDouble(x);
            return new Aporte.Color(ok[0], ok[1] * k, ok[2] * k, Math.max(0, Math.min(1, a0 * opac.applyAsDouble(x)))); };
    }

    static BufferedImage pinta(RejillaF.Modelo modelo, DoubleUnaryOperator croma, DoubleUnaryOperator opac) {
        Random r = new Random(86);
        RejillaF rj = new RejillaF(3, 32, Rejilla.Cobertura.ESTRECHADA, modelo);
        Opciones op = Opciones.POR_DEFECTO;
        for (int i = 0; i < N; i++) {
            double alt = i * 1.3 + r.nextDouble() * 0.5;     // mismo orden de sorteo que PruebaPigmento
            double x = 90 + r.nextDouble() * (W - 180), y = 90 + r.nextDouble() * (H - 180), ang = r.nextDouble() * Math.PI, d = 30 + r.nextDouble() * 120;
            double r1 = 20 + r.nextDouble() * 40, r2 = 15 + r.nextDouble() * 40;
            int rgb = Color.HSBtoRGB((float) r.nextDouble(), (float) (0.55 + 0.4 * r.nextDouble()), (float) (0.7 + 0.3 * r.nextDouble())) & 0xFFFFFF;
            double a0 = 0.45 + 0.30 * r.nextDouble();
            Aporte.Degradado f = pigmento(Oklab.desdeSrgb(rgb), a0, croma, opac);
            Gota g = Gota.lineal(new Point2D.Double(x, y), r1, new Point2D.Double(x + d * Math.cos(ang), y + d * Math.sin(ang)), r2, Perfil.recto());
            rj.aporta(Aporte.gota(g, f, f, f, f, alt, op));
        }
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        rj.prensa(im);
        return im;
    }

    static String dif(BufferedImage a, BufferedImage b) {
        long n = 0, suma = 0; int max = 0;
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
            int p = a.getRGB(i, j), q = b.getRGB(i, j);
            if (p == q) continue;
            n++;
            for (int s : new int[] { 16, 8, 0 }) { int d = Math.abs(((p >> s) & 255) - ((q >> s) & 255)); max = Math.max(max, d); suma += d; }
        }
        return String.format("%d px distintos (%.1f%%), canal hasta %d, media %.2f sobre los distintos", n, 100.0 * n / (W * H), max, n == 0 ? 0 : suma / (3.0 * n));
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        DoubleUnaryOperator cPig = x -> 0.35 + 0.65 * x * x, oSube = x -> 0.55 + 0.45 * x * x, oBorde = x -> 0.25 + 0.75 * x * x * x;
        BufferedImage[] im = {
            args.length > 1 ? ImageIO.read(new File(args[1])) : null,
            pinta(RejillaF.Modelo.SRGB, cPig, oSube), pinta(RejillaF.Modelo.LINEAL, cPig, oSube), pinta(RejillaF.Modelo.OKLAB, cPig, oSube),
            pinta(RejillaF.Modelo.SRGB, cPig, oBorde), pinta(RejillaF.Modelo.OKLAB, cPig, oBorde) };
        String[] nom = { "enteros (PruebaPigmento): sRGB", "float, modelo sRGB", "float, modelo LINEAL", "float, modelo OKLAB",
                         "float sRGB, opacidad x^3 (borde)", "float OKLAB, opacidad x^3 (borde)" };
        if (im[0] != null) System.out.println("enteros vs float sRGB: " + dif(im[0], im[1]));
        System.out.println("float sRGB vs LINEAL: " + dif(im[1], im[2]));
        System.out.println("float sRGB vs OKLAB:  " + dif(im[1], im[3]));
        System.out.println("opacidad x^3, sRGB vs OKLAB: " + dif(im[4], im[5]));
        for (int i = 1; i < 6; i++) ImageIO.write(im[i], "png", new File(dir, "pigmentoF_" + i + ".png"));
        int w = 420, h = 442;
        BufferedImage m = new BufferedImage(3 * w, 2 * h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = m.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, m.getWidth(), m.getHeight());
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for (int i = 0; i < 6; i++) {
            if (im[i] == null) continue;
            int cx = (i % 3) * w, cy = (i / 3) * h;
            g.drawImage(im[i], cx, cy + 22, 420, 420, null);
            g.setColor(Color.DARK_GRAY); g.drawString(nom[i], cx + 8, cy + 15);
        }
        g.dispose();
        ImageIO.write(m, "png", new File(dir, "pigmentoF_comparacion.png"));
    }
}
