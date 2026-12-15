import color.Relleno;
import geometria.GeomGota;
import geometria.Perfil;
import pintado.Exporta;
import pintado.Plotter;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Random;

/**
 * Un zorro duerme bajo una luna creciente, arropado por un bosque de invierno.
 * Incluso el cielo empieza como una sola gota enorme, recortada por los bordes del papel.
 */
public class L20261213_ZorroDeLuna_by_Copilot {
    static final int W = 900, H = 1000;
    static final int NOCHE = 0xFF0B1929, NIEVE = 0xFFD8E5DC;
    static final int NARANJA = 0xFFD76A3F, LUZ = 0xFFFFC779;
    static final int SOMBRA = 0xFF713B3D, NEGRO = 0xFF172335;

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

    static void disco(Plotter p, double x, double y, double r, int color) {
        recta(p, x - .1, y, r, x + .1, y, r, color);
    }

    static void arbol(Plotter p, double x, double base, double escala, int color) {
        recta(p, x, base, 5 * escala, x, base - 190 * escala, .7 * escala, color);
        for (int i = 0; i < 5; i++) {
            double y = base - (40 + i * 31) * escala;
            double ancho = (44 - i * 5) * escala;
            recta(p, x, y - 45 * escala, 1.2 * escala,
                    x - ancho, y + 15 * escala, 7 * escala, color);
            recta(p, x, y - 45 * escala, 1.2 * escala,
                    x + ancho, y + 15 * escala, 7 * escala, color);
        }
    }

    static void estrella(Plotter p, double x, double y, double r, int color) {
        disco(p, x, y, r, color);
        if (r > 2.0) {
            recta(p, x - 3 * r, y, .45, x + 3 * r, y, .45, color);
            recta(p, x, y - 3 * r, .45, x, y + 3 * r, .45, color);
        }
    }

    static void zorro(Plotter p) {
        // Cola enrollada tras el cuerpo.
        curva(p, 560, 742, 30, 75, 96, 296, 800, 14, 38, -92, SOMBRA);
        curva(p, 560, 740, 24, 72, 92, 306, 798, 10, 34, -88, NARANJA);
        curva(p, 350, 797, 13, -35, -72, 445, 770, 22, -52, 48, NIEVE);

        // Lomo, pecho y patas: volúmenes de trazos anchos.
        curva(p, 442, 764, 72, 75, 10, 552, 684, 53, -50, 80, SOMBRA);
        curva(p, 442, 758, 64, 70, 5, 550, 682, 46, -46, 74, NARANJA);
        curva(p, 425, 672, 26, -8, 60, 464, 784, 29, -5, -55, NIEVE);
        curva(p, 490, 780, 20, -14, 25, 432, 818, 13, 30, -10, SOMBRA);
        curva(p, 520, 777, 18, 30, 35, 577, 802, 12, -16, -24, SOMBRA);
        curva(p, 491, 780, 15, -12, 24, 432, 815, 9, 24, -10, NARANJA);
        curva(p, 522, 777, 13, 28, 29, 576, 800, 8, -14, -20, NARANJA);

        // Cabeza, hocico y orejas.
        disco(p, 366, 570, 57, SOMBRA);
        disco(p, 366, 566, 51, NARANJA);
        curva(p, 336, 538, 24, -4, -42, 314, 454, 1, 16, 29, SOMBRA);
        curva(p, 394, 536, 23, 18, -38, 431, 460, 1, -22, 27, SOMBRA);
        curva(p, 338, 533, 18, -4, -35, 317, 462, .5, 14, 24, NARANJA);
        curva(p, 394, 532, 17, 15, -32, 425, 467, .5, -18, 23, NARANJA);
        curva(p, 335, 505, 11, -1, -21, 322, 478, 1, 9, 14, 0xFFE6A27D);
        curva(p, 397, 505, 10, 8, -20, 417, 481, 1, -12, 14, 0xFFE6A27D);
        curva(p, 345, 598, 23, -35, 3, 273, 588, 2, 28, 12, NIEVE);
        disco(p, 270, 588, 5, NEGRO);
        curva(p, 333, 565, 2.3, 3, 7, 353, 569, 1.5, -4, -6, NEGRO);
        curva(p, 328, 581, 2, -8, 5, 346, 582, 1.5, 4, -3, 0xFFFFD79A);
        curva(p, 297, 590, .8, -4, -3, 319, 599, .7, 3, 2, 0xFFE6A27D);
        curva(p, 296, 585, .8, -4, -1, 320, 591, .7, 3, 1, 0xFFE6A27D);
    }

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Plotter p = Plotter.raster(im);
        Random rnd = new Random(20261213);

        // Una cápsula que cubre todo el lienzo: el cielo es una forma más.
        recta(p, 450, -570, 1_300, 450, 1_570, 1_300, NOCHE);

        for (int i = 0; i < 155; i++) {
            double x = rnd.nextDouble() * W, y = rnd.nextDouble() * 680;
            double r = .55 + rnd.nextDouble() * (i % 23 == 0 ? 2.1 : .9);
            estrella(p, x, y, r, i % 4 == 0 ? 0xFF9BC8D1 : 0xFFFFE2B0);
        }

        // Halo y luna creciente.
        disco(p, 670, 255, 190, 0x183E9AB1);
        disco(p, 670, 255, 148, 0x2A8CC1C0);
        disco(p, 670, 255, 115, 0xFFFFE6B2);
        disco(p, 724, 232, 105, NOCHE);

        // Pinos de distintos planos.
        for (int i = 0; i < 8; i++) {
            double x = 35 + i * 119;
            double escala = .62 + .18 * ((i * 7) % 4);
            arbol(p, x, 800 + (i % 3) * 28, escala, 0xFF10293A);
        }
        for (int i = 0; i < 7; i++) {
            double x = 82 + i * 128;
            arbol(p, x, 880 + (i % 2) * 18, .46, 0xFF183548);
        }

        // Colinas nevadas y huellas curvas en primer plano.
        curva(p, -40, 848, 26, 210, -75, 430, 920, 30, 150, -95, 0xFF233F50);
        curva(p, 410, 920, 29, 160, -100, 940, 855, 25, -190, -65, 0xFF29485A);
        curva(p, -20, 897, 15, 170, -45, 420, 963, 22, 150, -45, 0xFFB5D1D1);
        curva(p, 420, 962, 20, 150, -45, 940, 900, 16, -180, -48, 0xFFB5D1D1);
        for (int i = 0; i < 32; i++) {
            double x = rnd.nextDouble() * W, y = 846 + rnd.nextDouble() * 140;
            recta(p, x, y, .7, x + 8 + rnd.nextDouble() * 22, y - 1, .3, 0xFF86ADB4);
        }

        // Una luz tibia recorta al zorro del bosque frío.
        zorro(p);
        estrella(p, 506, 468, 2.3, LUZ);
        curva(p, 570, 834, 1.2, 30, -15, 680, 835, .4, -26, 3, 0xFFB5D1D1);
        curva(p, 600, 858, .9, 26, -12, 703, 860, .3, -20, 3, 0xFF86ADB4);

        return im;
    }

    public static void main(String[] args) throws Exception {
        Path salida = Exporta.imagen(L20261213_ZorroDeLuna_by_Copilot.class, dibuja(), args);
        System.out.println(salida);
    }
}
