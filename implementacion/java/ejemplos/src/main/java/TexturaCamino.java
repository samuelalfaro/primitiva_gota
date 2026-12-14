import color.Mezcla;
import color.Texturas;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import geometria.composicion.Grafo;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.List;
import pintado.Exporta;
import pintado.Plotter;
import color.Colores;

/**
 * Experimento: la textura de un {@link Grafo} en coordenadas de camino. Nace del nautilo (L20261214): los tabiques entre cámaras
 * son líneas a ángulos fijos de una espiral, y con una textura (u, v) no había forma de pedirlos: v no es 0..1 a lo largo de la
 * cadena (el cuerpo ocupa [c1, c3] y las tapas el resto) y no dice cuántos píxeles hay hasta el tabique ni cuánto mide el tubo ahí.
 *
 * <p>{@link Camino} es lo que la textura necesitaría recibir: {@code s} (px recorridos desde el primer nodo), {@code u} a lo ancho
 * en [0, 1] y el {@code semiancho} local (px). {@link #deCamino} lo adapta a una {@link Texturas.Textura} usando solo API pública
 * ({@link Grafo#orden}, la tira de las opciones y los radios de los nodos): sirve como prueba de que el contrato es suficiente
 * y marca qué debería ofrecer el Grafo (longitud total, semiancho en s, identidad de la gota).
 */
public class TexturaCamino {

    /**
     * Contexto de una muestra en coordenadas de camino (decisión de Samuel: un record, que puede crecer sin romper el tipo).
     * {@code s}: px recorridos desde el primer nodo, entre 0 y {@code largo}; {@code u}: a lo ancho, en [0, 1]; {@code v}: el de la tira;
     * {@code semiancho}: px del radio local. Faltan, a la espera de que el Grafo los publique: curvatura firmada y gota (PROPUESTA.md).
     * Las tapas no tienen muestra: se pintan transparentes, de modo que la textura se comporta como una pincelada que acaba donde la cadena.
     */
    public record Muestra(double s, double u, double v, double largo, double semiancho) {}

    @FunctionalInterface
    public interface Camino { int muestrea(Muestra m); }

    /** Adapta una textura de camino a la (u, v) de la tira. Válido para una cadena (cada s corresponde a un único punto). */
    public static Texturas.Textura deCamino(Grafo g, Camino t) {
        List<Grafo.Nodo> ns = new ArrayList<>(g.nodos());
        ns.sort((a, b) -> Double.compare(g.orden(a), g.orden(b)));
        final int n = ns.size();
        final double[] s = new double[n], r = new double[n];
        for (int i = 0; i < n; i++) { s[i] = g.orden(ns.get(i)); r[i] = ns.get(i).radio(); }
        final double largo = s[n - 1] - s[0];
        var cortes = Opciones.POR_DEFECTO.tira().cortes(g.gotas().get(0));
        final double c1 = cortes.c1(), c3 = cortes.c3();
        return (u, v) -> {
            double ss = (v - c1) / (c3 - c1) * largo;
            if (ss < 0 || ss > largo) return 0;                          // tapas: transparentes
            int k = 0;
            while (k < n - 2 && ss > s[k + 1]) k++;
            double f = s[k + 1] > s[k] ? Math.max(0, Math.min(1, (ss - s[k]) / (s[k + 1] - s[k]))) : 0;
            return t.muestrea(new Muestra(ss, u, v, largo, r[k] + (r[k + 1] - r[k]) * f));
        };
    }

    // ---------- Demo: los tabiques del nautilo con una textura de camino ----------

    static final int W = 800, H = 800;
    static final double CX = 392, CY = 410, E = 2.5, B = Math.log(E) / (2 * Math.PI), K = 0.92 * (E - 1) / (E + 1);
    static final double TH1 = 2 * Math.PI * 3.05, A = 236 / Math.exp(B * TH1), FASE = Math.toRadians(-18), PASO = 0.58, K1 = Math.sqrt(1 + B * B);
    static final int CREMA = 0xFFFBEBD2, NACAR = 0xFFF2C9B4, NARANJA = 0xFFE08A4A, SIENA = 0xFF9A4A26, OSCURO = 0xFF5A2A18;

    static Grafo concha() {
        Grafo g = new Grafo().mezcla(Mezcla.RGB);
        Grafo.Nodo prev = null;
        int n = 400;                               // con menos nodos los tabiques se quiebran en las costuras entre gotas (ver PROPUESTA.md)
        for (int i = 0; i < n; i++) {
            double th = TH1 * i / (n - 1.0), r = A * Math.exp(B * th), a = th + FASE;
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

    /** Tabiques a ángulos múltiplos de PASO, de grosor fijo en píxeles: la s (longitud de camino) da el ángulo de la espiral. */
    static final double SIGNO = -1;                 // u = 0 cae en el lado exterior de esta espiral: la textura no puede saberlo
    static final Camino TABIQUES = mu -> {
        double s = mu.s(), u = mu.u(), semiancho = mu.semiancho();
        double r = A + s * B / K1, th = Math.log(r / A) / B;                  // longitud de arco de una espiral logarítmica
        if (th < 2.4 || th > TH1 - 0.45) return 0;
        double escala = 1 + SIGNO * (2 * u - 1) * semiancho / (r * K1);            // el tubo se curva: a un lado el camino es más largo
        double m = th / PASO, d = Math.abs(m - Math.rint(m)) * PASO * r * K1 * escala;     // px hasta el tabique más cercano
        double ancho = 1.5 + 0.011 * r, f = Math.max(0, 1 - d / ancho);      // una línea de 1 px, muestreada una vez por píxel, se corta: hace falta >= 2 px
        f = f * f * (3 - 2 * f);
        return (int) Math.round(235 * f) << 24 | (OSCURO & 0xFFFFFF);
    };

    static BufferedImage dibuja() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        java.util.Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), 0xFF123F4E);
        Grafo c = concha();
        Plotter.raster(im).plot(c);
        Plotter.raster(im).plot(c.textura(deCamino(c, TABIQUES)));
        return im;
    }

    public static void main(String[] args) throws Exception {
        Exporta.imagen(TexturaCamino.class, dibuja(), args);
    }
}
