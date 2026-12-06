import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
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

/**
 * TresPigmentosE_by_Claude — la misma escena que {@link TresPigmentos_by_Claude} (mismas pinceladas y semilla), pero con el espectro de
 * 13 bandas de extremo a extremo: el degradado de cada pincelada mezcla reflectancias en K/S y la {@link RejillaE} compone las
 * veladuras por capas de Kubelka-Munk banda a banda. Escribe tres_pigmentos_espectral_by_claude.png.
 */
public class TresPigmentosE_by_Claude {
    static final int W = 960, H = 680, FONDO = 0xFFF5F1E8;
    static final int AZUL = 0x1A33CC, AMARILLO = 0xE6D91A, ROJO = 0xD91A1A;
    static final DoubleUnaryOperator BORDE = x -> 0.25 + 0.75 * x * x * x;
    /** Espesor de la capa para opacidad 1 (la lámina anterior usaba «opacidad × XMAX» con XMAX = 0,6). */
    static final double ESP1 = 0.6;
    /** Parámetros de pigmento (solo con {@link #PARAM}): dispersión S y fuerza de tinte por color. */
    static boolean PARAM = false;
    static final Map<Integer, double[]> PIGMENTOS = Map.of(
        0x1A33CC, new double[] { 0.4, 1.6 },   // ultramar: transparente (S baja), tinte fuerte
        0xE6D91A, new double[] { 3.0, 0.8 },   // amarillo cadmio: opaco (S alta), tinte débil
        0xD91A1A, new double[] { 1.5, 1.0 });  // rojo: cubriente medio

    static final Map<Integer, double[]> ESPECTROS = new HashMap<>();

    /** Reflectancia de 13 bandas de un pigmento sRGB (siempre el mismo array por color). */
    static double[] espectro(int rgb) {
        return ESPECTROS.computeIfAbsent(rgb, k -> AporteE.ESP.reflectancia(new double[] { Oklab.lin(((k >> 16) & 255) / 255.0), Oklab.lin(((k >> 8) & 255) / 255.0), Oklab.lin((k & 255) / 255.0) }));
    }

    static double s(int rgb) { return PARAM && PIGMENTOS.containsKey(rgb) ? PIGMENTOS.get(rgb)[0] : 1; }
    static double tinte(int rgb) { return PARAM && PIGMENTOS.containsKey(rgb) ? PIGMENTOS.get(rgb)[1] : 1; }

    /** Acuarela: el croma no cambia y el espesor sube hacia el borde. */
    static AporteE.Degradado pig(int rgb, double a0) {
        double[] r = espectro(rgb); double s = s(rgb), t = tinte(rgb);
        return x -> { x = Math.max(0, Math.min(1, x)); return new AporteE.ColorE(r, s, t, Math.min(1, a0 * BORDE.applyAsDouble(x)) * ESP1); };
    }

    /** Lavado de espesor parejo. */
    static AporteE.Degradado plano(int rgb, double a0) {
        double[] r = espectro(rgb); double s = s(rgb), t = tinte(rgb);
        return x -> new AporteE.ColorE(r, s, t, a0 * ESP1);
    }

    static void trazo(RejillaE rj, Gota g, AporteE.Degradado a, AporteE.Degradado b, double altura) {
        rj.aporta(AporteE.gota(g, a, a, b, b, altura, Opciones.POR_DEFECTO));
    }

    static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    static Gota colina(double x1, double y1, double x2, double y2, double alto, double rm) {
        return Gota.curva(new Point2D.Double(x1, y1), 3, new Vec((x2 - x1) * 0.35, -alto), new Point2D.Double(x2, y2), 3, new Vec(-(x2 - x1) * 0.35, -alto), Perfil.radioMedio(rm));
    }

    static void pinta(File png) throws Exception {
        Random r = new Random(1201);
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);

        // cielo: azul arriba que baja a rojo, y rojo que baja a amarillo hacia el horizonte
        for (int i = 0; i < 5; i++) {
            double x = 100 + i * 190;
            trazo(rj, recta(x, 70, 100, x, 250, 100), plano(AZUL, 0.55), plano(ROJO, 0.5), 0.1 + i * 0.01);
            trazo(rj, recta(x, 210, 105, x, 335, 105), plano(ROJO, 0.5), plano(AMARILLO, 0.6), 0.3 + i * 0.01);
        }
        // sol bajo y su resplandor
        trazo(rj, recta(660, 310, 120, 660, 318, 120), plano(AMARILLO, 0.28), plano(AMARILLO, 0.28), 0.5);
        trazo(rj, recta(660, 316, 44, 660, 322, 44), pig(AMARILLO, 0.95), pig(ROJO, 0.9), 0.6);
        // colinas lejanas: de azul a rojo (violetas)
        trazo(rj, colina(50, 360, 560, 352, 70, 34), plano(AZUL, 0.62), plano(ROJO, 0.55), 1.0);
        trazo(rj, colina(420, 356, 910, 366, 55, 30), plano(ROJO, 0.55), plano(AZUL, 0.6), 1.1);
        // colinas medias: de azul a amarillo (verdes)
        trazo(rj, colina(50, 410, 520, 400, 45, 42), plano(AZUL, 0.8), plano(AMARILLO, 0.82), 2.0);
        trazo(rj, colina(380, 408, 910, 420, 40, 40), plano(AMARILLO, 0.82), plano(AZUL, 0.8), 2.2);
        // prado: tres bandas anchas con el verde cambiando de un lado al otro
        trazo(rj, recta(60, 480, 50, 900, 490, 50), plano(AZUL, 0.85), plano(AMARILLO, 0.9), 3.0);
        trazo(rj, recta(900, 555, 50, 60, 560, 50), plano(AZUL, 0.8), plano(AMARILLO, 0.9), 3.1);
        trazo(rj, recta(60, 625, 45, 900, 620, 45), plano(AMARILLO, 0.85), plano(AZUL, 0.85), 3.2);

        // río: curva en S del horizonte a primer plano; naranja del sol, violeta y azul
        Point2D.Double c1 = new Point2D.Double(560, 372), c2 = new Point2D.Double(300, 650);
        Vec v1 = new Vec(70, 95), v2 = new Vec(-90, -120);
        trazo(rj, Gota.curva(c1, 3, v1, c2, 40, v2, Perfil.radioMedio(17)), plano(ROJO, 0.75), plano(AZUL, 0.8), 3.6);
        double[][] eje = new double[41][3];
        for (int i = 0; i <= 40; i++) {
            double t = i / 40.0, u = 1 - t;
            double bx = u * u * u * c1.x + 3 * u * u * t * (c1.x + v1.x()) + 3 * u * t * t * (c2.x + v2.x()) + t * t * t * c2.x;
            double by = u * u * u * c1.y + 3 * u * u * t * (c1.y + v1.y()) + 3 * u * t * t * (c2.y + v2.y()) + t * t * t * c2.y;
            eje[i] = new double[] { bx, by, 3 + 35 * t };
        }
        // árboles sobre las colinas medias: tronco de rojo a azul (pardo oscuro) y copa de amarillo a azul
        double[][] arboles = { { 150, 418, 1.0 }, { 235, 404, 0.8 }, { 760, 410, 0.9 }, { 850, 432, 1.2 }, { 90, 440, 1.1 } };
        for (double[] a : arboles) {
            double x = a[0], y = a[1], s = a[2];
            trazo(rj, recta(x, y, 4 * s, x, y - 48 * s, 2.5 * s), plano(ROJO, 0.9), plano(AZUL, 0.9), 5.0);
            for (int k = 0; k < 3; k++) {
                double dx = (k - 1) * 22 * s + (r.nextDouble() - 0.5) * 8;
                trazo(rj, recta(x + dx, y - 85 * s - 4 * k, 24 * s, x + dx * 0.8, y - 52 * s, 24 * s), pig(AMARILLO, 0.88), pig(AZUL, 0.85), 5.1 + k * 0.05);
            }
        }
        // hierba: una gota por brizna, de azul en la base a amarillo en la punta (o a rojo, en las secas)
        for (int i = 0; i < 1100; i++) {
            double x = 50 + r.nextDouble() * 860, y = 470 + r.nextDouble() * 190, s = 0.6 + (y - 470) / 190 * 1.0;
            boolean cerca = false;
            for (double[] e : eje) if (Math.hypot(e[0] - x, e[1] - y) < e[2] + 5) { cerca = true; break; }
            if (cerca) continue;
            double largo = (22 + 30 * r.nextDouble()) * s, inc = (r.nextDouble() - 0.5) * 18 * s;
            int punta = r.nextDouble() < 0.18 ? ROJO : AMARILLO, base = r.nextDouble() < 0.7 ? AZUL : ROJO;
            if (punta == ROJO) base = AZUL;
            Gota brizna = Gota.curva(new Point2D.Double(x, y), 1.8 * s, new Vec(0, -largo * 0.4), new Point2D.Double(x + inc, y - largo), 0.5 * s, new Vec(-inc * 0.5, largo * 0.3), Perfil.recto());
            trazo(rj, brizna, plano(base, 0.8), plano(punta, 0.8), 6 + r.nextDouble() * 0.4);
        }
        // flores: motas de rojo a amarillo
        for (int i = 0; i < 70; i++) {
            double x = 60 + r.nextDouble() * 840, y = 500 + r.nextDouble() * 150, s = 0.7 + (y - 500) / 150;
            boolean cerca = false;
            for (double[] e : eje) if (Math.hypot(e[0] - x, e[1] - y) < e[2] + 8) { cerca = true; break; }
            if (cerca) continue;
            trazo(rj, recta(x, y, 3.2 * s, x + 1.5, y - 5 * s, 2.6 * s), pig(ROJO, 0.95), pig(AMARILLO, 0.9), 7);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", png);
        System.out.printf("%s (parámetros: %b): %.1f s, profundidad máxima %d, máx. fragmentos por subfila %d%n", png.getName(), PARAM, st.nanos() / 1e9, st.maxProfundidad(), RejillaE.MAXC);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        PARAM = false;
        pinta(new File(dir, "tres_pigmentos_espectral_by_claude.png"));
        PARAM = true;
        pinta(new File(dir, "tres_pigmentos_parametros_by_claude.png"));
    }
}
