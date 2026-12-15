package pintado;

import color.Relleno;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import geometria.Perfil;
import pintable.Pintable;
import pintable.composicion.Gota;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.zip.CRC32;

/**
 * Banco de escenas sintéticas para medir el rendimiento de los motores de composición ({@link Plotter.Raster} y
 * {@link Rejilla}) sin depender de las láminas y ejemplos del repositorio, que son una muestra sesgada. No es una suite de
 * pruebas (no afirma nada, no está en {@code Todas}): se lanza con {@code make rendimiento ARGS="..."}.
 * <p>
 * Cada escena es determinista (semillas fijas) y se pinta con cada motor; se informa el tiempo (mediana de las
 * repeticiones, tras una de calentamiento) y un CRC32 de los píxeles, para comprobar que una optimización no cambia el
 * resultado: el mismo motor debe dar el mismo CRC antes y después.
 * <ul>
 *   <li>{@code muchas_pequenas}: miles de gotas diminutas opacas;</li>
 *   <li>{@code pocas_grandes}: unas pocas gotas enormes translúcidas;</li>
 *   <li>{@code apilado_K_orden}: K gotas translúcidas solapadas en un mismo punto (pilas de K aportes por píxel), con las
 *       alturas en orden, invertidas o aleatorias respecto del orden de emisión;</li>
 *   <li>{@code lineas_finas}: gotas finísimas y larguísimas: caja enorme, geometría rala;</li>
 *   <li>{@code diminuta_en_grande}: una sola gota diminuta en una imagen de 4K.</li>
 * </ul>
 * Los motores: {@code Plotter}; {@code Rejilla1}, una {@code Rejilla} N=1 con todas las geometrías; y
 * {@code RejillaF1}, lo mismo con {@code RejillaF} en sRGB; y {@code Rejilla1/geo}, una {@code Rejilla} N=1 por
 * geometría (lo que haría un {@code Plotter} que envolviera la {@code Rejilla}). Argumentos: {@code [-e filtro] [-m motor] [-r repeticiones] [-o carpeta_png]}.
 */
public class RendimientoEscenas {

    record Escena(String nombre, int w, int h, List<Pintable> geos) {}

    static final Opciones OP = Opciones.POR_DEFECTO;

    static Pintable gota(double x1, double y1, double r1, double x2, double y2, double r2, int argb, double altura) {
        GeomGota g = GeomGota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
        return Gota.de(g, Relleno.solido(argb)).conAltura(altura);
    }

    static int color(Random rnd, int alfa) { return alfa << 24 | rnd.nextInt(0x1000000); }

    static List<Escena> escenas() {
        final List<Escena> r = new ArrayList<>();
        Random rnd = new Random(1);

        List<Pintable> v = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            double x = 20 + rnd.nextDouble() * 760, y = 20 + rnd.nextDouble() * 760, a = rnd.nextDouble() * 6.28, l = 6 + rnd.nextDouble() * 20;
            v.add(gota(x, y, 3 + rnd.nextDouble() * 6, x + l * Math.cos(a), y + l * Math.sin(a), 3 + rnd.nextDouble() * 6, color(rnd, 255), i));
        }
        r.add(new Escena("muchas_pequenas", 800, 800, v));

        v = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double x = 200 + rnd.nextDouble() * 400, y = 200 + rnd.nextDouble() * 400, a = rnd.nextDouble() * 6.28, l = 200 + rnd.nextDouble() * 200;
            v.add(gota(x, y, 150 + rnd.nextDouble() * 100, x + l * Math.cos(a), y + l * Math.sin(a), 150 + rnd.nextDouble() * 100, color(rnd, 204), i));
        }
        r.add(new Escena("pocas_grandes", 800, 800, v));

        for (int k : new int[] { 1, 8, 64, 512 }) {
            for (String orden : k == 1 ? new String[] { "ordenado" } : new String[] { "ordenado", "invertido", "aleatorio" }) {
                Random rk = new Random(100 + k);
                List<Integer> alturas = new ArrayList<>();
                for (int i = 0; i < k; i++) alturas.add(i);
                if (orden.equals("invertido")) Collections.reverse(alturas);
                else if (orden.equals("aleatorio")) Collections.shuffle(alturas, rk);
                v = new ArrayList<>();
                for (int i = 0; i < k; i++) {
                    double x = 360 + rk.nextDouble() * 80, y = 360 + rk.nextDouble() * 80, a = rk.nextDouble() * 6.28, l = 20 + rk.nextDouble() * 40;
                    v.add(gota(x, y, 60 + rk.nextDouble() * 30, x + l * Math.cos(a), y + l * Math.sin(a), 60 + rk.nextDouble() * 30, color(rk, 38), alturas.get(i)));
                }
                r.add(new Escena("apilado_" + k + "_" + orden, 800, 800, v));
            }
        }

        v = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            boolean horizontal = rnd.nextBoolean();
            double x1 = horizontal ? 5 : rnd.nextDouble() * 800, y1 = horizontal ? rnd.nextDouble() * 800 : 5;
            double x2 = horizontal ? 795 : rnd.nextDouble() * 800, y2 = horizontal ? rnd.nextDouble() * 800 : 795;
            v.add(gota(x1, y1, 1 + rnd.nextDouble() * 0.5, x2, y2, 1 + rnd.nextDouble() * 0.5, color(rnd, 255), i));
        }
        r.add(new Escena("lineas_finas", 800, 800, v));

        r.add(new Escena("diminuta_en_grande", 3840, 2160, List.of(gota(1900, 1000, 6, 1930, 1020, 6, 0xFFCC3300, 0))));
        return r;
    }

    interface Motor { String nombre(); String pinta(BufferedImage im, List<Pintable> geos); }

    static final List<Motor> MOTORES = List.of(
        new Motor() {
            public String nombre() { return "Plotter"; }
            public String pinta(BufferedImage im, List<Pintable> geos) { Plotter p = Plotter.raster(im); for (Pintable g : geos) p.plot(g, OP); return ""; }
        },
        new Motor() {
            public String nombre() { return "Rejilla1"; }
            public String pinta(BufferedImage im, List<Pintable> geos) {
                Rejilla rj = new Rejilla(1, 32, Rejilla.Cobertura.TAL_CUAL, Rejilla.Filtro.SRGB);
                for (Pintable g : geos) rj.aporta(g, OP);
                return "prof " + rj.prensa(im).maxProfundidad();
            }
        },
        new Motor() {
            public String nombre() { return "RejillaF1"; }
            public String pinta(BufferedImage im, List<Pintable> geos) {
                RejillaF rj = new RejillaF(1, 32, Rejilla.Cobertura.TAL_CUAL, color.Modelo.SRGB);
                for (Pintable g : geos) rj.aporta(g, OP);
                return "prof " + rj.prensa(im).maxProfundidad();
            }
        },
        new Motor() {
            public String nombre() { return "Rejilla1/geo"; }
            public String pinta(BufferedImage im, List<Pintable> geos) {
                for (Pintable g : geos) new Rejilla(1, 32, Rejilla.Cobertura.TAL_CUAL, Rejilla.Filtro.SRGB).aporta(g, OP).prensa(im);
                return "";
            }
        });

    static BufferedImage blanco(int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), 0xFFFFFFFF);
        return im;
    }

    static String crc(BufferedImage im) {
        CRC32 c = new CRC32();
        for (int p : ((DataBufferInt) im.getRaster().getDataBuffer()).getData()) { c.update(p); c.update(p >>> 8); c.update(p >>> 16); c.update(p >>> 24); }
        return String.format("%08x", c.getValue());
    }

    public static void main(String[] args) {
        String filtroEscena = "", filtroMotor = "", salida = null;
        int reps = 3;
        for (int i = 0; i + 1 < args.length; i += 2) {
            switch (args[i]) {
                case "-e" -> filtroEscena = args[i + 1];
                case "-m" -> filtroMotor = args[i + 1];
                case "-r" -> reps = Integer.parseInt(args[i + 1]);
                case "-o" -> salida = args[i + 1];
                default -> throw new IllegalArgumentException("uso: [-e filtro] [-m motor] [-r repeticiones] [-o carpeta_png]");
            }
        }
        System.out.printf("%-28s %-14s %9s  %-8s %s%n", "escena", "motor", "ms", "crc32", "");
        for (Escena e : escenas()) {
            if (!e.nombre().contains(filtroEscena)) continue;
            for (Pintable g : e.geos()) g.bounds();                       // construcción perezosa fuera del cronómetro
            for (Motor m : MOTORES) {
                if (!m.nombre().contains(filtroMotor)) continue;
                long[] t = new long[reps];
                String crc = "", nota = "";
                for (int i = -1; i < reps; i++) {                          // la vuelta -1 es el calentamiento
                    BufferedImage im = blanco(e.w(), e.h());
                    long t0 = System.nanoTime();
                    nota = m.pinta(im, e.geos());
                    long dt = System.nanoTime() - t0;
                    if (i >= 0) t[i] = dt;
                    crc = crc(im);
                    if (salida != null && i == reps - 1) {
                        try { new java.io.File(salida).mkdirs(); javax.imageio.ImageIO.write(im, "png", new java.io.File(salida, e.nombre() + "_" + m.nombre().replace("/", "_") + ".png")); }
                        catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
                    }
                }
                Arrays.sort(t);
                System.out.printf("%-28s %-14s %9d  %-8s %s%n", e.nombre(), m.nombre(), t[t.length / 2] / 1_000_000, crc, nota);
            }
        }
    }
}
