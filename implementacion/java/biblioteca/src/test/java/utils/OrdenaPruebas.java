package utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Pruebas de {@link Ordena}: el resultado coincide, índice a índice, con el de una ordenación estable de referencia
 * ({@code List.sort} sobre objetos con {@code Comparator.comparingDouble}) en todos los tamaños y patrones de entrada:
 * ordenado, invertido, todo igual, muchos empates, dientes de sierra, casi ordenado, aleatorio, con -0.0 y NaN.
 */
public class OrdenaPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        if (!ok || n.startsWith("(resumen)")) System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    /** Referencia: estable, con el orden de Double.compare. */
    static int[] referencia(int[] idx, int n, double[] clave) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(idx[i]);
        l.sort(Comparator.comparingDouble(e -> clave[e]));
        int[] r = idx.clone();
        for (int i = 0; i < n; i++) r[i] = l.get(i);
        return r;
    }

    static double[] patron(String nombre, int n, Random rnd) {
        double[] k = new double[n];
        for (int i = 0; i < n; i++) {
            k[i] = switch (nombre) {
                case "ordenado" -> i;
                case "invertido" -> n - i;
                case "igual" -> 3.5;
                case "pocos valores" -> rnd.nextInt(4);
                case "dientes de sierra" -> i % 7;
                case "casi ordenado" -> i;
                case "aleatorio" -> rnd.nextDouble();
                case "ceros y NaN" -> switch (rnd.nextInt(5)) { case 0 -> -0.0; case 1 -> 0.0; case 2 -> Double.NaN; case 3 -> -1; default -> 1; };
                default -> throw new IllegalArgumentException(nombre);
            };
        }
        if (nombre.equals("casi ordenado") && n > 0) for (int s = 0; s < Math.max(1, n / 20); s++) { int a = rnd.nextInt(n), b = rnd.nextInt(n); double x = k[a]; k[a] = k[b]; k[b] = x; }
        return k;
    }

    public static void main(String[] args) {
        final Random rnd = new Random(20261209);
        final int[] tamanos = { 0, 1, 2, 3, 5, 16, 31, 32, 33, 34, 63, 64, 65, 100, 257, 1000, 5000, 100_000 };
        final String[] patrones = { "ordenado", "invertido", "igual", "pocos valores", "dientes de sierra", "casi ordenado", "aleatorio", "ceros y NaN" };

        int casos = 0, malos = 0;
        for (String p : patrones) {
            for (int n : tamanos) {
                final double[] clave = patron(p, n, rnd);
                // los índices no son 0..n-1 ni vienen en orden: así se prueba que se ordena idx, no la clave
                final int extra = 3;
                final int[] idx = new int[n + extra];
                List<Integer> perm = new ArrayList<>();
                for (int i = 0; i < n; i++) perm.add(i);
                java.util.Collections.shuffle(perm, rnd);
                for (int i = 0; i < n; i++) idx[i] = perm.get(i);
                for (int i = 0; i < extra; i++) idx[n + i] = -7 - i;      // centinelas más allá de n: no se tocan
                final double[] copiaClave = clave.clone();
                final int[] esperado = referencia(idx, n, clave);
                final int[] real = idx.clone();
                Ordena.indices(real, n, clave);
                casos++;
                boolean ok = Arrays.equals(real, esperado) && Arrays.equals(clave, copiaClave);
                if (!ok) { malos++; comprueba(p + ", n = " + n, false, "difiere de la referencia estable o modificó la clave"); }
            }
        }
        comprueba("(resumen) " + casos + " combinaciones de tamaño y patrón: igual que la referencia estable", malos == 0, malos + " fallan");

        // la ordenación por inserción y la mezcla natural dan lo mismo por separado (cubre ambos caminos con cualquier n)
        boolean iguales = true;
        for (int rep = 0; rep < 200 && iguales; rep++) {
            int n = 2 + rnd.nextInt(120);
            double[] clave = patron(patrones[rnd.nextInt(patrones.length)], n, rnd);
            int[] a = new int[n], b = new int[n];
            for (int i = 0; i < n; i++) a[i] = b[i] = n - 1 - i;
            Ordena.insercion(a, 0, n, clave);
            Ordena.mezclaNatural(b, n, clave);
            iguales = Arrays.equals(a, b);
        }
        comprueba("inserción y mezcla natural coinciden", iguales, "");

        // estabilidad explícita: con claves iguales, el orden de entrada se conserva (también con n > UMBRAL)
        for (int n : new int[] { 10, 200 }) {
            double[] clave = new double[n];
            Arrays.fill(clave, 1.0);
            int[] idx = new int[n];
            for (int i = 0; i < n; i++) idx[i] = (i * 7919) % n;             // permutación (7919 es primo)
            int[] orig = idx.clone();
            Ordena.indices(idx, n, clave);
            comprueba("estable con todas las claves iguales (n = " + n + ")", Arrays.equals(idx, orig), "");
        }

        // coste: una entrada ya ordenada no hace más que una pasada, aunque sea enorme
        double[] c = new double[2_000_000];
        int[] id = new int[c.length];
        for (int i = 0; i < c.length; i++) { c[i] = i; id[i] = i; }
        long t0 = System.nanoTime();
        Ordena.indices(id, id.length, c);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        comprueba("2.000.000 elementos ya ordenados: una pasada (< 1 s)", ms < 1000, ms + " ms");

        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
