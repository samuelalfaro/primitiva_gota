package issue086_arquitectura;

import color.Degradado;
import color.Mezcla;
import geometria.coordenadas.Opciones;
import pintable.composicion.Grafo;
import pintado.Plotter;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

/** Medida (no es una prueba): el Grafo actual frente a {@code PintableGrafo} con rellenos y opciones cacheados. */
public final class BenchPintable {
    private BenchPintable() {}

    public static void main(String[] args) {
        int reps = args.length > 0 ? Integer.parseInt(args[0]) : 5;
        int rojo = 0xFFCC3322, azul = 0xFF2255CC, verde = 0xFF33AA55, oro = 0xFFEEBB22;
        double k = 6;   // escala: ~600 x 600 px
        Grafo g = new Grafo(), h = new Grafo();
        PrototipoPintable.PintableGrafo p = new PrototipoPintable.PintableGrafo(h);
        for (int lado = 0; lado < 2; lado++) {
            Grafo gr = lado == 0 ? g : h;
            Grafo.Nodo c = gr.nodo(50 * k, 50 * k, 8 * k), a = gr.nodo(15 * k, 15 * k, 5 * k), b = gr.nodo(85 * k, 15 * k, 5 * k);
            Grafo.Nodo d = gr.nodo(50 * k, 90 * k, 5 * k), e = gr.nodo(85 * k, 70 * k, 4 * k);
            gr.arista(c, a); gr.arista(c, b); gr.arista(c, d); gr.arista(b, e);
            if (lado == 0) {
                c.sectores(rojo, verde, azul); a.color(oro); b.lados(azul, oro); d.color(rojo); e.color(verde);
            } else {
                p.nodo(c).sectores(rojo, verde, azul); p.nodo(a).color(oro); p.nodo(b).lados(azul, oro);
                p.nodo(d).color(rojo); p.nodo(e).color(verde);
            }
        }
        var op = Opciones.POR_DEFECTO;
        var pintable = PrototipoPintable.paraPlotter(p);
        double[] ta = new double[reps], tb = new double[reps];
        int[] ia = null, ib = null;
        for (int i = -1; i < reps; i++) {
            BufferedImage x = lienzo(), y = lienzo();
            long t0 = System.nanoTime();
            Plotter.raster(x).plot(g, op);
            long t1 = System.nanoTime();
            Plotter.raster(y).plot(pintable, op);
            long t2 = System.nanoTime();
            if (i >= 0) { ta[i] = (t1 - t0) / 1e6; tb[i] = (t2 - t1) / 1e6; }
            ia = ((DataBufferInt) x.getRaster().getDataBuffer()).getData();
            ib = ((DataBufferInt) y.getRaster().getDataBuffer()).getData();
        }
        Arrays.sort(ta); Arrays.sort(tb);
        System.out.printf("Grafo actual: mediana %.0f ms | PintableGrafo cacheado: mediana %.0f ms | x%.2f | imagenes %s%n",
                ta[reps / 2], tb[reps / 2], tb[reps / 2] / ta[reps / 2], Arrays.equals(ia, ib) ? "identicas" : "DISTINTAS");
    }

    private static BufferedImage lienzo() {
        BufferedImage im = new BufferedImage(600, 600, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), 0xFFF4F1EA);
        return im;
    }
}
