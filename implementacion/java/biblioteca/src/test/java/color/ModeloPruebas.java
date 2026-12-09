package color;

import geometria.Aporte;

/** Pruebas de {@link Modelo} y del puente {@link Aporte#de}: conversiones, ida y vuelta, recorte y sube. */
public class ModeloPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    static boolean cerca(double a, double b, double eps) { return Math.abs(a - b) <= eps; }

    public static void main(String[] args) {
        final double[] o = new double[3];
        final int argb = 0x80204080;                                     // alfa 128, r 32, g 64, b 128

        Modelo.SRGB.desdeArgb(argb, o);
        comprueba("SRGB: los componentes son canal / 255", cerca(o[0], 32 / 255.0, 1e-12) && cerca(o[1], 64 / 255.0, 1e-12) && cerca(o[2], 128 / 255.0, 1e-12), "");

        Modelo.LINEAL.desdeArgb(argb, o);
        comprueba("LINEAL: el sRGB decodificado", cerca(o[2], Oklab.lin(128 / 255.0), 1e-12), "");
        double[] km = new double[3];
        Modelo.KM.desdeArgb(argb, km);
        comprueba("KM guarda RGB lineal, como LINEAL", cerca(km[0], o[0], 0) && cerca(km[1], o[1], 0) && cerca(km[2], o[2], 0), "");

        Modelo.OKLAB.desdeArgb(argb, o);
        double[] ok = Oklab.desdeSrgb(argb);
        comprueba("OKLAB: coincide con Oklab.desdeSrgb", cerca(o[0], ok[0], 0) && cerca(o[1], ok[1], 0) && cerca(o[2], ok[2], 0), "");

        // ida y vuelta por todos los modelos: sRGB → modelo → sRGB
        for (Modelo m : Modelo.values()) {
            m.desdeArgb(argb, o);
            double[] s = new double[3];
            m.aSrgb(o[0], o[1], o[2], s);
            comprueba("ida y vuelta " + m + ": vuelve al sRGB de partida",
                    cerca(s[0], 32 / 255.0, 1e-6) && cerca(s[1], 64 / 255.0, 1e-6) && cerca(s[2], 128 / 255.0, 1e-6), "");   // las constantes de Oklab (10 cifras) no son inversas exactas
        }

        // desde: cambio de modelo, con identidad y con paso por lineal
        double[] a = new double[3], b = new double[3];
        Modelo.OKLAB.desdeArgb(argb, a);
        Modelo.SRGB.desde(Modelo.OKLAB, a[0], a[1], a[2], b);
        comprueba("desde OKLAB a SRGB", cerca(b[0], 32 / 255.0, 1e-6) && cerca(b[2], 128 / 255.0, 1e-6), "");
        Modelo.OKLAB.desde(Modelo.OKLAB, 0.5, 0.1, -0.2, b);
        comprueba("desde el mismo modelo: identidad exacta", b[0] == 0.5 && b[1] == 0.1 && b[2] == -0.2, "");
        Modelo.LINEAL.desde(Modelo.KM, 0.2, 0.3, 0.4, b);
        comprueba("LINEAL y KM comparten representación", b[0] == 0.2 && b[1] == 0.3 && b[2] == 0.4, "");

        // fuera de gamut: viaja sin recortar y solo se recorta al volcar
        Modelo.OKLAB.aLineal(0.9, 0.3, 0.2, o);
        boolean fuera = o[0] > 1 || o[1] < 0 || o[2] < 0;
        double[] s = new double[3];
        Modelo.OKLAB.aSrgb(0.9, 0.3, 0.2, s);
        comprueba("fuera de gamut: aLineal no recorta, aSrgb sí", fuera && s[0] >= 0 && s[0] <= 1 && s[1] >= 0 && s[1] <= 1 && s[2] >= 0 && s[2] <= 1, "");
        double[] neg = new double[3];
        Modelo.SRGB.aLineal(-0.2, 0.5, 1.2, neg);
        double[] ida = new double[3];
        Modelo.SRGB.desdeLineal(neg[0], neg[1], neg[2], ida);
        comprueba("SRGB: la codificación extendida es simétrica para negativos", neg[0] < 0 && cerca(ida[0], -0.2, 1e-9) && cerca(ida[2], 1.2, 1e-9), "");

        // Aporte.de: el alfa pasa a opacidad, la cobertura y la altura se conservan
        Aporte t = Aporte.de(Modelo.SRGB, argb, 0.25, 3.5);
        comprueba("Aporte.de: opacidad = alfa / 255", cerca(t.opacidad(), 128 / 255.0, 1e-7), "");
        comprueba("Aporte.de: componentes en el modelo pedido", cerca(t.c0(), 32 / 255.0, 1e-7) && cerca(t.c2(), 128 / 255.0, 1e-7), "");
        comprueba("Aporte.de: cobertura y altura tal cual", t.cobertura() == 0.25 && t.altura() == 3.5, "");
        Aporte u = t.sube(2);
        comprueba("sube desplaza solo la altura", u.altura() == 5.5 && u.c0() == t.c0() && u.cobertura() == t.cobertura() && t.sube(0) == t, "");

        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
