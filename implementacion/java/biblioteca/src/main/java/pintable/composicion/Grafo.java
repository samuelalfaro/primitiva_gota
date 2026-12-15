package pintable.composicion;

import color.Colores;
import color.Combinacion;
import color.Degradado;
import color.Mezcla;
import color.Modelo;
import color.Relleno;
import color.RellenoModelo;
import color.Texturas;
import geometria.coordenadas.Cortes;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import pintable.Aporte;
import geometria.Geometria;
import pintable.Pintable;
import pintable.Preparado;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import geometria.composicion.GeomGrafo;

/**
 * Un {@link GeomGrafo} pintable: la composición de gotas con su estilo (color de los nodos, mezcla, textura). La topología y la
 * geometría las tiene el {@code GeomGrafo} ({@link #geom()}); este lo envuelve, le añade el {@link EstiloGrafo} y lo pinta como
 * {@link Geometria}. {@link Nodo} y {@link Arista} son vistas sobre los del {@code GeomGrafo} que añaden la API de color, de modo
 * que las cadenas {@code g.nodo(x, y, r).color(c).paso(e1, e2)} siguen siendo válidas.
 *
 * <p>Las reglas de composición, tiradores, orden del recorrido y pendiente del radio son las de {@link GeomGrafo}; las del color,
 * las siguientes:
 * <ul>
 *   <li><b>Un único nodo sin aristas</b> es un disco del color del nodo ({@code color(c)} o {@code centro(c)}; sin sectores,
 *       lados ni {@code radio(f)}).</li>
 *   <li><b>Color</b>: cada nodo tiene un color central y colores por <i>sector</i> (cada hueco entre dos ramas); la
 *       gota toma el de su lado normal y el de su lado contra-normal, de modo que el color de contorno es continuo
 *       entre ramas. Las puntas son la media de los colores de los lados: no hay color de extremo.</li>
 *   <li><b>Unión</b>: el color lo da la gota con menor ρ (PLANO).</li>
 * </ul>
 */
public final class Grafo implements Pintable {

    // ---------- Vistas ----------

    /** Sección compartida con su color. Se obtiene con {@link Grafo#nodo(double, double, double)}. */
    public static final class Nodo {
        private final Grafo dueña;
        final GeomGrafo.Nodo n;

        private Nodo(Grafo dueña, GeomGrafo.Nodo n) { this.dueña = dueña; this.n = n; }

        public double x() { return n.x(); }
        public double y() { return n.y(); }
        public double radio() { return n.radio(); }
        int id() { return n.id(); }

        /** El nodo de la parte geométrica. */
        public GeomGrafo.Nodo geom() { return n; }

        /** Ver {@link GeomGrafo.Nodo#paso(GeomGrafo.Arista, GeomGrafo.Arista)}. */
        public Nodo paso(Arista e1, Arista e2) {
            Objects.requireNonNull(e1, "paso: arista nula"); Objects.requireNonNull(e2, "paso: arista nula");
            n.paso(e1.e, e2.e);
            return this;
        }

        /** Color único: centro y todos los sectores. */
        public Nodo color(int argb) { dueña.estilo.nodo(n).color(argb); return cambiaColor(); }

        /** Color del eje de la tira (u = 1/2); por defecto el de {@link #color(int)}. */
        public Nodo centro(int argb) { dueña.estilo.nodo(n).centro(argb); return cambiaColor(); }

        /**
         * Colores de los dos lados de un nodo de grado 2, relativos al avance de la PRIMERA arista que se añadió en
         * él: normal es el lado de N = (Ty, -Tx) y contra el opuesto.
         */
        public Nodo lados(int contra, int normal) { dueña.estilo.nodo(n).lados(contra, normal); return cambiaColor(); }

        /**
         * Un color por sector, en orden de ángulo creciente (atan2, y hacia abajo) de las ramas del nodo: el ángulo es el
         * de la tangente con que sale cada rama, no la dirección al otro nodo. Hace falta un color por rama y la cuenta
         * se comprueba al construir (gotas() o render), cuando ya se sabe qué aristas llegan al nodo: si no cuadra, el
         * error lista las ramas con su ángulo y su nodo vecino. En un nodo de grado 2, {@link #lados(int, int)} evita
         * contar ramas; con un solo color para todo el nodo, {@link #color(int)}.
         */
        public Nodo sectores(int... colores) { dueña.estilo.nodo(n).sectores(colores); return cambiaColor(); }


        /**
         * Misma función de color a los dos lados: va del centro (x = 0) al contorno (x = 1), en cualquier nodo. Sustituye
         * a la mezcla lineal entre el color del centro y el de los lados; en el centro debe valer lo mismo que el color del
         * nodo ({@link #centro(int)}; si no se dio, se toma de la función).
         */
        public Nodo radio(Degradado f) { dueña.estilo.nodo(n).radio(f); return cambiaColor(); }

        /**
         * Una función de color para cada lado, de x = 0 (centro) a x = 1 (contorno), con el mismo criterio de normal y
         * contra que {@link #lados(int, int)}. Solo en nodos de grado 2.
         */
        public Nodo radios(Degradado normal, Degradado contra) {
            dueña.estilo.nodo(n).radios(normal, contra);
            return cambiaColor();
        }

        /**
         * Ajuste de la transición del color del centro al de los lados (0.5 lineal). Por debajo de 0.5 el punto medio de
         * la mezcla queda más cerca del centro y la nervadura se marca; ver {@link Colores.Lateral#conAjuste}.
         *
         * @deprecated Se sustituirá por un {@link Degradado}.
         */
        @Deprecated
        public Nodo ajusteLateral(double s) {
            if (!(s >= 0 && s <= 1)) throw new IllegalArgumentException("ajusteLateral debe estar en [0, 1]");
            dueña.estilo.nodo(n).ajusteLateral = s;
            return cambiaColor();
        }

        /**
         * Ajuste de la mezcla polar normal -> contra en las tapas (0.5 lineal: la punta es la media). Ver
         * {@link Colores.Lateral#conAjusteArco}.
         *
         * @deprecated Se sustituirá por un {@link Degradado}.
         */
        @Deprecated
        public Nodo ajusteArco(double s) {
            if (!(s >= 0 && s <= 1)) throw new IllegalArgumentException("ajusteArco debe estar en [0, 1]");
            dueña.estilo.nodo(n).ajusteArco = s;
            return cambiaColor();
        }

        private Nodo cambiaColor() { dueña.invalidaColor(); return this; }
    }

    /** Gota entre dos nodos, con el color de su eje. Se obtiene con {@link Grafo#arista(Nodo, Nodo)}. */
    public static final class Arista {
        private final Grafo dueña;
        final GeomGrafo.Arista e;

        private Arista(Grafo dueña, GeomGrafo.Arista e) { this.dueña = dueña; this.e = e; }

        /** La arista de la parte geométrica. */
        public GeomGrafo.Arista geom() { return e; }

        public Nodo a() { return dueña.vista(e.a()); }
        public Nodo b() { return dueña.vista(e.b()); }

        /** Ver {@link GeomGrafo.Arista#tiradores}. */
        public Arista tiradores(GeomGota.Vec enA, GeomGota.Vec enB) { e.tiradores(enA, enB); return this; }

        /** Ver {@link GeomGrafo.Arista#altura}. */
        public Arista altura(DoubleUnaryOperator f) { e.altura(f); return this; }

        /**
         * Función de color a lo largo del eje de la gota, del color del centro de {@link #a()} (x = 0) al de {@link #b()}
         * (x = 1); por defecto, la mezcla lineal entre los dos. Debe coincidir con los colores de los centros.
         */
        public Arista espina(Degradado f) { dueña.estilo.espina(e, f); dueña.invalidaColor(); return this; }
    }

    private final GeomGrafo geom = new GeomGrafo();
    private final EstiloGrafo estilo = new EstiloGrafo();
    private final List<Nodo> nodos = new ArrayList<>();
    private final List<Arista> aristas = new ArrayList<>();

    // Lo derivado del color (se rehace si cambia el estilo o la geometría).
    private volatile List<Relleno> rellenos;
    private volatile int versionRellenos = -1;
    private volatile boolean estiloSucio = true;
    private final ConcurrentMap<Opciones, Prep> preps = new ConcurrentHashMap<>();

    /** La parte geométrica. Cualquier cambio que se le haga directamente se refleja al pintar. */
    public GeomGrafo geom() { return geom; }

    Nodo vista(GeomGrafo.Nodo n) { return nodos.get(n.id()); }
    Arista vista(GeomGrafo.Arista e) { return aristas.get(e.id()); }

    // ---------- Construcción ----------

    public Nodo nodo(double x, double y, double radio) {
        Nodo v = new Nodo(this, geom.nodo(x, y, radio));
        nodos.add(v);
        return v;
    }

    public Arista arista(Nodo a, Nodo b) {
        Objects.requireNonNull(a, "a"); Objects.requireNonNull(b, "b");
        if (a.dueña != this || b.dueña != this) throw new IllegalArgumentException("nodo de otra composición");
        Arista v = new Arista(this, geom.arista(a.n, b.n));
        aristas.add(v);
        return v;
    }

    /** Ver {@link GeomGrafo#suavizado(double)}. */
    public Grafo suavizado(double px) { geom.suavizado(px); return this; }
    /** Ver {@link GeomGrafo#ajustarPendientes(boolean)}. */
    public Grafo ajustarPendientes(boolean si) { geom.ajustarPendientes(si); return this; }
    /** Ver {@link GeomGrafo#reparto(GeomGrafo.Reparto)}. */
    public Grafo reparto(GeomGrafo.Reparto r) { geom.reparto(r); return this; }
    /** Ver {@link GeomGrafo#alisar()}. */
    public Grafo alisar() { geom.alisar(); return this; }
    /** Ver {@link GeomGrafo#relajar()}. */
    public Grafo relajar() { geom.relajar(); return this; }
    /** Ver {@link GeomGrafo#relajar(double)}. */
    public Grafo relajar(double minGrados) { geom.relajar(minGrados); return this; }
    /** Metadato de depuración. */
    public Grafo label(String label) { geom.label(label); return this; }
    /** Nivel de esta composición respecto a otras geometrías de un grupo (por defecto 0). No es la altura de las aristas. */
    public Grafo altura(double altura) { geom.altura(altura); return this; }

    /**
     * Opt-in (por defecto {@code false}): al aportar, los colores de los nodos se interpolan <i>en el modelo de la escena</i> (el que pide
     * quien compone) y llegan al {@link Aporte} sin cuantizar a 8 bits ni recortar, en lugar de mezclarse con la {@link #mezcla} en ARGB y
     * convertirse al final. Con esto la {@code mezcla} deja de intervenir al aportar y la interpolación es la del modelo (lineal en
     * SRGB, LINEAL y OKLAB; K/S en KM). No afecta a {@code Plotter.plot(grafo)} ni a las texturas: un relleno con textura se aporta
     * por su ARGB como siempre. Cambiarlo no reconstruye nada.
     */
    public Grafo interpolacionNativa(boolean si) { estilo.nativa = si; return this; }

    /** Mezcla de color (por defecto LCH). Ojo: el arco corto del tono puede dejar un salto con tonos opuestos. */
    public Grafo mezcla(Mezcla m) { estilo.mezcla = Objects.requireNonNull(m, "mezcla"); invalidaColor(); return this; }

    /**
     * Pinta con una textura en lugar del color lateral: cada arista es una tira (u a lo ancho, v a lo largo, tapas de
     * semidisco). El color lo pone, como en el color lateral, la gota de menor ρ en cada píxel, así que las tapas de los
     * nodos compartidos desaparecen y solo quedan las de los extremos libres. Se queda configurada hasta {@link #sinTextura()}.
     */
    public Grafo textura(Texturas.Textura tex) {
        estilo.textura(tex, null, 0xFF000000); preps.clear(); return this;
    }

    /**
     * Textura combinada en una sola pasada con el color lateral de cada gota (Cf), al estilo de glTexEnv
     * ({@link Combinacion.Modo}). La gota que manda en cada píxel es la misma que con el color solo y la cobertura del borde se
     * aplica una vez. Con REPLACE da lo mismo que {@link #textura(Texturas.Textura)}.
     */
    public Grafo textura(Texturas.Textura tex, Combinacion.Modo m) { return textura(tex, m, 0xFF000000); }

    /** Igual, con el color de entorno Ce de BLEND (su alfa se ignora). */
    public Grafo textura(Texturas.Textura tex, Combinacion.Modo m, int entorno) {
        estilo.textura(tex, Objects.requireNonNull(m, "modo"), entorno);
        preps.clear();
        return this;
    }

    /** Vuelve al color lateral de los nodos. */
    public Grafo sinTextura() { estilo.sinTextura(); preps.clear(); return this; }

    // ---------- Consulta (geometría delegada) ----------

    public List<Nodo> nodos() { return Collections.unmodifiableList(nodos); }
    public List<Arista> aristas() { return Collections.unmodifiableList(aristas); }
    public int grado(Nodo n) { return geom.grado(n.n); }
    public boolean invertida(Arista e) { return g().invertida(e.e); }
    public List<GeomGota> gotas() { return g().gotas(); }
    public GeomGota gota(Arista e) { return g().gota(e.e); }
    public boolean contiene(double x, double y) { return g().contiene(x, y); }
    public double sdf(double x, double y) { return g().sdf(x, y); }
    public double quiebro(Nodo n) { return g().quiebro(n.n); }
    public double orden(Nodo n) { return g().orden(n.n); }
    public boolean cierra(Arista e) { return g().cierra(e.e); }
    public Cortes cortes(Arista e, Opciones op) { return g().cortes(e.e, op); }
    public List<Arista> rigidas() { return vistas(g().rigidas()); }
    public List<Arista> plegadas() { return vistas(g().plegadas()); }
    /** Ver {@link GeomGrafo#impacto(double, double, Opciones)}; el resultado es de la parte geométrica. */
    public GeomGrafo.Impacto impacto(double x, double y, Opciones op) { return g().impacto(x, y, op); }
    public GeomGrafo.Impacto impacto(double x, double y, Opciones op, GeomGrafo.Reparto reparto) { return g().impacto(x, y, op, reparto); }
    public List<GeomGrafo.Rama> ramas(Nodo n) { return geom.ramas(n.n); }

    /** La geometría, tras construirlo todo (también valida el estilo, como antes de la división). */
    private GeomGrafo g() { construye(); return geom; }

    private List<Arista> vistas(List<GeomGrafo.Arista> es) {
        List<Arista> r = new ArrayList<>(es.size());
        for (GeomGrafo.Arista e : es) r.add(vista(e));
        return r;
    }

    // ---------- Geometria ----------

    @Override public Rectangle2D bounds() { return g().bounds(); }
    @Override public Shape silueta() { return g().silueta(); }
    @Override public String label() { return geom.label(); }
    @Override public double altura() { return geom.altura(); }
    @Override public boolean alturaUnica() { return true; }
    @Override public List<GeomGota> caminos() { return g().gotas(); }

    /**
     * Comprueba la geometría y el estilo (conexión, lazos sin tiradores, alturas por nodo, disco, sectores por rama...) y deja
     * todo construido: lo que {@link #bounds()} o el pintado harían de forma perezosa, pero ahora a voluntad, antes de pintar.
     * Si falla, lanza {@link IllegalStateException} y lo repite hasta que se corrija.
     */
    @Override public void valida() { construye(); }

    /** El color no cambia la geometría: solo hay que rehacer los rellenos y lo preparado con ellos. */
    private void invalidaColor() { estiloSucio = true; preps.clear(); }

    /**
     * Construye la geometría y rehace los rellenos si cambió algo desde la última vez. Solo uno construye; si el estilo es
     * incorrecto, la geometría se conserva, sigue sucio y la siguiente consulta repite el fallo.
     */
    private void construye() {
        geom.construye();
        if (!estiloSucio && versionRellenos == geom.version()) return;
        synchronized (this) {
            final int v = geom.version();
            if (!estiloSucio && versionRellenos == v) return;
            final List<GeomGota> gotas = geom.gotas();
            List<Relleno> nuevos;
            if (geom.aristas().isEmpty()) {
                GeomGrafo.Nodo n = geom.nodos().get(0);
                estilo.validaDisco(n);
                nuevos = new ArrayList<>(List.of(estilo.disco(n)));
            } else {
                boolean[] inv = new boolean[gotas.size()];
                for (GeomGrafo.Arista e : geom.aristas()) inv[e.id()] = geom.invertida(e);
                nuevos = estilo.laterales(geom, inv);
            }
            preps.clear();
            rellenos = nuevos;
            versionRellenos = v;
            estiloSucio = false;
        }
    }

    private List<Relleno> rellenosPintado() { return estilo.pintado(rellenos); }

    /**
     * Lo prepara para el modelo de quien compone: un aporte por píxel, la gota que manda, con el color lateral de los nodos y la
     * cobertura de la unión. Es lo que pinta {@code Plotter.plot(grafo, op)}, con la {@link #textura(Texturas.Textura) textura} si
     * la hay. Con {@link #interpolacionNativa(boolean)} los colores se interpolan en el modelo; si no, se convierte el ARGB.
     */
    @Override public Preparado prepara(Modelo modelo) {
        return (x, y, op, out) -> {
            construye();
            final Prep pr = preps.computeIfAbsent(op, o -> prepara(rellenosPintado(), o));
            GeomGrafo.Impacto impacto = geom.impacto(x, y, pr.ops());
            if (impacto == null) return;
            final int k = impacto.arista() == null ? 0 : impacto.arista().id();
            final Relleno r = pr.rel().get(k);
            if (estilo.nativa && r instanceof RellenoModelo rm) {
                final double[] c = new double[4];
                rm.aporte(impacto.punto(), modelo, c);
                out.accept(new Aporte((float) c[0], (float) c[1], (float) c[2], (float) c[3], impacto.cobertura(), impacto.altura()));
                return;
            }
            out.accept(Aporte.de(modelo, r.argb(impacto.punto()), impacto.cobertura(), impacto.altura()));
        };
    }

    /** Opciones de cada gota y relleno de cada gota ligado a ellas, para unas opciones de pintado. */
    private record Prep(Opciones[] ops, List<Relleno> rel) {}

    private Prep prepara(List<Relleno> rellenos, Opciones op) {
        final List<GeomGota> gotas = geom.gotas();
        final Opciones[] ops = geom.opciones(op);
        final List<Relleno> rel = new ArrayList<>();
        for (int i = 0; i < gotas.size(); i++) rel.add(rellenos.get(i).para(gotas.get(i), ops[i]));
        return new Prep(ops, rel);
    }
}
