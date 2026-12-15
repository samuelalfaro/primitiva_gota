import color.Relleno;
import geometria.GeomGota;
import geometria.Perfil;
import pintado.Exporta;
import pintado.Plotter;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.file.Path;
import java.util.Random;

/**
 * Un reloj de arena contiene dos cielos: arriba, una espiral dorada; abajo, una noche azul
 * que empieza a florecer. Los granos que caen de uno a otro se vuelven estrellas.
 * La escena se construye con Gotas y la API publica de pintado; semilla fija para repetirla.
 */
public class L20261213_RelojDeCielos_by_Copilot {
    static final int W = 800, H = 960;
    static final int ORO = 0xFFFFC875, CREMA = 0xFFFFE6B0;
    static final int AZUL = 0xFF4AB9D0, TURQUESA = 0xFF83E4D0;
    static final int VIOLETA = 0xFF8F76D8;

    static int mezcla(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    static int cielo(double x, double y) {
        double t = y / H;
        int c = t < .52 ? mezcla(0xFF101A3A, 0xFF291B43, t / .52)
                        : mezcla(0xFF291B43, 0xFF101B32, (t - .52) / .48);
        double arriba = Math.hypot((x - 400) / 1.15, y - 300);
        double abajo = Math.hypot((x - 400) / 1.1, y - 700);
        c = mezcla(c, 0xFF70412E, .30 * Math.exp(-arriba / 210));
        c = mezcla(c, 0xFF14505A, .38 * Math.exp(-abajo / 220));
        return c;
    }

    static void curva(Plotter p, double x1, double y1, double r1,
                      double vx1, double vy1, double x2, double y2, double r2,
                      double vx2, double vy2, int color) {
        GeomGota g = GeomGota.curva(new Point2D.Double(x1, y1), r1, new GeomGota.Vec(vx1, vy1),
                new Point2D.Double(x2, y2), r2, new GeomGota.Vec(vx2, vy2), Perfil.recto());
        p.plot(g, Relleno.solido(color));
    }

    static void recta(Plotter p, double x1, double y1, double r1,
                      double x2, double y2, double r2, int color) {
        p.plot(GeomGota.lineal(new Point2D.Double(x1, y1), r1,
                new Point2D.Double(x2, y2), r2, Perfil.recto()), Relleno.solido(color));
    }

    static void punto(Plotter p, double x, double y, double r, int color) {
        recta(p, x - .12, y, r, x + .12, y, r, color);
    }

    static void resplandor(Plotter p, double x, double y, double r, int color, int alfa) {
        punto(p, x, y, r, (alfa << 24) | (color & 0xFFFFFF));
    }

    static void marco(Plotter p, int color, double ancho) {
        double r = ancho / 2;
        curva(p, 235, 155, r, 92, 12, 400, 490, r, -62, -42, color);
        curva(p, 400, 490, r, -62, 42, 235, 820, r, 92, -12, color);
        curva(p, 565, 155, r, -92, 12, 400, 490, r, 62, -42, color);
        curva(p, 400, 490, r, 62, 42, 565, 820, r, -92, -12, color);
        curva(p, 235, 155, r, 85, 24, 565, 155, r, -85, 24, color);
        curva(p, 235, 820, r, 85, -24, 565, 820, r, -85, -24, color);
    }

    static void estrella(Plotter p, double x, double y, double r, int color) {
        punto(p, x, y, r, color);
        if (r > 1.8) {
            recta(p, x - r * 2.7, y, .45, x + r * 2.7, y, .45, color);
            recta(p, x, y - r * 2.7, .45, x, y + r * 2.7, .45, color);
        }
    }

    static void espiral(Plotter p, double cx, double cy, double escala, int color, long semilla) {
        Random rnd = new Random(semilla);
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5;
            double x1 = cx + Math.cos(a) * 112 * escala;
            double y1 = cy + Math.sin(a) * 66 * escala;
            double x2 = cx + Math.cos(a + 2.2) * 88 * escala;
            double y2 = cy + Math.sin(a + 2.2) * 54 * escala;
            double sign = i % 2 == 0 ? 1 : -1;
            curva(p, x1, y1, 2.8, sign * 75 * escala, -56 * escala,
                    x2, y2, .7, -sign * 66 * escala, 58 * escala, color);
        }
        for (int i = 0; i < 46; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(rnd.nextDouble());
            double x = cx + Math.cos(a) * 112 * escala * d;
            double y = cy + Math.sin(a) * 66 * escala * d;
            double r = .6 + rnd.nextDouble() * (d < .32 ? 1.8 : 1.05);
            int c = rnd.nextDouble() < .72 ? color : CREMA;
            estrella(p, x, y, r, c);
        }
    }

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        int[] pixeles = ((DataBufferInt) im.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++) pixeles[y * W + x] = cielo(x, y);
        Plotter p = Plotter.raster(im);
        Random rnd = new Random(20261213);

        for (int i = 0; i < 230; i++) {
            double x = rnd.nextDouble() * W, y = rnd.nextDouble() * H;
            double r = .45 + rnd.nextDouble() * (i % 19 == 0 ? 2.1 : 1.0);
            int c = i % 3 == 0 ? 0xFFB7DCEB : 0xFFFFDDA0;
            estrella(p, x, y, r, c);
        }

        resplandor(p, 400, 290, 92, ORO, 18);
        resplandor(p, 400, 290, 48, ORO, 26);
        espiral(p, 400, 290, 1, ORO, 81);
        punto(p, 400, 290, 18, CREMA);
        punto(p, 400, 290, 8, 0xFFFFFFFF);

        resplandor(p, 400, 700, 105, AZUL, 20);
        resplandor(p, 400, 700, 54, TURQUESA, 24);
        espiral(p, 400, 700, .92, AZUL, 144);
        punto(p, 400, 700, 14, TURQUESA);
        punto(p, 400, 700, 5, 0xFFFFFFFF);

        // El reloj: primero un halo de vidrio y luego su filo casi transparente.
        marco(p, 0x443BD6DE, 12);
        marco(p, 0xAA9AE7E8, 2.4);
        marco(p, 0xFFFFE9B8, 1.0);

        // La corriente estrecha conecta ambos cielos: cada grano cae como una pequeña gota.
        curva(p, 400, 452, 3.2, 4, 22, 400, 545, .5, -4, -22, ORO);
        for (int i = 0; i < 88; i++) {
            double t = rnd.nextDouble();
            double y = 470 + t * 155;
            double ancho = 2 + 11 * Math.abs(t - .5);
            double x = 400 + (rnd.nextDouble() - .5) * ancho;
            double r = .7 + rnd.nextDouble() * (1.7 * (1 - Math.abs(t - .5)));
            punto(p, x, y, r, rnd.nextDouble() < .72 ? CREMA : ORO);
        }

        // Abajo, los granos forman una pequeña duna antes de convertirse en constelación.
        for (int i = 0; i < 64; i++) {
            double x = 320 + rnd.nextDouble() * 160;
            double base = 788 + 24 * Math.pow(Math.abs(x - 400) / 80, 1.7);
            double y = base + rnd.nextDouble() * 34;
            punto(p, x, y, .8 + rnd.nextDouble() * 1.6,
                    rnd.nextDouble() < .65 ? ORO : 0xFFFFE6B0);
        }
        for (int i = 0; i < 7; i++) {
            double x = 348 + i * 17;
            curva(p, 400, 635, .7, (x - 400) * .14, 30, x, 764, .35,
                    (x - 400) * .06, -24, i % 2 == 0 ? TURQUESA : VIOLETA);
            estrella(p, x, 758 - Math.abs(x - 400) * .12, 1.2 + (i % 3) * .35,
                    i % 2 == 0 ? CREMA : TURQUESA);
        }

        System.out.println("La arena recuerda el cielo que acaba de dejar.");
        return im;
    }

    public static void main(String[] args) throws Exception {
        Path salida = Exporta.imagen(L20261213_RelojDeCielos_by_Copilot.class, dibuja(), args);
        System.out.println(salida);
    }
}
