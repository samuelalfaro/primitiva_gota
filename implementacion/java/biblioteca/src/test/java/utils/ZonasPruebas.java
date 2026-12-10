package utils;

import java.awt.geom.Rectangle2D;

/** Pruebas de {@link Zonas}: filas y columnas que toca cada geometría, con margen, recortadas a la imagen. */
public class ZonasPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    public static void main(String[] args) {
        // una geometría de 10×6 en (20, 30); imagen de 100×80; margen 2; un píxel por muestra
        Zonas z = new Zonas(new Rectangle2D[] { new Rectangle2D.Double(20, 30, 10, 6) }, 100, 80, 1, 2);
        comprueba("filas: de floor(30-2) a ceil(36+2)", z.yMin() == 28 && z.yMax() == 38, z.yMin() + ".." + z.yMax());
        comprueba("columnas de píxeles: de 18 a 32", z.xMin() == 18 && z.xMax() == 32, z.xMin() + ".." + z.xMax());
        comprueba("toca(k, j) dentro y fuera de las filas", z.toca(0, 28) && z.toca(0, 37) && !z.toca(0, 27) && !z.toca(0, 38), "");
        comprueba("lo(j) y hi(j) de una fila que toca", z.lo(30) == 18 && z.hi(30) == 32, z.lo(30) + ".." + z.hi(30));
        comprueba("lo(j) >= hi(j) en una fila que ninguna toca", z.lo(5) >= z.hi(5), "");

        // con 3 muestras por píxel las columnas van en muestras y los límites en píxeles se redondean hacia fuera
        Zonas z3 = new Zonas(new Rectangle2D[] { new Rectangle2D.Double(20.4, 30, 10.2, 6) }, 100, 80, 3, 2);
        comprueba("n = 3: muestras desde floor((20.4-2)*3) hasta ceil((30.6+2)*3)", z3.desde(0) == 55 && z3.hasta(0) == 98, z3.desde(0) + ".." + z3.hasta(0));
        comprueba("n = 3: columnas de píxeles redondeadas hacia fuera", z3.xMin() == 18 && z3.xMax() == 33, z3.xMin() + ".." + z3.xMax());

        // recorte a la imagen
        Zonas rc = new Zonas(new Rectangle2D[] { new Rectangle2D.Double(-30, -30, 500, 500) }, 100, 80, 2, 2);
        comprueba("una caja mayor que la imagen se recorta a ella",
                rc.yMin() == 0 && rc.yMax() == 80 && rc.xMin() == 0 && rc.xMax() == 100 && rc.desde(0) == 0 && rc.hasta(0) == 200, "");

        // una geometría fuera de la imagen no aporta zona; las demás sí
        Zonas fuera = new Zonas(new Rectangle2D[] { new Rectangle2D.Double(500, 500, 10, 10), new Rectangle2D.Double(10, 10, 5, 5) }, 100, 80, 1, 2);
        comprueba("una geometría fuera de la imagen no toca ninguna fila", !fuera.toca(0, 50) && !fuera.toca(0, 0) && fuera.desde(0) >= fuera.hasta(0), "");
        comprueba("y no ensancha la zona de las demás", fuera.yMin() == 8 && fuera.yMax() == 17 && fuera.xMin() == 8 && fuera.xMax() == 17, "");
        Zonas nada = new Zonas(new Rectangle2D[] { new Rectangle2D.Double(500, 500, 10, 10) }, 100, 80, 1, 2);
        comprueba("si no toca nada, el rango de filas es vacío", nada.yMin() >= nada.yMax(), "");
        comprueba("sin geometrías, también", new Zonas(new Rectangle2D[0], 100, 80, 1, 2).yMin() >= 80, "");

        // dos geometrías: la zona de la fila es la unión de las columnas de las que la tocan
        Zonas dos = new Zonas(new Rectangle2D[] { new Rectangle2D.Double(10, 10, 5, 5), new Rectangle2D.Double(60, 12, 5, 5) }, 100, 80, 1, 2);
        comprueba("fila que tocan las dos: columnas de la unión", dos.lo(13) == 8 && dos.hi(13) == 67, dos.lo(13) + ".." + dos.hi(13));
        comprueba("fila que solo toca la primera: sus columnas", dos.lo(9) == 8 && dos.hi(9) == 17, dos.lo(9) + ".." + dos.hi(9));

        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
