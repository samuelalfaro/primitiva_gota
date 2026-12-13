package geometria;

import color.Modelo;
import coordenadas.Opciones;
import forma.Camino;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Varias geometrías sin relación topológica (gotas con relleno, grafos u otros grupos) que se pintan juntas. No hay
 * orden de pintado entre ellas: en cada píxel se juntan los aportes de todas y se componen de abajo a arriba por su
 * {@link Aporte#altura() altura}; con la misma altura va debajo la que se añadió antes (y, dentro de una geometría,
 * su orden de siempre). Así una composición puede quedar por encima de otra sin depender de cuál se pinta primero.
 * <p>
 * La {@link #altura() altura} del grupo se suma a la de todos los aportes de sus hijos, como un desplazamiento: sube o
 * baja el grupo entero respecto a lo que lo rodea. Un grupo no puede contenerse a sí mismo, ni directa ni indirectamente.
 */
public final class Grupo implements Geometria {
    private final List<Geometria> hijos = new ArrayList<>();
    private String label;
    private double altura = 0;

    public Grupo() {}

    public Grupo(Geometria... hijos) {
        for (Geometria g : hijos) anade(g);
    }

    /** Añade una geometría al grupo. */
    public Grupo anade(Geometria g) {
        Objects.requireNonNull(g, "geometria");
        if (contiene(g, this)) throw new IllegalArgumentException("un grupo no puede contenerse a sí mismo");
        hijos.add(g);
        return this;
    }

    private static boolean contiene(Geometria g, Grupo buscado) {
        if (g == buscado) return true;
        if (g instanceof Grupo gr) for (Geometria h : gr.hijos) if (contiene(h, buscado)) return true;
        return false;
    }

    /** Entra en el grupo, visita los hijos en el orden en que se añadieron (salvo que {@code entra} devuelva false) y sale. */
    @Override public void acepta(Visitante v) {
        if (v.entra(this)) for (Geometria g : hijos) g.acepta(v);
        v.sale(this);
    }

    /** Los caminos de todos los hijos, en orden. */
    @Override public List<Camino> caminos() {
        List<Camino> r = new ArrayList<>();
        for (Geometria g : hijos) r.addAll(g.caminos());
        return r;
    }

    /** Valida todos los miembros, en orden; el primer fallo se propaga. */
    @Override public void valida() { for (Geometria g : hijos) g.valida(); }

    /** Un grupo nunca es hoja, aunque esté vacío. */
    @Override public boolean esHoja() { return false; }

    @Override public int nHijos() { return hijos.size(); }

    /** Unión de los límites de las geometrías; un grupo vacío tiene límites vacíos. */
    @Override public Rectangle2D bounds() {
        Rectangle2D.Double r = null;
        for (Geometria g : hijos) {
            Rectangle2D b = g.bounds();
            if (r == null) r = new Rectangle2D.Double(b.getX(), b.getY(), b.getWidth(), b.getHeight());
            else r.add(b);
        }
        return r != null ? r : new Rectangle2D.Double();
    }

    /** Unión de las siluetas de las geometrías. */
    @Override public Shape silueta() {
        Area a = new Area();
        for (Geometria g : hijos) a.add(new Area(g.silueta()));
        return a;
    }

    @Override public String label() { return label; }

    /** Metadato de depuración. */
    public Grupo label(String label) { this.label = label; return this; }

    @Override public double altura() { return altura; }

    /** Desplazamiento de altura de todo el grupo (por defecto 0). */
    public Grupo altura(double altura) {
        if (!Double.isFinite(altura)) throw new IllegalArgumentException("altura no válida");
        this.altura = altura;
        return this;
    }

    private static final Comparator<Aporte> POR_ALTURA = Comparator.comparingDouble(Aporte::altura);

    /**
     * El orden de los hijos por altura, válido mientras haya los mismos hijos y con las mismas alturas ({@code alturas}, en el orden
     * de añadido). {@code ordenados} es {@code null} si algún hijo no tiene altura única. Inmutable.
     */
    private record Orden(double[] alturas, Geometria[] ordenados) {}
    private volatile Orden orden;

    /**
     * El orden estable de los hijos por altura, o {@code null} si algún hijo no tiene {@link Geometria#alturaUnica() altura única}
     * (un grupo anidado, por ejemplo): entonces hay que ordenar los aportes en cada punto. Se calcula una vez y se rehace solo si
     * se añadió un hijo o cambió la altura de alguno, lo que se comprueba sin reservar memoria.
     */
    private Geometria[] hijosOrdenados() {
        Orden o = orden;
        if (o == null || !vigente(o)) o = reordena();
        return o.ordenados;
    }

    private boolean vigente(Orden o) {
        final int n = hijos.size();
        if (o.alturas.length != n) return false;
        for (int i = 0; i < n; i++) if (Double.compare(hijos.get(i).altura(), o.alturas[i]) != 0) return false;
        return true;
    }

    private synchronized Orden reordena() {
        final int n = hijos.size();
        double[] alturas = new double[n];
        boolean unicos = true;
        for (int i = 0; i < n; i++) { Geometria g = hijos.get(i); alturas[i] = g.altura(); unicos &= g.alturaUnica(); }
        Orden o = new Orden(alturas, unicos ? ordenaPorAltura(hijos, alturas) : null);
        orden = o;
        return o;
    }

    private static Geometria[] ordenaPorAltura(List<Geometria> hijos, double[] alturas) {
        Integer[] idx = new Integer[alturas.length];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        java.util.Arrays.sort(idx, (p, q) -> Double.compare(alturas[p], alturas[q]));      // estable: a igual altura, el orden de añadido
        Geometria[] r = new Geometria[idx.length];
        for (int i = 0; i < r.length; i++) r[i] = hijos.get(idx[i]);
        return r;
    }

    /**
     * Los aportes de todas las geometrías, de abajo a arriba por la altura de su {@link Aporte} (la de la geometría desplazada
     * por la de este grupo; no la de las aristas de un {@code Grafo}, ver {@link Aporte}). Orden estable: a igual altura, el
     * de añadido y emisión. Si todos los hijos tienen altura única se ordenan ellos una vez y los aportes salen ya ordenados,
     * sin lista ni ordenación por punto; si no (un grupo anidado, una geometría que no lo declara) se ordenan los aportes.
     */
    @Override public void aporta(double x, double y, Opciones op, Modelo modelo, Consumer<Aporte> out) {
        final Geometria[] ord = hijosOrdenados();
        if (ord != null) {
            for (Geometria g : ord) g.aporta(x, y, op, modelo, t -> out.accept(t.sube(altura)));
            return;
        }
        final List<Aporte> ts = new ArrayList<>();
        for (Geometria g : hijos) g.aporta(x, y, op, modelo, t -> ts.add(t.sube(altura)));
        if (ts.size() > 1) ts.sort(POR_ALTURA);         // List.sort es estable
        for (Aporte t : ts) out.accept(t);
    }
}
