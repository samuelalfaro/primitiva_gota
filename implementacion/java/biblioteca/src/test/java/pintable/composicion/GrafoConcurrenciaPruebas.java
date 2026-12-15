package pintable.composicion;

import color.Modelo;
import geometria.coordenadas.Opciones;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Un {@link Grafo} se construye perezosamente en la primera consulta (bounds, aporta...), y los pintados consultan desde varios hilos.
 * Aquí varios hilos hacen la primera consulta a la vez sobre un Grafo recién armado: todos deben ver lo mismo que ve un solo hilo,
 * sin excepciones ni un estado a medio construir.
 */
public class GrafoConcurrenciaPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    static Grafo grafo() {
        Grafo g = new Grafo();
        var a = g.nodo(60, 100, 12).centro(0xFFD94A38);
        var b = g.nodo(200, 140, 18).centro(0xFF2F6DB5);
        var c = g.nodo(320, 90, 10).centro(0xFF4FA36A);
        g.arista(a, b);
        g.arista(b, c);
        return g;
    }

    /** Lo que ve un solo hilo: límites y número de aportes en unos cuantos puntos. */
    static String huella(Grafo g) {
        Rectangle2D bb = g.bounds();
        StringBuilder sb = new StringBuilder(bb.toString());
        for (int i = 0; i < 12; i++) {
            int[] n = { 0 };
            g.prepara(Modelo.SRGB).aporta(40 + 25 * i, 100 + (i % 3) * 20, Opciones.POR_DEFECTO, t -> n[0]++);
            sb.append(' ').append(n[0]);
        }
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        final String esperado = huella(grafo());
        final int hilos = 8, rondas = 300;
        ConcurrentLinkedQueue<String> errores = new ConcurrentLinkedQueue<>();
        for (int r = 0; r < rondas; r++) {
            Grafo g = grafo();                                         // recién armado: nadie ha construido todavía
            CyclicBarrier salida = new CyclicBarrier(hilos);
            List<Thread> ts = new ArrayList<>();
            for (int h = 0; h < hilos; h++) {
                Thread t = new Thread(() -> {
                    try {
                        salida.await();
                        String v = huella(g);
                        if (!v.equals(esperado)) errores.add("distinto: " + v);
                    } catch (Throwable e) {
                        errores.add(e.toString());
                    }
                });
                ts.add(t);
                t.start();
            }
            for (Thread t : ts) t.join();
        }
        comprueba(hilos + " hilos con la primera consulta a la vez, " + rondas + " rondas: todos ven lo mismo", errores.isEmpty(),
                errores.isEmpty() ? "" : errores.size() + " errores, p. ej. " + errores.peek());

        // un fallo al construir no deja el Grafo a medio hacer: la siguiente consulta repite el fallo, no devuelve un estado parcial
        Grafo roto = new Grafo();
        var x = roto.nodo(10, 10, 5);
        var y = roto.nodo(90, 10, 5);
        var z = roto.nodo(170, 10, 5);
        roto.arista(x, y).altura(v -> 1);
        roto.arista(y, z).altura(v -> 2);                               // alturas distintas en el nodo y: validaAlturas lanza, ya con las gotas hechas
        String m1 = null, m2 = null;
        try { roto.bounds(); } catch (Throwable e) { m1 = e.getMessage(); }
        try { roto.bounds(); } catch (Throwable e) { m2 = e.getMessage(); }
        comprueba("tras un fallo al construir, la segunda consulta lanza lo mismo (no un estado parcial)", m1 != null && m2 != null && m2.contains(m1), "segunda consulta: " + m2);

        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
