package pintable.composicion;

import color.Modelo;
import color.Colores;
import color.Relleno;
import geometria.coordenadas.Costura;
import geometria.coordenadas.Opciones;
import geometria.coordenadas.Solape;
import geometria.GeomGota;
import geometria.Perfil;
import pintable.Pintable;
import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.List;
import pintado.Plotter;

/**
 * Pruebas de {@link Gota} (una gota con relleno como {@link Pintable}): pintar la geometría con
 * {@code Plotter.plot(Pintable, Opciones)} da exactamente los mismos píxeles que {@code plot(GeomGota, Relleno, Opciones)},
 * y la silueta, los límites y los metadatos son coherentes con la máscara de la gota.
 */
public class GotaPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    static final int W = 300, H = 240, FONDO = 0xFFF4F1EA;

    static BufferedImage lienzo() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        java.util.Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        return im;
    }

    static int[] datos(BufferedImage im) { return ((DataBufferInt) im.getRaster().getDataBuffer()).getData(); }

    /** Número de píxeles distintos entre los dos lienzos. */
    static int diferencias(BufferedImage a, BufferedImage b) {
        int[] x = datos(a), y = datos(b);
        int n = 0;
        for (int i = 0; i < x.length; i++) if (x[i] != y[i]) n++;
        return n;
    }

    record Caso(String nombre, GeomGota gota, Relleno relleno) {}

    static List<Caso> casos() {
        List<Caso> c = new ArrayList<>();
        int rojo = 0xFFD94A38, azul = 0xFF2F6DB5, verde = 0xFF4FA36A, ambar = 0x99F2A83B;
        c.add(new Caso("recta, dos colores", GeomGota.lineal(new Point2D.Double(70, 120), 30, new Point2D.Double(230, 120), 18, Perfil.recto()),
                Colores.dosColores(rojo, azul)));
        c.add(new Caso("rígida (d <= r1 + r2), cadena", GeomGota.lineal(new Point2D.Double(120, 120), 40, new Point2D.Double(180, 120), 35, Perfil.recto()),
                Colores.cadena(rojo, azul, verde, ambar)));
        c.add(new Caso("curva con tiradores, translúcida", GeomGota.curva(new Point2D.Double(60, 170), 22, new GeomGota.Vec(120, -160), new Point2D.Double(240, 80), 14, new GeomGota.Vec(100, 120), Perfil.recto()),
                Colores.dosColores(ambar, azul)));
        c.add(new Caso("lazo que se cruza (TRAZO apila vueltas)", GeomGota.curva(new Point2D.Double(100, 160), 16, new GeomGota.Vec(330, -420), new Point2D.Double(200, 160), 16, new GeomGota.Vec(-330, -420), Perfil.recto()),
                Colores.dosColores(0xAAD94A38, 0xAA2F6DB5)));
        return c;
    }

    public static void main(String[] args) {
        for (Caso k : casos()) {
            for (Solape s : Solape.values()) for (Costura co : Costura.values()) {
                Opciones op = Opciones.POR_DEFECTO.conSolape(s).conCostura(co);
                BufferedImage a = lienzo(), b = lienzo();
                Plotter.raster(a).plot(k.gota(), k.relleno(), op);
                Plotter.raster(b).plot(Gota.de(k.gota(), k.relleno()), op);
                int d = diferencias(a, b);
                comprueba(k.nombre() + " / " + s + " / " + co + ": mismos píxeles", d == 0, d + " distintos");
            }
        }

        // silueta, límites y metadatos
        for (Caso k : casos()) {
            Gota p = Gota.de(k.gota(), k.relleno()).conLabel(k.nombre()).conAltura(2.5);
            Shape forma = p.silueta();
            var bb = forma.getBounds2D();
            var gb = p.bounds();
            comprueba(k.nombre() + ": la silueta cabe en bounds()", gb.getMinX() - 1.5 <= bb.getMinX() && gb.getMaxX() + 1.5 >= bb.getMaxX()
                    && gb.getMinY() - 1.5 <= bb.getMinY() && gb.getMaxY() + 1.5 >= bb.getMaxY(), bb + " vs " + gb);
            int dentro = 0, total = 0;
            for (double t = 0.1; t <= 0.9; t += 0.1) {
                total++;
                if (forma.getBounds2D().contains(k.gota().cx(t), k.gota().cy(t))) dentro++;
            }
            comprueba(k.nombre() + ": los centros del camino caen dentro de los límites de la silueta", dentro == total, dentro + "/" + total);
            comprueba(k.nombre() + ": label y altura", k.nombre().equals(p.label()) && p.altura() == 2.5 && Gota.de(k.gota(), k.relleno()).altura() == 0
                    && Gota.de(k.gota(), k.relleno()).label() == null, "");
        }

        // la silueta coincide con la máscara de la gota (el lazo, que se cruza, tiene una tolerancia mayor)
        for (Caso k : casos()) {
            Shape forma = Gota.de(k.gota(), k.relleno()).silueta();
            java.util.Random r = new java.util.Random(3);
            int n = 6000, mal = 0;
            for (int i = 0; i < n; i++) {
                double x = r.nextDouble() * W, y = r.nextDouble() * H;
                if (forma.contains(x, y) != k.gota().mascara().contiene(x, y)) mal++;
            }
            double tol = k.nombre().startsWith("lazo") ? 0.015 : 0.001;
            comprueba(k.nombre() + ": la silueta coincide con la máscara (<= " + 100 * tol + " %)", mal <= tol * n, mal + "/" + n);
        }

        // aportes: en PLANO uno por píxel; en TRAZO, al menos una donde hay lazo
        Caso lazo = casos().get(3);
        Gota pl = Gota.de(lazo.gota(), lazo.relleno());
        int maxPlano = 0, maxTrazo = 0;
        for (int j = 0; j < H; j += 3) for (int i = 0; i < W; i += 3) {
            int[] n = { 0 };
            pl.prepara(Modelo.SRGB).aporta(i + 0.5, j + 0.5, Opciones.POR_DEFECTO.conSolape(Solape.PLANO), t -> n[0]++);
            maxPlano = Math.max(maxPlano, n[0]);
            n[0] = 0;
            pl.prepara(Modelo.SRGB).aporta(i + 0.5, j + 0.5, Opciones.POR_DEFECTO.conSolape(Solape.TRAZO), t -> n[0]++);
            maxTrazo = Math.max(maxTrazo, n[0]);
        }
        comprueba("PLANO entrega como mucho un aporte por píxel", maxPlano <= 1, "máx " + maxPlano);
        comprueba("TRAZO entrega varios aportes donde el camino se cruza", maxTrazo >= 2, "máx " + maxTrazo);

        System.out.printf("%d pruebas, %d fallos%n", pruebas, fallos);
        if (fallos > 0) System.exit(1);
    }
}
