import color.Oklab;
import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import pintado.AporteE;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.Rejilla;
import pintado.RejillaE;

/**
 * L20261202_NocheDeViento_by_ChatGPT — experimento libre con la Rejilla espectral de 13 bandas.
 * Una barca pequeña bajo un sol bajo y un viento que curva el cielo y el reflejo.
 * Todo son Gotas: lavados, casco, vela, ondas y trazos secos.
 */
public class L20261202_NocheDeViento_by_ChatGPT {
    static final int W = 720, H = 560, PAPEL = 0xFFF5F1E8;
    static final int AZUL = 0x1A33CC, AMARILLO = 0xE6D91A, ROJO = 0xD91A1A;
    static final Map<Integer, double[]> ESPECTROS = new HashMap<>();
    static final Random R = new Random(260612);

    static double[] espectro(int rgb) {
        return ESPECTROS.computeIfAbsent(rgb, k -> AporteE.ESP.reflectancia(new double[] {
            Oklab.lin(((k >> 16) & 255) / 255.0),
            Oklab.lin(((k >> 8) & 255) / 255.0),
            Oklab.lin((k & 255) / 255.0)
        }));
    }

    static double[] ruido(int n, long seed) {
        Random r = new Random(seed); double[] a = new double[n + 3];
        for (int i = 0; i < a.length; i++) a[i] = r.nextDouble();
        return a;
    }

    static double suave(double[] a, double t) {
        int i = Math.max(0, Math.min(a.length - 2, (int) Math.floor(t)));
        double f = Math.max(0, Math.min(1, t - i)); f = f * f * (3 - 2 * f);
        return a[i] * (1 - f) + a[i + 1] * f;
    }

    static AporteE.Degradado radial(int pigmento, DoubleUnaryOperator espesor) {
        double[] r = espectro(pigmento);
        return x -> new AporteE.ColorE(r, 1, 1, Math.max(0, espesor.applyAsDouble(x)));
    }

    static AporteE.Degradado cerdas(int pigmento, DoubleUnaryOperator espesor, long seed) {
        double[] r = espectro(pigmento); double[] k = ruido(36, seed);
        return x -> {
            double fibra = 1 - x * (1 - suave(k, 30 * x)) * 0.88;
            return new AporteE.ColorE(r, 1, 1, Math.max(0, espesor.applyAsDouble(x) * fibra));
        };
    }

    static void pincel(RejillaE rejilla, Gota g, int p1, int p2,
                       DoubleUnaryOperator ley, boolean cerdas, long seed, double altura) {
        double[] a = espectro(p1), b = espectro(p2);
        AporteE.Degradado r1 = cerdas ? cerdas(p1, x -> ley.applyAsDouble(0) * (1 - .62 * x * x), seed) : radial(p1, x -> ley.applyAsDouble(0) * (1 - .62 * x * x));
        AporteE.Degradado r2 = cerdas ? cerdas(p2, x -> ley.applyAsDouble(1) * (1 - .62 * x * x), seed + 1) : radial(p2, x -> ley.applyAsDouble(1) * (1 - .62 * x * x));
        AporteE.Degradado espina = v -> new AporteE.ColorE(a, 1, 1, Math.max(0, ley.applyAsDouble(v)));
        rejilla.aporta(AporteE.gota(g, r1, r1, espina, r2, r2, altura, Opciones.POR_DEFECTO));
    }

    static DoubleUnaryOperator agota(double a, double b) {
        return v -> b + (a - b) * Math.pow(1 - v, 1.35);
    }

    static DoubleUnaryOperator oleaje(double base, double amp, double fase) {
        return v -> base + amp * (.5 + .5 * Math.sin(2 * Math.PI * (3 * v + fase)));
    }

    static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    static Gota curva(double x1, double y1, double r1, double x2, double y2, double r2,
                      double vx1, double vy1, double vx2, double vy2) {
        return Gota.curva(new Point2D.Double(x1, y1), r1, new Vec(vx1, vy1),
                          new Point2D.Double(x2, y2), r2, new Vec(vx2, vy2), Perfil.recto());
    }

    static void trazo(RejillaE rj, Gota g, int a, int b, double e0, double e1,
                      boolean cerdas, long seed, double z) {
        pincel(rj, g, a, b, agota(e0, e1), cerdas, seed, z);
    }

    public static void main(String[] args) throws Exception {
        AporteE.ignorarValidacionDeCentros(); // TODO: espina de solo espesor con espectro de relleno; que coincida con los centros
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);

        // Cielo: dos lavados largos, uno cálido y otro que vira hacia el ultramar.
        trazo(rj, curva(-80, 115, 105, 800, 170, 82, 230, -55, -210, -35), AMARILLO, ROJO, .12, .07, false, 1, .1);
        trazo(rj, curva(760, 205, 95, -40, 260, 74, -210, 45, 180, -35), ROJO, AZUL, .075, .035, false, 2, .2);
        trazo(rj, curva(-30, 285, 48, 750, 300, 58, 210, -25, -220, -20), AMARILLO, AZUL, .045, .025, false, 3, .3);

        // Sol bajo, con un borde rojizo y un centro amarillo transparente.
        pincel(rj, recta(485, 238, 49, 488, 241, 49), AMARILLO, AMARILLO, v -> .16, false, 0, .6);
        pincel(rj, recta(485, 238, 34, 488, 241, 34), AMARILLO, ROJO, v -> .24, false, 0, .7);

        // Mar: bandas anchas y quebradas, con reflejos que se interrumpen.
        trazo(rj, curva(-30, 350, 60, 760, 360, 48, 210, -20, -190, 18), AZUL, AMARILLO, .13, .11, true, 10, 1.0);
        trazo(rj, curva(760, 405, 55, -30, 420, 42, -220, 18, 210, -25), AMARILLO, AZUL, .11, .08, true, 11, 1.1);
        for (int i = 0; i < 13; i++) {
            double y = 330 + i * 16 + R.nextDouble() * 7;
            double x1 = 330 + R.nextDouble() * 210, x2 = x1 + 35 + R.nextDouble() * 150;
            double e = .035 + R.nextDouble() * .045;
            trazo(rj, curva(x1, y, 2 + R.nextDouble() * 3, x2, y + R.nextDouble() * 5 - 2, 1,
                    25, -5 - R.nextDouble() * 8, -25, 4),
                    R.nextDouble() < .65 ? AMARILLO : ROJO, AZUL, e, e * .35, R.nextBoolean(), 20 + i, 1.3 + i * .01);
        }

        // Viento: tres curvas largas que giran sobre la escena, como cintas de pintura seca.
        trazo(rj, curva(35, 205, 13, 410, 85, 2, 110, -120, -150, -80), AZUL, ROJO, .12, .015, true, 40, 2.0);
        trazo(rj, curva(80, 285, 8, 350, 135, 1, 180, -80, -110, -95), ROJO, AMARILLO, .085, .01, true, 41, 2.1);
        trazo(rj, curva(590, 110, 9, 690, 250, 1, -130, 25, -110, -65), AMARILLO, AZUL, .07, .008, true, 42, 2.2);

        // Barca: casco oscuro, borde cálido, mástil y dos velas desiguales.
        trazo(rj, curva(255, 393, 4, 493, 385, 3, 65, 24, -65, 22), ROJO, AZUL, .42, .25, true, 51, 4.0);
        trazo(rj, curva(260, 397, 12, 488, 392, 4, 45, 17, -45, 12), ROJO, AMARILLO, .22, .06, false, 52, 4.1);
        trazo(rj, recta(383, 389, 3.2, 378, 190, 1.8), AZUL, ROJO, .38, .08, true, 53, 4.2);
        // Vela mayor, curvada por el viento hacia la izquierda.
        trazo(rj, curva(374, 205, 2, 278, 356, 3, -95, 35, 45, -55), AMARILLO, ROJO, .28, .10, false, 54, 4.3);
        trazo(rj, curva(378, 215, 1.5, 350, 348, 2, -35, 60, -5, -55), ROJO, AMARILLO, .16, .035, true, 55, 4.4);
        // Vela pequeña, al otro lado.
        trazo(rj, curva(390, 240, 2, 455, 355, 2, 55, 25, -30, -55), AZUL, AMARILLO, .22, .07, false, 56, 4.5);
        trazo(rj, curva(391, 248, 1, 435, 348, 1, 35, 35, -20, -40), AMARILLO, ROJO, .10, .025, true, 57, 4.6);

        // Reflejo vertical del sol y la barca: trazos discontinuos que se ensanchan al acercarse.
        for (int i = 0; i < 9; i++) {
            double y = 405 + i * 13, x = 482 + (R.nextDouble() - .5) * (12 + i * 5);
            double len = 18 + R.nextDouble() * 48;
            trazo(rj, curva(x, y, 1.5 + i * .55, x + (R.nextDouble() - .5) * 12, y + 2, .8,
                    8, -2, -8, 1), i % 3 == 0 ? ROJO : AMARILLO, AZUL,
                    .10 + R.nextDouble() * .05, .025, i % 2 == 0, 70 + i, 5.0 + i * .01);
        }

        // Pequeñas crestas de espuma: pinceladas casi secas en primer plano.
        for (int i = 0; i < 48; i++) {
            double x = R.nextDouble() * W, y = 475 + R.nextDouble() * 70;
            double len = 12 + R.nextDouble() * 50;
            trazo(rj, curva(x, y, 1.2 + R.nextDouble() * 1.5, x + len, y - 2 + R.nextDouble() * 4, .45,
                    len * .35, -3, -len * .25, 2),
                    R.nextDouble() < .7 ? AMARILLO : ROJO, AZUL,
                    .04 + R.nextDouble() * .035, .006, true, 100 + i, 6.0 + i * .001);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), PAPEL);
        var st = rj.prensa(im);
        File out = new File(dir, "noche_de_viento_by_chatgpt.png");
        ImageIO.write(im, "png", out);
        System.out.printf("%s: %.1f s, profundidad máxima %d, máx. fragmentos por subfila %d%n",
                out.getName(), st.nanos() / 1e9, st.maxProfundidad(), RejillaE.MAXC);
    }
}