package color;

import geometria.coordenadas.Coordenadas;
import geometria.coordenadas.Opciones;
import geometria.coordenadas.Punto;
import geometria.GeomGota;
import geometria.Perfil;
import pintable.Aporte;
import pintable.composicion.Grafo;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Interpolación nativa en el modelo de la escena (opt-in, #86 D4/D5): equivale a la mezcla en ARGB del mismo modelo salvo el redondeo a 8
 * bits, no cuantiza, y no cambia nada mientras no se pida.
 */
public class NativoPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-80s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    static Point2D.Double p(double x, double y) { return new Point2D.Double(x, y); }

    /** Mayor diferencia por canal (0..255) entre un ARGB y un color de modelo + opacidad pasado a ARGB. */
    static int dif(int argb, Modelo mo, double[] c) {
        double[] s = new double[3];
        mo.aSrgb(c[0], c[1], c[2], s);
        int d = (int) Math.abs(Math.round(c[3] * 255) - (argb >>> 24));
        for (int i = 0; i < 3; i++) d = Math.max(d, (int) Math.abs(Math.round(s[i] * 255) - ((argb >> (16 - 8 * i)) & 255)));
        return d;
    }

    static int aleatorio(Random r) { return r.nextInt(256) << 24 | r.nextInt(0x1000000); }

    /** El mismo modelo que una mezcla ARGB: para comparar nativa y entera. */
    static final Modelo[] MODELOS = { Modelo.SRGB, Modelo.LINEAL, Modelo.OKLAB };
    static final Mezcla[] MEZCLAS = { Mezcla.RGB, Mezcla.RGB_LINEAL, Mezcla.LCH };

    public static void main(String[] args) {
        Random rnd = new Random(86);

        // Modelo.mezcla frente a la mezcla entera equivalente
        for (int k = 0; k < MODELOS.length; k++) {
            int peor = 0;
            for (int i = 0; i < 2000; i++) {
                int a = aleatorio(rnd), b = aleatorio(rnd);
                if (MODELOS[k] == Modelo.OKLAB) { a |= 0xFF000000; b |= 0xFF000000; }   // LCH no premultiplica el alfa; la nativa sí (ver Modelo.mezcla)
                double u = rnd.nextDouble();
                double[] ca = new double[4], cb = new double[4], c = new double[4];
                MODELOS[k].componentes(a, ca);
                MODELOS[k].componentes(b, cb);
                MODELOS[k].mezcla(ca, cb, u, c);
                peor = Math.max(peor, dif(MEZCLAS[k].mezclar(a, b, u), MODELOS[k], c));
            }
            comprueba("Modelo.mezcla " + MODELOS[k] + " = mezcla ARGB equivalente (<= 2/255)", peor <= 2, "  peor " + peor);
        }
        double[] a = new double[4], b = new double[4], c = new double[4];
        Modelo.OKLAB.componentes(0xFF3060C0, a);
        Modelo.OKLAB.componentes(0x80F0A020, b);
        Modelo.OKLAB.mezcla(a, b, 0, c);
        boolean ext0 = java.util.Arrays.equals(a, c);
        Modelo.OKLAB.mezcla(a, b, 1, c);
        comprueba("los extremos u = 0 y u = 1 son exactos", ext0 && java.util.Arrays.equals(b, c), "");
        Modelo.OKLAB.mezcla(a, b, 0.5, a);
        comprueba("out puede ser a", a[3] == (1 + 128 / 255.0) / 2, "");

        // KM: estable en colores iguales y acotado por los extremos
        double[] r1 = {0.05, 0.12, 0.55, 1}, r2 = {0.9, 0.8, 0.05, 1}, km = new double[4];
        Modelo.KM.mezcla(r1, r1, 0.4, km);
        boolean igual = Math.abs(km[0] - 0.05) < 1e-9 && Math.abs(km[2] - 0.55) < 1e-9;
        Modelo.KM.mezcla(r1, r2, 0.5, km);
        boolean acotado = true;
        for (int i = 0; i < 3; i++) acotado &= km[i] >= Math.min(r1[i], r2[i]) - 1e-9 && km[i] <= Math.max(r1[i], r2[i]) + 1e-9;
        comprueba("KM: igual consigo mismo y entre los extremos por canal", igual && acotado, "");
        comprueba("KM: azul + amarillo no es la media lineal (K/S, no luz)", Math.abs(km[1] - 0.46) > 0.02, String.format("  G=%.3f", km[1]));

        // Degradado.entre: nativo = entero, también deformado, y sin cuantizar
        for (int k = 0; k < MODELOS.length; k++) {
            Degradado d = Degradado.entre(0xFF204080, 0xFFF0C030, MEZCLAS[k]).ajustado(0.3);
            int peor = 0;
            double[] o = new double[4];
            for (int i = 0; i <= 200; i++) { d.en(i / 200.0, MODELOS[k], o); peor = Math.max(peor, dif(d.en(i / 200.0), MODELOS[k], o)); }
            comprueba("Degradado.entre(...).ajustado nativo " + MODELOS[k] + " = entero (<= 2/255)", peor <= 2, "  peor " + peor);
        }
        Degradado lam = x -> 0xFF102030 + ((int) (x * 255) << 8);
        double[] o = new double[4];
        lam.en(1, Modelo.SRGB, o);
        comprueba("un Degradado propio cae al ARGB convertido", Math.abs(o[1] - (0x20 + 255) / 255.0 % 1) < 1.0 && o[3] == 1, "");
        Degradado e = Degradado.entre(0xFF000000, 0xFFFFFFFF, Mezcla.RGB);
        java.util.Set<Double> distintos = new java.util.HashSet<>();
        for (int i = 0; i <= 1000; i++) { e.en(i / 1000.0, Modelo.OKLAB, o); distintos.add(o[0]); }
        comprueba("nativo no cuantiza: 1001 valores distintos en un gris (el ARGB tiene 256)", distintos.size() == 1001, "  " + distintos.size());

        // Rellenos: la cadena lateral y la de funciones, en cuerpo y tapas
        GeomGota g = GeomGota.lineal(p(40, 60), 22, p(200, 130), 14, Perfil.recto());
        Opciones op = Opciones.POR_DEFECTO;
        List<Relleno> rs = new ArrayList<>();
        Colores.Lateral l1 = new Colores.Lateral(0xFFD02030, 0xFFF0F0E0, 0xFF2040C0, 0.4, 0.3), l2 = new Colores.Lateral(0xFF30A050, 0xFFFFE070, 0xFF802090, 0.5, 0.6);
        rs.add(Colores.cadenaLateral(l1, l2, Mezcla.LCH).para(g, op));
        rs.add(Colores.cadenaLateral(Colores.Funciones.de(0xFF204080, 0xFF802040, 0xFF80C040, 0xFFF0C030, 0xFF30A0C0, 0xFFE05020, Mezcla.LCH), Mezcla.LCH).para(g, op));
        int total = 0, peorRel = 0, nativos = 0;
        for (Relleno r : rs) {
            if (!(r instanceof RellenoModelo rm)) continue;
            nativos++;
            for (int i = 0; i < 600; i++) {
                double x = rnd.nextDouble() * 260 - 20, y = rnd.nextDouble() * 150 + 10;
                Punto pt = Coordenadas.punto(g, x, y, op);
                if (Double.isNaN(pt.muestra().t())) continue;
                double[] cc = new double[4];
                rm.aporte(pt, Modelo.OKLAB, cc);
                peorRel = Math.max(peorRel, dif(r.argb(pt), Modelo.OKLAB, cc));
                total++;
            }
        }
        comprueba("las dos cadenas son RellenoModelo", nativos == 2, "");
        comprueba("cadenas: aporte nativo OKLAB = argb con LCH (cuerpo y tapas, <= 3/255)", total > 500 && peorRel <= 3, "  muestras " + total + ", peor " + peorRel);

        // Grafo: sin pedirlo, nada cambia; pedido, concuerda con el modelo equivalente y no cuantiza
        Grafo gr = new Grafo().mezcla(Mezcla.LCH);
        var n1 = gr.nodo(60, 60, 14).color(0xFFD02030);
        var n2 = gr.nodo(150, 100, 20).lados(0xFF30A050, 0xFF802090).centro(0xFFFFE070);
        var n3 = gr.nodo(240, 70, 14).color(0xFF2040C0);
        gr.arista(n1, n2);
        gr.arista(n2, n3);
        double[][] puntos = new double[400][];
        for (int i = 0; i < puntos.length; i++) puntos[i] = new double[] { 40 + rnd.nextDouble() * 200, 40 + rnd.nextDouble() * 80 };
        List<Aporte> base = new ArrayList<>(), nat = new ArrayList<>(), nat2 = new ArrayList<>();
        for (double[] q : puntos) gr.prepara(Modelo.OKLAB).aporta(q[0], q[1], op, base::add);
        gr.interpolacionNativa(true);
        for (double[] q : puntos) gr.prepara(Modelo.OKLAB).aporta(q[0], q[1], op, nat::add);
        int peorG = 0;
        for (int i = 0; i < Math.min(base.size(), nat.size()); i++) {
            Aporte x = base.get(i), y = nat.get(i);
            peorG = Math.max(peorG, (int) Math.round(255 * Math.max(Math.abs(x.opacidad() - y.opacidad()), 0)));
            double[] ca = {x.c0(), x.c1(), x.c2(), x.opacidad()}, cb = {y.c0(), y.c1(), y.c2(), y.opacidad()};
            double[] sa = new double[3], sb = new double[3];
            Modelo.OKLAB.aSrgb(ca[0], ca[1], ca[2], sa);
            Modelo.OKLAB.aSrgb(cb[0], cb[1], cb[2], sb);
            for (int j = 0; j < 3; j++) peorG = Math.max(peorG, (int) Math.round(255 * Math.abs(sa[j] - sb[j])));
        }
        comprueba("Grafo opt-in: mismos aportes que el entero en OKLAB con mezcla LCH (<= 3/255)", base.size() == nat.size() && base.size() > 100 && peorG <= 3, "  n " + base.size() + ", peor " + peorG);
        gr.interpolacionNativa(false);
        for (double[] q : puntos) gr.prepara(Modelo.OKLAB).aporta(q[0], q[1], op, nat2::add);
        comprueba("apagado otra vez, vuelve a los aportes de siempre exactamente", base.equals(nat2), "");

        System.out.printf("%n%d pruebas, %d fallos%n", pruebas, fallos);
        if (fallos > 0) System.exit(1);
    }
}
