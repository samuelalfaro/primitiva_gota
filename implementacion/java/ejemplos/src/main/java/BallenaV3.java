// FIXME COPIA DUPLICADA: la lámina vive en arte como L20261108_BallenaV3_by_Grok; borrar esta copia más adelante.
import pintable.composicion.Grafo;
import pintado.Plotter;
import color.Mezcla;
import color.Colores;
import geometria.Perfil;
import geometria.GeomGota;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Ballena – Versión 3 (composicional)
 * Un solo Grafo para cuerpo + flukes + aletas.
 * Nodos compartidos (cola grado 3, centro y anterior grado 3).
 * Continuidad real de color y tangentes en las uniones.
 */
public class BallenaV3 {
    static final int W = 1000, H = 640;
    static final int FONDO = 0xFFB8E0F0;

    static final int C_CUERPO  = 0xFF7EB6D9;
    static final int C_VIENTRE = 0xFFE8F4FC;
    static final int C_SOMBRA  = 0xFF3A7CA5;
    static final int C_PUNTA   = 0xFF5A9BC4;
    static final int C_OJO     = 0xFF1A3A5C;

    public static void main(String[] args) throws Exception {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        int[] pix = ((DataBufferInt) im.getRaster().getDataBuffer()).getData();
        java.util.Arrays.fill(pix, FONDO);

        long t0 = System.nanoTime();

        Grafo ballena = new Grafo().suavizado(2.8);

        // Cola (grado 3) → 3 sectores
        var cola = ballena.nodo(215, 360, 36)
                .centro(C_CUERPO).sectores(C_SOMBRA, C_SOMBRA, C_SOMBRA);

        var caudal = ballena.nodo(320, 325, 60)
                .centro(C_CUERPO).lados(C_SOMBRA, C_VIENTRE).ajusteLateral(0.35);

        // Centro (grado 3: caudal + anterior + dorsal)
        var centro = ballena.nodo(470, 298, 80)
                .centro(C_CUERPO).sectores(C_SOMBRA, C_VIENTRE, C_SOMBRA);

        // Anterior (grado 3: centro + cabeza + pectoral)
        var anterior = ballena.nodo(620, 292, 64)
                .centro(C_CUERPO).sectores(C_SOMBRA, C_VIENTRE, C_SOMBRA);

        var cabeza = ballena.nodo(770, 308, 40)
                .centro(C_CUERPO).sectores(C_VIENTRE);

        ballena.arista(cola, caudal).tiradores(new GeomGota.Vec(50, -30), new GeomGota.Vec(-55, 10));
        ballena.arista(caudal, centro).tiradores(new GeomGota.Vec(70, 6),  new GeomGota.Vec(-68, -4));
        ballena.arista(centro, anterior).tiradores(new GeomGota.Vec(58, -3), new GeomGota.Vec(-52, 5));
        ballena.arista(anterior, cabeza).tiradores(new GeomGota.Vec(52, 8),  new GeomGota.Vec(-38, -10));

        // Flukes desde el nodo cola compartido
        var flukeS = ballena.nodo(100, 235, 14)
                .centro(C_CUERPO).sectores(C_PUNTA);
        ballena.arista(cola, flukeS).tiradores(new GeomGota.Vec(-35, -48), new GeomGota.Vec(25, 20));

        var flukeI = ballena.nodo(105, 470, 13)
                .centro(C_CUERPO).sectores(C_PUNTA);
        ballena.arista(cola, flukeI).tiradores(new GeomGota.Vec(-32, 45), new GeomGota.Vec(22, -16));

        // Aletas desde nodos del cuerpo
        var dorsal = ballena.nodo(490, 168, 7.5)
                .centro(C_CUERPO).sectores(C_PUNTA);
        ballena.arista(centro, dorsal).tiradores(new GeomGota.Vec(8, -42), new GeomGota.Vec(-5, 14));

        var pectoral = ballena.nodo(520, 465, 12)
                .centro(C_CUERPO).sectores(C_PUNTA);
        ballena.arista(anterior, pectoral).tiradores(new GeomGota.Vec(-25, 48), new GeomGota.Vec(12, -18));

        Plotter.raster(im).plot(ballena);

        // Ojo
        Point2D.Double oe  = new Point2D.Double(705, 278);
        Point2D.Double oe2 = new Point2D.Double(705.6, 278);
        Plotter.raster(im).plot(GeomGota.lineal(oe, 11, oe2, 11, Perfil.recto()), Colores.cuatroColores(0xFFFFFFFF, 0xFFFFFFFF, C_OJO, C_OJO, Mezcla.RGB));
        Point2D.Double pu  = new Point2D.Double(708, 276);
        Point2D.Double pu2 = new Point2D.Double(708.4, 276);
        Plotter.raster(im).plot(GeomGota.lineal(pu, 5.0, pu2, 5.0, Perfil.recto()), Colores.cuatroColores(0xFF0A1A2A, 0xFF0A1A2A, 0xFF0A1A2A, 0xFF0A1A2A, Mezcla.RGB));

        // Boca
        Grafo boca = new Grafo().suavizado(1.1);
        var b0 = boca.nodo(755, 335, 4.8).color(C_SOMBRA);
        var b1 = boca.nodo(798, 350, 3.4).color(C_SOMBRA);
        boca.arista(b0, b1).tiradores(new GeomGota.Vec(24, 9), new GeomGota.Vec(-15, 2));
        Plotter.raster(im).plot(boca);

        // Chorro
        dibujarChorro(im, 730, 205);

        System.out.printf("BallenaV3 render: %.2f s%n", (System.nanoTime() - t0) / 1e9);
        ImageIO.write(im, "png", new File("ballena_v3.png"));
    }

    static void dibujarChorro(BufferedImage im, double x, double y) {
        int agua = 0xFFB0D8EC, clara = 0xFFE0F2FA;
        Grafo c = new Grafo().suavizado(0.9);
        var a = c.nodo(x, y, 5.8).color(agua);
        var b = c.nodo(x - 3, y - 100, 2.6).color(clara);
        c.arista(a, b).tiradores(new GeomGota.Vec(0, -38), new GeomGota.Vec(2, 16));
        Plotter.raster(im).plot(c);
        Grafo c2 = new Grafo().suavizado(0.9);
        var a2 = c2.nodo(x - 9, y + 6, 4.4).color(agua);
        var b2 = c2.nodo(x - 42, y - 82, 2.1).color(clara);
        c2.arista(a2, b2).tiradores(new GeomGota.Vec(-14, -32), new GeomGota.Vec(9, 14));
        Plotter.raster(im).plot(c2);
        Grafo c3 = new Grafo().suavizado(0.9);
        var a3 = c3.nodo(x + 9, y + 6, 4.4).color(agua);
        var b3 = c3.nodo(x + 36, y - 80, 2.1).color(clara);
        c3.arista(a3, b3).tiradores(new GeomGota.Vec(14, -30), new GeomGota.Vec(-7, 13));
        Plotter.raster(im).plot(c3);
    }
}
