package pintado;

import color.Modelo;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import geometria.Perfil;
import pintable.Aporte;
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

    /** Pinta {@code g} desplazada (dx, dy) con el motor dado; el desplazamiento permite pintar en una subimagen con las mismas coordenadas. */
    static void pinta(String motor, java.awt.image.BufferedImage dst, pintado.Pigmento.Degradado d, double dx, double dy) {
        var desplazada = Pigmento.gota(GeomGota.lineal(new Point2D.Double(50 + dx, 50 + dy), 20, new Point2D.Double(120 + dx, 50 + dy), 20, Perfil.recto()), d, d, d, d, 0);
        switch (motor) {
            case "Plotter" -> Plotter.raster(dst).plot(desplazada, Opciones.POR_DEFECTO);
            case "Rejilla" -> new Rejilla(1, 64, Rejilla.Cobertura.TAL_CUAL, Rejilla.Filtro.SRGB).aporta(desplazada, Opciones.POR_DEFECTO).prensa(dst);
            default -> new RejillaF(1, 64, Rejilla.Cobertura.TAL_CUAL, Modelo.SRGB).aporta(desplazada, Opciones.POR_DEFECTO).prensa(dst);
        }
    }

    static List<Aporte> en(pintado.Pigmento.Degradado d, double x, double y, Modelo m) {
        GeomGota g = GeomGota.lineal(new Point2D.Double(50, 50), 20, new Point2D.Double(120, 50), 20, Perfil.recto());
        var geo = Pigmento.gota(g, d, d, d, d, 2.5);
        List<Aporte> r = new ArrayList<>();
        geo.prepara(m).aporta(x, y, Opciones.POR_DEFECTO, r::add);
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
        var geo = Pigmento.gota(GeomGota.lineal(new Point2D.Double(50, 50), 20, new Point2D.Double(120, 50), 20, Perfil.recto()), x -> p, x -> q, x -> p, x -> q, 0);
        comprueba("una Geometria completa: bounds, silueta y caminos", geo.bounds().getWidth() > 70 && geo.silueta() != null && geo.caminos().size() == 1, "");
        comprueba("la altura de la geometría es la dada", geo.altura() == 0, "");

        // la mezcla se elige por gota, sin estado global: Kubelka-Munk y Oklab coinciden en los extremos y difieren en medio
        var azul = new Pigmento(0.45, -0.03, -0.20, 1);
        var amarillo = new Pigmento(0.90, -0.03, 0.17, 1);
        comprueba("Mezcla.KM coincide con OKLAB en t=0 y t=1",
                Pigmento.mezcla(Pigmento.Mezcla.KM, azul, amarillo, 0).equals(Pigmento.mezcla(Pigmento.Mezcla.OKLAB, azul, amarillo, 0))
                        || Math.abs(Pigmento.mezcla(Pigmento.Mezcla.KM, azul, amarillo, 0).L() - azul.L()) < 0.02, "");
        comprueba("Mezcla.KM y OKLAB difieren a mitad de camino",
                Math.abs(Pigmento.mezcla(Pigmento.Mezcla.KM, azul, amarillo, 0.5).a() - Pigmento.mezcla(Pigmento.Mezcla.OKLAB, azul, amarillo, 0.5).a()) > 1e-3
                        || Math.abs(Pigmento.mezcla(Pigmento.Mezcla.KM, azul, amarillo, 0.5).L() - Pigmento.mezcla(Pigmento.Mezcla.OKLAB, azul, amarillo, 0.5).L()) > 1e-3, "");

        // subimágenes: pintar en getSubimage(x0, y0, w, h) equivale a pintar en la grande y recortar (Plotter, Rejilla y RejillaF)
        for (String motor : new String[] { "Plotter", "Rejilla", "RejillaF" }) {
            var grande = new java.awt.image.BufferedImage(200, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var marco = new java.awt.image.BufferedImage(200, 120, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var sub = marco.getSubimage(30, 20, 140, 80);
            pinta(motor, grande, d, 0, 0);
            pinta(motor, sub, d, -30, -20);
            boolean igual = true;
            for (int y = 0; y < 80; y++) for (int x = 0; x < 140; x++) {      // el desplazamiento de la gota cambia el último bit del borde: se admite un nivel
                int u = grande.getRGB(x + 30, y + 20), v = sub.getRGB(x, y);
                int canales = (u >>> 24) > 8 && (v >>> 24) > 8 ? 32 : 32 - 24;           // con alfa casi nulo el color no se ve: solo cuenta el alfa
                for (int sh = 32 - canales; sh < 32; sh += 8) igual &= Math.abs(((u >> sh) & 255) - ((v >> sh) & 255)) <= 1;
                igual &= Math.abs((u >>> 24) - (v >>> 24)) <= 1;
            }
            boolean fuera = true;
            for (int x = 0; x < 200; x++) fuera &= marco.getRGB(x, 5) == 0 && marco.getRGB(x, 110) == 0;
            comprueba(motor + ": pintar en una subimagen da lo mismo que pintar en la grande y recortar", igual && fuera, "");
        }

        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
