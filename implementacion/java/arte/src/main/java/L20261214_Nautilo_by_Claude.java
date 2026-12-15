import pintable.composicion.Grafo;
import pintado.Plotter;
import color.Mezcla;
import color.Texturas;
import color.Colores;
import geometria.Perfil;
import geometria.GeomGota;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Random;
import pintado.Exporta;

/**
 * Lámina libre de Claude: un nautilo cortado por la mitad, con las cámaras de la concha. La espiral logarítmica es una
 * sola cadena de nodos cuyo radio crece con la distancia al centro (el tubo siempre roza la vuelta anterior), y los
 * tabiques entre cámaras salen de una textura: líneas transversales en los ángulos 0, Δ, 2Δ... de la espiral, que por
 * eso se espacian geométricamente, igual que las cámaras reales. Sobre un fondo de agua profunda, con burbujas.
 */
public class L20261214_Nautilo_by_Claude {
    static final int W = 800, H = 800;
    static final double CX = 392, CY = 410;

    // espiral r = A·e^(B·θ); el tubo mide K·r de radio y cada vuelta multiplica el radio por E
    static final double E = 2.5, B = Math.log(E) / (2 * Math.PI), K = 0.92 * (E - 1) / (E + 1);
    static final double TH0 = 0, TH1 = 2 * Math.PI * 3.05, RMAX = 236, A = RMAX / Math.exp(B * TH1);
    static final double FASE = Math.toRadians(-18);
    static final double PASO = 0.58;                         // ángulo entre tabiques
    static final double K1 = Math.sqrt(1 + B * B);

    static final int CREMA = 0xFFFBEBD2, NACAR = 0xFFF2C9B4, NARANJA = 0xFFE08A4A, SIENA = 0xFF9A4A26, OSCURO = 0xFF5A2A18;

    static double radio(double th) { return A * Math.exp(B * th); }

    /** La concha: una cadena de nodos a lo largo de la espiral; el centro claro y los lados más oscuros dan el volumen. */
    static Grafo concha() {
        Grafo g = new Grafo().mezcla(Mezcla.RGB);
        Grafo.Nodo prev = null;
        int n = 150;
        for (int i = 0; i < n; i++) {
            double th = TH0 + (TH1 - TH0) * i / (n - 1.0), r = radio(th), a = th + FASE;
            // los extremos de una arista son nodos "abiertos"; el primero y el último son las tapas de la espiral
            var nd = g.nodo(CX + r * Math.cos(a), CY + r * Math.sin(a), K * r);
            double t = (double) i / (n - 1);
            int borde = Mezcla.RGB.mezclar(SIENA, NARANJA, t), centro = Mezcla.RGB.mezclar(NACAR, CREMA, t);
            nd.centro(centro);
            if (i == 0 || i == n - 1) nd.sectores(borde); else nd.lados(borde, borde);
            if (prev != null) g.arista(prev, nd);
            prev = nd;
        }
        return g.alisar();
    }

    /** Un tabique: una gota fina de lado a lado del tubo, abombada hacia el centro de la espiral como los reales. */
    static Grafo tabique(double th) {
        double r = radio(th), a = th + FASE, cos = Math.cos(a), sin = Math.sin(a);
        double tx = B * cos - sin, ty = B * sin + cos, tl = Math.hypot(tx, ty);
        tx /= tl; ty /= tl;
        double nx = -ty, ny = tx, mx = CX + r * cos, my = CY + r * sin, h = K * r * 0.985;
        double w = 0.9 + 0.0085 * r, bomba = 0.16 * h;
        Grafo g = new Grafo().mezcla(Mezcla.RGB);
        var p = g.nodo(mx - nx * h, my - ny * h, w * 0.7).color(OSCURO);
        var m = g.nodo(mx - tx * bomba, my - ty * bomba, w).color(SIENA);
        var q = g.nodo(mx + nx * h, my + ny * h, w * 0.7).color(OSCURO);
        g.arista(p, m);
        g.arista(m, q);
        return g.alisar();
    }

    /** Brillos de nácar: bandas largas y suaves a lo largo del tubo, cerca del lado interior. */
    static final Texturas.Textura NACARADO = (u, v) -> {
        double f = Math.exp(-Math.pow((u - 0.28) / 0.10, 2));
        return (int) Math.round(90 * f * (0.4 + 0.6 * v)) << 24 | 0xFFFFFF;
    };

    static void disco(BufferedImage im, double x, double y, double r, int centro, int borde) {
        Point2D.Double a = new Point2D.Double(x, y), b = new Point2D.Double(x + 0.5, y);
        Plotter.raster(im).plot(GeomGota.lineal(a, r, b, r, Perfil.recto()), Colores.cuatroColores(centro, centro, borde, borde, Mezcla.RGB));
    }

    static void fondo(BufferedImage im) {
        int[] px = ((DataBufferInt) im.getRaster().getDataBuffer()).getData();
        for (int j = 0; j < H; j++) {
            double t = j / (H - 1.0);
            int c = Mezcla.RGB.mezclar(0xFF1E6F7A, 0xFF08202E, Math.pow(t, 0.8));
            java.util.Arrays.fill(px, j * W, (j + 1) * W, c);
        }
        // un resplandor de luz que baja desde arriba a la izquierda
        disco(im, 120, -60, 520, 0x40BDEBDD, 0x00BDEBDD);
    }

    static void burbujas(BufferedImage im) {
        Random rnd = new Random(14);
        for (int i = 0; i < 46; i++) {
            double x = 40 + rnd.nextDouble() * (W - 80), y = 30 + rnd.nextDouble() * (H - 60), r = 2 + Math.pow(rnd.nextDouble(), 2.2) * 15;
            if (Math.hypot(x - CX, y - CY) < 300) continue;
            disco(im, x, y, r, 0x30D9F5F0, 0x70D9F5F0);
            disco(im, x - r * 0.3, y - r * 0.35, Math.max(1, r * 0.22), 0xB0FFFFFF, 0xB0FFFFFF);
        }
    }

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        fondo(im);
        burbujas(im);
        Grafo c = concha();
        Plotter.raster(im).plot(c);
        Plotter.raster(im).plot(c.textura(NACARADO));
        for (double th = PASO * Math.ceil(2.4 / PASO); th < TH1 - 0.45; th += PASO) Plotter.raster(im).plot(tabique(th));
        return im;
    }

    public static void main(String[] args) throws Exception {
        long t0 = System.nanoTime();
        Exporta.imagen(L20261214_Nautilo_by_Claude.class, dibuja(), args);
        System.out.printf("render: %.1f s%n", (System.nanoTime() - t0) / 1e9);
    }
}
