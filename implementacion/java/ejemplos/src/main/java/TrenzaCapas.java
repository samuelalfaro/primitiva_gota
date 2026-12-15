import color.Colores;
import color.Mezcla;
import color.Modelo;
import geometria.coordenadas.Coordenadas;
import geometria.coordenadas.Opciones;
import geometria.coordenadas.Solape;
import geometria.GeomGota;
import pintable.Aporte;
import pintable.Pintable;
import pintable.Preparado;
import pintable.composicion.Gota;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.Rejilla;

/**
 * La trenza aleatoria ({@link TrenzaAleatoria}: un lazo cerrado de 16 nodos con muchos cruces consigo mismo y la altura por arista)
 * pintada de tres maneras, rescatada del estudio #86 (incubator/issue086_glosario, apartado 4):
 * <ul>
 * <li>A: el {@code Grafo} con el {@code Plotter}. En cada píxel el grafo entrega una sola capa, la de la gota que manda, con la
 * cobertura de la unión: donde una cinta pasa sobre otra el píxel ya vale 1 y el borde de la de arriba queda con escalones.</li>
 * <li>B: cada arista como su propia cinta, y un {@code GrafoOrdenado} que reúne las capas de sus cintas en cada punto, las ordena con
 * su regla (el cuerpo de una gota antes que la tapa de su nodo y, a igual caso, por la altura del cruce) y las emite de abajo a
 * arriba, todas con la altura de la geometría. Con la {@code Rejilla} de una muestra por píxel, cada cinta compone con su cobertura
 * sobre la de debajo, y el cruce sale con antialiasing.</li>
 * <li>C: lo mismo con N = 3 y la cobertura estrechada, que es el sobremuestreo completo.</li>
 * </ul>
 * La hoja {@code trenza_capas.png} lleva A, B y C, y debajo un cruce ampliado de cada una. No cambia la regla de desempate del
 * {@code Grafo} (la de la #89); solo muestra que, si emitiera una capa por gota ya ordenada en vez de una sola, los cruces ganarían
 * antialiasing. Queda como idea para el {@code Grafo}: este ejemplo lo hace desde fuera, con la API pública.
 */
public class TrenzaCapas {
    static final int N_NODOS = 16;

    /** Una arista del lazo como geometría: color y cobertura de su gota; altura del cruce según la posición a lo largo de ella. */
    static final class Cinta implements Pintable {
        final GeomGota g; final Gota p; final DoubleUnaryOperator alt;
        Cinta(GeomGota g, Gota p, DoubleUnaryOperator alt) { this.g = g; this.p = p; this.alt = alt; }
        @Override public Rectangle2D bounds() { return p.bounds(); }
        @Override public Shape silueta() { return p.silueta(); }
        @Override public String label() { return null; }
        @Override public double altura() { return 0; }
        @Override public Preparado prepara(Modelo modelo) {
            final Preparado pp = p.prepara(modelo);
            return (x, y, op, out) -> pp.aporta(x, y, op, t -> {
                double h = alt.applyAsDouble(g.fraccion(Coordenadas.porRho(g, x, y, Solape.TRAZO).t()));
                // la regla del Grafo: entre las gotas que contienen el píxel manda primero la que lo tiene en su cuerpo (no en la tapa del nodo)
                geometria.coordenadas.Cortes ck = op.tira().cortes(g);
                double v = Coordenadas.uv(g, x, y, op).v();
                if (v >= ck.c1() && v <= ck.c3()) h += 1000;
                out.accept(t.sube(h));
            });
        }
    }

    /** Un grafo que decide por dentro y emite varias capas, ya ordenadas, todas con la altura de la geometría (0). */
    static final class GrafoOrdenado implements Pintable {
        final List<Pintable> cintas; final Rectangle2D caja;
        GrafoOrdenado(List<Pintable> cintas) {
            this.cintas = cintas;
            Rectangle2D b = null;
            for (Pintable c : cintas) { Rectangle2D r = c.bounds(); if (b == null) b = (Rectangle2D) r.clone(); else b.add(r); }
            this.caja = b;
        }
        @Override public Rectangle2D bounds() { return caja; }
        @Override public Shape silueta() { return caja; }
        @Override public String label() { return null; }
        @Override public double altura() { return 0; }
        @Override public boolean alturaUnica() { return true; }      // todo lo que emite lleva la altura de la geometría
        @Override public Preparado prepara(Modelo modelo) {
            final Preparado[] ps = new Preparado[cintas.size()];
            for (int i = 0; i < ps.length; i++) ps[i] = cintas.get(i).prepara(modelo);
            return (x, y, op, out) -> {
                List<Aporte> ts = new ArrayList<>();
                for (int i = 0; i < ps.length; i++) {
                    Rectangle2D r = cintas.get(i).bounds();
                    if (x >= r.getMinX() - 2 && x <= r.getMaxX() + 2 && y >= r.getMinY() - 2 && y <= r.getMaxY() + 2) ps[i].aporta(x, y, op, ts::add);
                }
                ts.sort(Comparator.comparingDouble(Aporte::altura));       // su regla: cuerpo (+1000) antes que tapa, luego la altura del cruce
                for (Aporte t : ts) out.accept(new Aporte(t.c0(), t.c1(), t.c2(), t.opacidad(), t.cobertura(), 0));
            };
        }
    }

    static List<Pintable> cintas(List<GeomGota> gotas, TrenzaAleatoria.Datos d, double[] tau, double[] val, double[] ext, int n) {
        List<Pintable> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int ii = i;
            Colores.Lateral a = Colores.Lateral.uniforme(d.color()[i]), b = Colores.Lateral.uniforme(d.color()[(i + 1) % n]);
            l.add(new Cinta(gotas.get(i), Gota.de(gotas.get(i), Colores.cadenaLateral(a, b, Mezcla.RGB)), x -> TrenzaAleatoria.altura(ii + x, tau, val, ext, n)));
        }
        return l;
    }

    static BufferedImage fondo() {
        BufferedImage im = new BufferedImage(TrenzaAleatoria.W, TrenzaAleatoria.H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), TrenzaAleatoria.FONDO);
        return im;
    }

    static int diferencias(BufferedImage a, BufferedImage b) {
        int n = 0;
        for (int j = 0; j < a.getHeight(); j++) for (int i = 0; i < a.getWidth(); i++) if (a.getRGB(i, j) != b.getRGB(i, j)) n++;
        return n;
    }

    static BufferedImage rejilla(int n, Rejilla.Cobertura cb, Pintable g, Opciones op) {
        BufferedImage im = fondo();
        Rejilla r = new Rejilla(n, 32, cb, Rejilla.Filtro.SRGB);
        r.aporta(g, op);
        r.prensa(im);
        return im;
    }

    public static void main(String[] args) throws Exception {
        long semilla = args.length > 0 ? Long.parseLong(args[0]) : 7;
        int n = N_NODOS;
        TrenzaAleatoria.Datos d = TrenzaAleatoria.datos(semilla, n);
        TrenzaAleatoria.Trenza conAlt = TrenzaAleatoria.construye(d, true, true);
        TrenzaAleatoria.Trenza sinAlt = TrenzaAleatoria.construye(d, true, false);       // las mismas gotas (alisadas), sin altura
        System.out.printf("semilla %d: %d cruces, alternan=%b%n", semilla, conAlt.cruces(), conAlt.alternan());

        // la función de altura global (la misma que TrenzaAleatoria pone en las aristas)
        double[][] visitas = TrenzaAleatoria.cruces(sinAlt.c(), n);
        List<double[]> todas = new ArrayList<>();
        for (int k = 0; k < visitas.length; k++) {
            todas.add(new double[] { visitas[k][0], k, visitas[k][2] });
            todas.add(new double[] { visitas[k][1], k, visitas[k][3] });
        }
        todas.sort((p, q) -> Double.compare(p[0], q[0]));
        int K = todas.size();
        double[] tau = new double[K], val = new double[K], ext = new double[K];
        for (int k = 0; k < K; k++) { tau[k] = todas.get(k)[0]; val[k] = (k % 2 == 0) ? 1 : -1; ext[k] = todas.get(k)[2]; }

        Pintable grafo = new GrafoOrdenado(cintas(sinAlt.c().gotas(), d, tau, val, ext, n));
        Opciones op = Opciones.POR_DEFECTO.conSolape(Solape.TRAZO);

        long t0 = System.nanoTime();
        BufferedImage A = TrenzaAleatoria.pinta(conAlt.c());
        long ta = System.nanoTime() - t0;
        t0 = System.nanoTime();
        BufferedImage B = rejilla(1, Rejilla.Cobertura.TAL_CUAL, grafo, op);
        long tb = System.nanoTime() - t0;
        t0 = System.nanoTime();
        BufferedImage C = rejilla(3, Rejilla.Cobertura.ESTRECHADA, grafo, op);
        long tc = System.nanoTime() - t0;
        System.out.printf("A  Grafo + Plotter                  %5.0f ms%n", ta / 1e6);
        System.out.printf("B  GrafoOrdenado + Rejilla N=1      %5.0f ms  dif. con A: %d px%n", tb / 1e6, diferencias(A, B));
        System.out.printf("C  GrafoOrdenado + Rejilla N=3      %5.0f ms  dif. con A: %d px%n", tc / 1e6, diferencias(A, C));

        // hoja: A, B y C; debajo, el mismo recorte de cada una ampliado x4 (el cruce con más contraste)
        int W = TrenzaAleatoria.W, H = TrenzaAleatoria.H, Z = 4, rw = W / Z, rh = H / Z;
        int[] r = recorteConMasContraste(A, rw, rh);
        BufferedImage hoja = new BufferedImage(3 * W, H + rh * Z, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = hoja.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        BufferedImage[] im = { A, B, C };
        for (int k = 0; k < 3; k++) {
            g.drawImage(im[k], k * W, 0, null);
            g.drawImage(im[k].getSubimage(r[0], r[1], rw, rh), k * W, H, W, rh * Z, null);
        }
        g.dispose();
        ImageIO.write(hoja, "png", new File("trenza_capas.png"));
    }

    /** La esquina (x, y) del recorte de {@code w × h} con más diferencias entre píxeles vecinos: donde más se ve un borde. */
    static int[] recorteConMasContraste(BufferedImage a, int w, int h) {
        int[] mejor = { 0, 0 }; long max = -1;
        for (int y = 0; y + h <= a.getHeight(); y += 20) for (int x = 0; x + w <= a.getWidth(); x += 20) {
            long s = 0;
            for (int j = y; j < y + h; j += 3) for (int i = x; i < x + w - 1; i += 3) s += a.getRGB(i, j) != a.getRGB(i + 1, j) ? 1 : 0;
            if (s > max) { max = s; mejor = new int[] { x, y }; }
        }
        return mejor;
    }
}
