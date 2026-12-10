package pintado;

import color.Modelo;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import geometria.Aporte;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/** Pruebas de {@link Pigmento#gota}: una Geometria que entrega sus pigmentos (Oklab) en el modelo que se le pide. */
public class PigmentoPruebas {
    static int pruebas = 0, fallos = 0;

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    static List<Aporte> en(pintado.Pigmento.Degradado d, double x, double y, Modelo m) {
        Gota g = Gota.lineal(new Point2D.Double(50, 50), 20, new Point2D.Double(120, 50), 20, Perfil.recto());
        var geo = Pigmento.gota(g, d, d, d, d, 2.5);
        List<Aporte> r = new ArrayList<>();
        geo.aporta(x, y, Opciones.POR_DEFECTO, m, r::add);
        return r;
    }

    public static void main(String[] args) {
        final Pigmento p = new Pigmento(0.6, 0.1, -0.05, 0.5);
        final Pigmento.Degradado d = x -> p;

        var ok = en(d, 85, 50, Modelo.OKLAB);
        comprueba("en el centro hay un aporte, con su cobertura completa", ok.size() == 1 && ok.get(0).cobertura() == 1.0, ok.size() + "");
        comprueba("OKLAB: los componentes son los del pigmento, sin conversión", ok.get(0).c0() == 0.6f && ok.get(0).c1() == 0.1f && ok.get(0).c2() == -0.05f, "");
        comprueba("la opacidad es la del pigmento y la altura la de la gota", ok.get(0).opacidad() == 0.5f && ok.get(0).altura() == 2.5, "");

        double[] s = new double[3];
        Modelo.SRGB.desde(Modelo.OKLAB, 0.6, 0.1, -0.05, s);
        var rgb = en(d, 85, 50, Modelo.SRGB);
        comprueba("SRGB: el mismo pigmento convertido por Modelo.desde",
                Math.abs(rgb.get(0).c0() - s[0]) < 1e-6 && Math.abs(rgb.get(0).c1() - s[1]) < 1e-6 && Math.abs(rgb.get(0).c2() - s[2]) < 1e-6, "");

        comprueba("fuera de la gota no aporta nada", en(d, 400, 400, Modelo.OKLAB).isEmpty(), "");

        // la mezcla de dos pigmentos a lo largo de la gota: en el borde de las tapas entra el contra
        final Pigmento q = new Pigmento(0.3, -0.05, 0.1, 1.0);
        var geo = Pigmento.gota(Gota.lineal(new Point2D.Double(50, 50), 20, new Point2D.Double(120, 50), 20, Perfil.recto()), x -> p, x -> q, x -> p, x -> q, 0);
        comprueba("una Geometria completa: bounds, silueta y caminos", geo.bounds().getWidth() > 70 && geo.silueta() != null && geo.caminos().size() == 1, "");
        comprueba("la altura de la geometría es la dada", geo.altura() == 0, "");

        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
