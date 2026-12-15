package pintable;

import color.Modelo;
import geometria.coordenadas.Opciones;
import geometria.forma.Camino;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import geometria.Visitante;

/**
 * Varios pintables (gotas con relleno, grafos u otros grupos) sin relación topológica (gotas con relleno, grafos u otros grupos) que se pintan juntas. No hay
 * orden de pintado entre ellas: en cada píxel se juntan los aportes de todas y se componen de abajo a arriba por su
 * {@link Aporte#altura() altura}; con la misma altura va debajo la que se añadió antes (y, dentro de una geometría,
 * su orden de siempre). Así una composición puede quedar por encima de otra sin depender de cuál se pinta primero.
 * <p>
 * La {@link #altura() altura} del grupo se suma a la de todos los aportes de sus hijos, como un desplazamiento: sube o
 * baja el grupo entero respecto a lo que lo rodea. Un grupo no puede contenerse a sí mismo, ni directa ni indirectamente.
 */
public final class Grupo implements Pintable {
    private final List<Pintable> hijos = new ArrayList<>();
    private String label;
    private double altura = 0;

    public Grupo() {}

    public Grupo(Pintable... hijos) {
        for (Pintable g : hijos) anade(g);
    }

    /** Añade una geometría al grupo. */
    public Grupo anade(Pintable g) {
        Objects.requireNonNull(g, "geometria");
        if (contiene(g, this)) throw new IllegalArgumentException("un grupo no puede contenerse a sí mismo");
        hijos.add(g);
        return this;
    }

    private static boolean contiene(Pintable g, Grupo buscado) {
        if (g == buscado) return true;
        if (g instanceof Grupo gr) for (Pintable h : gr.hijos) if (contiene(h, buscado)) return true;
        return false;
    }

    /** Entra en el grupo, visita los hijos en el orden en que se añadieron (salvo que {@code entra} devuelva false) y sale. */
    @Override public void acepta(Visitante v) {
        if (v.entra(this)) for (Pintable g : hijos) g.acepta(v);
        v.sale(this);
    }

    /** Los caminos de todos los hijos, en orden. */
    @Override public List<Camino> caminos() {
        List<Camino> r = new ArrayList<>();
        for (Pintable g : hijos) r.addAll(g.caminos());
        return r;
    }

    /** Valida todos los miembros, en orden; el primer fallo se propaga. */
    @Override public void valida() { for (Pintable g : hijos) g.valida(); }

    /** Un grupo nunca es hoja, aunque esté vacío. */
    @Override public boolean esHoja() { return false; }

    @Override public int nHijos() { return hijos.size(); }

    /** Unión de los límites de las geometrías; un grupo vacío tiene límites vacíos. */
    @Override public Rectangle2D bounds() {
        Rectangle2D.Double r = null;
        for (Pintable g : hijos) {
            Rectangle2D b = g.bounds();
            if (r == null) r = new Rectangle2D.Double(b.getX(), b.getY(), b.getWidth(), b.getHeight());
            else r.add(b);
        }
        return r != null ? r : new Rectangle2D.Double();
    }

    /** Unión de las siluetas de las geometrías. */
    @Override public Shape silueta() {
        Area a = new Area();
        for (Pintable g : hijos) a.add(new Area(g.silueta()));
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
     * Prepara los hijos que hay ahora para {@code modelo}. Los aportes salen de abajo a arriba por la altura de su {@link Aporte}
     * (la de la geometría desplazada por la de este grupo; no la de las aristas de un {@code Grafo}, ver {@link Aporte}). Orden
     * estable: a igual altura, el de añadido y emisión. Si todos los hijos tienen altura única se ordenan ellos una vez y los
     * aportes salen ya ordenados, sin lista ni ordenación por punto; si no (un grupo anidado, una geometría que no lo declara) se
     * ordenan los aportes. Las alturas se vuelven a comprobar en cada consulta (sin reservar memoria), no solo al preparar.
     */
    @Override public Preparado prepara(Modelo modelo) {
        final Pintable[] hs = hijos.toArray(new Pintable[0]);
        final Preparado[] ps = new Preparado[hs.length];
        for (int i = 0; i < hs.length; i++) ps[i] = hs[i].prepara(modelo);
        return new PreparadoGrupo(hs, ps, altura);
    }

    private static final class PreparadoGrupo implements Preparado {
        /** Orden de los hijos por altura, válido mientras tengan las mismas alturas ({@code alturas}, en el orden de añadido). {@code indices} es {@code null} si algún hijo no tiene altura única. */
        private record Orden(double[] alturas, int[] indices) {}

        private final Pintable[] hijos;
        private final Preparado[] preparados;
        private final double altura;
        private volatile Orden orden;

        PreparadoGrupo(Pintable[] hijos, Preparado[] preparados, double altura) {
            this.hijos = hijos; this.preparados = preparados; this.altura = altura;
        }

        private int[] hijosOrdenados() {
            Orden o = orden;
            if (o == null || !vigente(o)) o = reordena();
            return o.indices;
        }

        private boolean vigente(Orden o) {
            final int n = hijos.length;
            if (o.alturas.length != n) return false;
            for (int i = 0; i < n; i++) if (Double.compare(hijos[i].altura(), o.alturas[i]) != 0) return false;
            return true;
        }

        private synchronized Orden reordena() {
            final int n = hijos.length;
            final double[] alturas = new double[n];
            boolean unicos = true;
            for (int i = 0; i < n; i++) { alturas[i] = hijos[i].altura(); unicos &= hijos[i].alturaUnica(); }
            int[] indices = null;
            if (unicos) {
                Integer[] idx = new Integer[n];
                for (int i = 0; i < n; i++) idx[i] = i;
                java.util.Arrays.sort(idx, (p, q) -> Double.compare(alturas[p], alturas[q]));      // estable: a igual altura, el orden de añadido
                indices = new int[n];
                for (int i = 0; i < n; i++) indices[i] = idx[i];
            }
            Orden o = new Orden(alturas, indices);
            orden = o;
            return o;
        }

        @Override public void aporta(double x, double y, Opciones op, Consumer<Aporte> out) {
            final int[] ord = hijosOrdenados();
            if (ord != null) {
                for (int k : ord) preparados[k].aporta(x, y, op, t -> out.accept(t.sube(altura)));
                return;
            }
            final List<Aporte> ts = new ArrayList<>();
            for (Preparado p : preparados) p.aporta(x, y, op, t -> ts.add(t.sube(altura)));
            if (ts.size() > 1) ts.sort(POR_ALTURA);         // List.sort es estable
            for (Aporte t : ts) out.accept(t);
        }
    }
}
