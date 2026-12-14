import color.Mezcla;
import color.Colores;
import color.Relleno;
import forma.Gota;
import forma.Perfil;
import geometria.composicion.Grafo;
import pintado.Exporta;
import pintado.Plotter;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Random;

/**
 * L20261214_Relevo_by_Vibe — dos manos pasan el testigo, homenaje al experimento del RELEVO.md de la issue #86:
 * Claude y Copilot compartiendo rama por turnos, un mutex en markdown. El cuadro es el instante del cambio de turno:
 * dos brazos que llegan de lados opuestos (azul profundo y brasa, los dos turnos), y entre ambos, el testigo.
 *
 * <p>El testigo es una {@code Gota.lineal} con d menor que r1 + r2: el caso rígido de la primitiva, cuando la
 * curva se descarta y la forma es la silueta de cuatro arcos sobre la recta de los centros. Un relevo, como la
 * gota en su límite: el gesto se endereza y solo queda pasarla limpia. El halo en el punto de encuentro es el
 * turno encendido; las motas que suben, los turnos ya dados. Semilla fija; escribe su PNG (con {@code Exporta}).
 */
public class L20261214_Relevo_by_Vibe {
    static final int W = 840, H = 600, FONDO = 0xFFF6F2EA;
    static final Mezcla RGB = Mezcla.RGB;

    static final int AZUL = 0xFF2C4A6E, AZUL_CLARO = 0xFF5B7FA6;      // el turno azul (Claude)
    static final int BRASA = 0xFFB4552E, BRASA_CLARA = 0xFFE08A5A;    // el turno brasa (Copilot)
    static final int PIEL = 0xFFE5B98C, PIEL_SOMBRA = 0xFFC08A5E, PIEL_CLARA = 0xFFF2D3AC;
    static final int ORO = 0xFFC9A227, ORO_CLARO = 0xFFF2DE7E, ORO_OSCURO = 0xFF8A6D1D;
    static final int CINTA = 0xFFB33939;

    static int alfa(int c, int a) { return (c & 0xFFFFFF) | a << 24; }

    /** Lavado suave: un disco enorme con el color denso en el centro y desvanecido en el borde. */
    static void lavado(BufferedImage im, double x, double y, double r, int color, int alfaCentro) {
        Point2D.Double a = new Point2D.Double(x, y), b = new Point2D.Double(x + 0.5, y);
        Plotter.raster(im).plot(Gota.lineal(a, r, b, r, Perfil.recto()),
                Colores.cuatroColores(alfa(color, alfaCentro), alfa(color, alfaCentro), alfa(color, 0), alfa(color, 0), RGB));
    }

    /** Un brazo: cadena de tres nodos que se afinan, con lados para el sombreado cilíndrico y tiradores suaves. */
    static Grafo brazo(double x0, double y0, double x1, double y1, double x2, double y2,
                       double r0, double r1, double r2, int oscuro, int claro, int medio, double curva) {
        Grafo c = new Grafo();
        var hombro = c.nodo(x0, y0, r0).centro(medio).lados(oscuro, claro);
        var antebrazo = c.nodo(x1, y1, r1).centro(medio).lados(oscuro, claro).ajusteLateral(0.35);
        var muneca = c.nodo(x2, y2, r2).centro(claro).lados(oscuro, claro).ajusteLateral(0.35);
        double d0 = Math.hypot(x1 - x0, y1 - y0) / 3, d1 = Math.hypot(x2 - x1, y2 - y1) / 3;
        double ux0 = (x1 - x0) / (3 * d0) * d0 * curva, uy0 = -(x1 - x0) / (3 * d0) * d0 * curva;
        c.arista(hombro, antebrazo).tiradores(new Gota.Vec(-uy0, ux0), new Gota.Vec(-uy0, ux0));
        c.arista(antebrazo, muneca).tiradores(new Gota.Vec(uy0, -ux0), new Gota.Vec(uy0, -ux0));
        return c;
    }

    /** La mano: un nodo con sectores alternos (los dedos, sugeridos) y un centro claro (la palma). */
    static Grafo mano(double x, double y, double r, int giro) {
        Grafo c = new Grafo();
        int[] tono = { PIEL_SOMBRA, PIEL, PIEL_CLARA, PIEL, PIEL_SOMBRA };
        var palma = c.nodo(x, y, r);
        if (giro == 0) palma.centro(PIEL_CLARA).sectores(tono[0], tono[1], tono[2], tono[3], tono[4]);
        else palma.centro(PIEL).sectores(tono[2], tono[1], tono[0], tono[4], tono[3]);
        return c;
    }

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        java.util.Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);

        // los dos turnos, como lavados que se encuentran en el centro
        lavado(im, 150, 330, 430, AZUL, 0x26);
        lavado(im, 690, 330, 430, BRASA, 0x26);

        // el halo del punto de encuentro: el turno encendido
        lavado(im, 420, 306, 130, ORO_CLARO, 0x4A);

        // los brazos: azul desde la izquierda, brasa desde la derecha
        Plotter.raster(im).plot(brazo(58, 470, 250, 392, 366, 336, 54, 40, 29,
                AZUL, AZUL_CLARO, 0xFF3D5C82, 0.16));
        Plotter.raster(im).plot(brazo(782, 470, 590, 392, 474, 336, 54, 40, 29,
                BRASA, BRASA_CLARA, 0xFFC96A40, 0.16));

        // las manos, cada una llegando a su mitad del testigo
        Plotter.raster(im).plot(mano(392, 316, 34, 0));
        Plotter.raster(im).plot(mano(448, 316, 34, 1));

        // el testigo: la gota rígida (d < r1 + r2), cuatro arcos sobre la recta de los centros
        Point2D.Double a = new Point2D.Double(402, 296), b = new Point2D.Double(438, 296);
        Plotter.raster(im).plot(Gota.lineal(a, 13, b, 13, Perfil.recto()),
                Colores.cuatroColores(ORO_CLARO, ORO_CLARO, ORO_OSCURO, ORO_OSCURO, RGB));
        // la cinta del testigo, cruzada en su centro
        Plotter.raster(im).plot(Gota.lineal(new Point2D.Double(414, 284), 4, new Point2D.Double(426, 308), 4, Perfil.recto()),
                Relleno.solido(CINTA));
        Plotter.raster(im).plot(Gota.lineal(new Point2D.Double(426, 284), 4, new Point2D.Double(414, 308), 4, Perfil.recto()),
                Relleno.solido(CINTA));

        // los turnos ya dados, subiendo como motas de luz (semilla fija)
        Random r = new Random(141214);
        for (int i = 0; i < 9; i++) {
            double x = 200 + r.nextDouble() * 440, y = 120 + r.nextDouble() * 120, rad = 2.5 + r.nextDouble() * 3.5;
            int alfa = 0x38 + r.nextInt(0x30);
            Plotter.raster(im).plot(Gota.lineal(new Point2D.Double(x, y), rad,
                            new Point2D.Double(x + 0.5, y), rad, Perfil.recto()),
                    Colores.cuatroColores(alfa(ORO_CLARO, alfa), alfa(ORO_CLARO, alfa), alfa(ORO_CLARO, 0), alfa(ORO_CLARO, 0), RGB));
        }
        return im;
    }

    public static void main(String[] args) throws Exception {
        long t0 = System.nanoTime();
        BufferedImage im = dibuja();
        java.nio.file.Path png = Exporta.imagen(L20261214_Relevo_by_Vibe.class, im, args);
        System.out.printf("%s — render: %.1f s%n", png, (System.nanoTime() - t0) / 1e9);
    }
}
