package pintable.composicion;

import color.Modelo;
import color.Relleno;
import geometria.coordenadas.Contorno;
import geometria.coordenadas.Coordenadas;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import pintable.Pintable;
import pintable.Preparado;
import pintable.Aporte;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Consumer;
import java.util.List;

/**
 * Una {@link GeomGota} con su {@link Relleno}: la gota sola solo guarda parámetros y no se puede pintar, esta sí.
 * Los aportes de cada píxel salen de las capas que da el solape de las opciones ({@code PLANO}: una; {@code TRAZO}: una por
 * pasada del camino), con el color que el relleno da a su punto.
 */
public final class Gota implements Pintable {
    private final GeomGota gota;
    private final Relleno relleno;
    private final double altura;
    private final String label;
    private final ConcurrentMap<Opciones, Relleno> rellenos = new ConcurrentHashMap<>();   // el relleno depende de las opciones

    private Gota(GeomGota gota, Relleno relleno, double altura, String label) {
        this.gota = java.util.Objects.requireNonNull(gota, "gota");
        this.relleno = java.util.Objects.requireNonNull(relleno, "relleno");
        this.altura = altura;
        this.label = label;
    }

    public static Gota de(GeomGota gota, Relleno relleno) { return new Gota(gota, relleno, 0, null); }

    public Gota conAltura(double altura) { return new Gota(gota, relleno, altura, label); }

    public Gota conLabel(String label) { return new Gota(gota, relleno, altura, label); }

    public GeomGota gota() { return gota; }

    @Override public List<GeomGota> caminos() { return List.of(gota); }

    @Override public Rectangle2D bounds() { return gota.bounds(); }

    /** El contorno de la gota: los tramos de su silueta que dibuja el modo alambre. */
    @Override public Shape silueta() {
        Shape borde = Contorno.de(gota).borde();
        return borde != null ? borde : new Path2D.Double();
    }

    @Override public String label() { return label; }

    @Override public double altura() { return altura; }
    @Override public boolean alturaUnica() { return true; }

    @Override public Preparado prepara(Modelo modelo) {
        return (x, y, op, out) -> {
            final Relleno rel = rellenos.computeIfAbsent(op, o -> relleno.para(gota, o));
            op.solape().capas(gota, Coordenadas.de(gota, op), x, y,
                    capa -> out.accept(Aporte.de(modelo, rel.argb(capa.punto()), capa.cobertura(), altura)));
        };
    }
}
