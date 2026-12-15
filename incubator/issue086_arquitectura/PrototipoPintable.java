package issue086_arquitectura;

import color.Modelo;
import color.Relleno;
import color.Colores;
import color.Combinacion;
import color.Degradado;
import color.Mezcla;
import color.Texturas;
import coordenadas.Contorno;
import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.GeomGota;
import geometria.Aporte;
import geometria.Geometria;
import geometria.composicion.GeomGrafo;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.IdentityHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** Contratos de exploración: no forman parte de la biblioteca. */
public final class PrototipoPintable {
    private PrototipoPintable() {}

    /** Vista geométrica sin color ni compositor. */
    public interface Forma {
        Rectangle2D bounds();
        Shape silueta();
        boolean contiene(double x, double y);
    }

    /** Un fragmento de color canónico ARGB antes de elegir el modelo de composición. */
    public record Muestra(int argb, double cobertura, double altura) {}

    /** Un pintable ya preparado para el modelo de una escena: aporta directamente en ese modelo. */
    @FunctionalInterface
    public interface Preparado {
        void aporta(double x, double y, Opciones opciones, Consumer<Aporte> salida);
    }

    /** Capacidad de emitir fragmentos pintables; deliberadamente no recibe un modelo de color. */
    public interface Pintable {
        Forma forma();
        void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida);

        /**
         * Lo prepara una vez para el modelo de la escena, antes de pintar (D5): la geometría no conoce el modelo y es aquí donde se
         * convierten los colores. Por defecto, el ARGB canónico convertido en cada fragmento (el aspecto de siempre); un pintable
         * puede ofrecer interpolación nativa en el modelo.
         */
        default Preparado prepara(Modelo modelo) {
            Objects.requireNonNull(modelo, "modelo");
            return (x, y, opciones, salida) -> aporta(x, y, opciones,
                    m -> salida.accept(Aporte.de(modelo, m.argb(), m.cobertura(), m.altura())));
        }
    }

    @FunctionalInterface
    public interface Emision {
        void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida);
    }

    /** Opción A: la capacidad pintable envuelve una forma geométrica. */
    public record Envolvente(Forma forma, Emision emision) implements Pintable {
        public Envolvente {
            Objects.requireNonNull(forma, "forma");
            Objects.requireNonNull(emision, "emision");
        }

        @Override public void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida) {
            emision.aporta(x, y, opciones, salida);
        }
    }

    /** Opción B: un mismo objeto ofrece consultas geométricas y la capacidad pintable. */
    public static final class GotaConRelleno implements Forma, Pintable {
        private final GeomGota gota;
        private final Relleno relleno;
        private final double altura;

        public GotaConRelleno(GeomGota gota, Relleno relleno, double altura) {
            this.gota = Objects.requireNonNull(gota, "gota");
            this.relleno = Objects.requireNonNull(relleno, "relleno");
            this.altura = altura;
        }

        @Override public Rectangle2D bounds() { return gota.bounds(); }

        @Override public Shape silueta() {
            Shape borde = Contorno.de(gota).borde();
            return borde != null ? borde : new Path2D.Double();
        }

        @Override public boolean contiene(double x, double y) {
            return gota.mascara().contiene(x, y);
        }

        @Override public Forma forma() { return this; }

        @Override public void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida) {
            emite(gota, relleno, altura, x, y, opciones, salida);
        }
    }

    /** Adaptador de escena: el modelo se elige una vez y las formas/pintables no lo conocen. */
    public record Escena(Modelo modelo, List<Pintable> elementos) {
        public Escena {
            Objects.requireNonNull(modelo, "modelo");
            elementos = List.copyOf(elementos);
        }

        /** Prepara todos los elementos para el modelo de la escena, una vez. */
        public Preparado prepara() {
            List<Preparado> ps = elementos.stream().map(p -> p.prepara(modelo)).toList();
            return (x, y, opciones, salida) -> { for (Preparado p : ps) p.aporta(x, y, opciones, salida); };
        }

        public void aporta(double x, double y, Opciones opciones, Consumer<Aporte> salida) {
            for (Pintable p : elementos) {
                p.aporta(x, y, opciones,
                        m -> salida.accept(Aporte.de(modelo, m.argb(), m.cobertura(), m.altura())));
            }
        }
    }

    /**
     * Apariencia externa del Grafo: el Grafo decide la cinta, las coordenadas y la topología (ramas y sectores, solo lectura);
     * aquí viven rellenos, color de nodos, funciones radiales, color de eje y textura. Reproduce el color lateral de
     * {@link GeomGrafo.Nodo} (color, centro, lados, sectores, radio, radios y ajustes heredados) y {@link GeomGrafo.Arista#espina}.
     * Los rellenos se preparan una sola vez por (arista, opciones).
     */
    public static final class PintableGrafo implements Pintable {
        private final GeomGrafo grafo;
        private final Map<GeomGrafo.Arista, Relleno> rellenos = new IdentityHashMap<>();
        private final Map<GeomGrafo.Arista, Degradado> espinas = new IdentityHashMap<>();
        private final Map<GeomGrafo.Nodo, EstiloNodo> estilos = new IdentityHashMap<>();
        private Relleno disco = Relleno.solido(0xFFCCCCCC);
        private Texturas.Textura textura;
        private Combinacion.Modo modo;
        private int entorno = 0xFF000000;
        private Mezcla mezcla = Mezcla.LCH;
        private GeomGrafo.Reparto reparto = GeomGrafo.Reparto.GLOBAL;
        private final Map<Object, Relleno> cache = new ConcurrentHashMap<>();
        private final Map<GeomGrafo.Arista, Relleno> lateralesCache = new ConcurrentHashMap<>();
        private boolean nativa;

        private record Clave(GeomGrafo.Arista arista, Opciones opciones) {}

        public PintableGrafo(GeomGrafo grafo) {
            this.grafo = Objects.requireNonNull(grafo, "grafo");
        }

        /** Color de un nodo, con la misma semántica que {@link GeomGrafo.Nodo}. */
        public final class EstiloNodo {
            private Integer centro, contra, normal;
            private int[] sectores;
            private Degradado fNormal, fContra;
            private double ajusteLateral = 0.5, ajusteArco = 0.5;

            /** Color único: centro y todos los sectores. */
            public EstiloNodo color(int argb) { centro = argb; sectores = null; contra = normal = null; return cambia(); }
            /** Color del eje; por defecto el de {@link #color(int)}. */
            public EstiloNodo centro(int argb) { centro = argb; return cambia(); }
            /** Colores de los lados de un nodo de grado 2, relativos al avance de la primera arista añadida al nodo. */
            public EstiloNodo lados(int contra, int normal) { this.contra = contra; this.normal = normal; sectores = null; return cambia(); }
            /** Un color por rama, en orden de ángulo creciente (el de {@link GeomGrafo#ramas}). */
            public EstiloNodo sectores(int... colores) { sectores = colores.clone(); contra = normal = null; return cambia(); }
            /** Misma función de color a los dos lados, del centro (x = 0) al contorno (x = 1), en cualquier grado. */
            public EstiloNodo radio(Degradado f) { fNormal = fContra = Objects.requireNonNull(f, "radio"); return cambia(); }
            /** Una función por lado (normal y contra como en {@link #lados}); solo en nodos de grado 2. */
            public EstiloNodo radios(Degradado normal, Degradado contra) {
                fNormal = Objects.requireNonNull(normal, "normal");
                fContra = Objects.requireNonNull(contra, "contra");
                return cambia();
            }
            /** Ajuste heredado del paso centro-lado; 0.5 es lineal. */
            @Deprecated
            public EstiloNodo ajusteLateral(double ajuste) {
                if (!(ajuste >= 0 && ajuste <= 1))
                    throw new IllegalArgumentException("ajusteLateral debe estar en [0, 1]");
                ajusteLateral = ajuste;
                return cambia();
            }
            /** Ajuste heredado de la mezcla normal-contra en las tapas; 0.5 es lineal. */
            @Deprecated
            public EstiloNodo ajusteArco(double ajuste) {
                if (!(ajuste >= 0 && ajuste <= 1))
                    throw new IllegalArgumentException("ajusteArco debe estar en [0, 1]");
                ajusteArco = ajuste;
                return cambia();
            }
            private EstiloNodo cambia() { cache.clear(); lateralesCache.clear(); return this; }
        }

        public EstiloNodo nodo(GeomGrafo.Nodo nodo) {
            if (!grafo.nodos().contains(nodo)) throw new IllegalArgumentException("nodo ajeno al Grafo");
            return estilos.computeIfAbsent(nodo, n -> new EstiloNodo());
        }

        /** Relleno explícito de la arista: manda sobre el color de los nodos. */
        public PintableGrafo arista(GeomGrafo.Arista arista, Relleno relleno) {
            if (!grafo.aristas().contains(arista)) throw new IllegalArgumentException("arista ajena al Grafo");
            rellenos.put(arista, Objects.requireNonNull(relleno, "relleno"));
            return limpia();
        }

        /** Función de color a lo largo del eje, de {@link GeomGrafo.Arista#a()} (x = 0) a {@link GeomGrafo.Arista#b()} (x = 1). */
        public PintableGrafo espina(GeomGrafo.Arista arista, Degradado f) {
            if (!grafo.aristas().contains(arista)) throw new IllegalArgumentException("arista ajena al Grafo");
            espinas.put(arista, Objects.requireNonNull(f, "espina"));
            return limpia();
        }

        public PintableGrafo disco(Relleno relleno) {
            disco = Objects.requireNonNull(relleno, "relleno");
            return limpia();
        }

        /** Una textura común al Grafo; {@link #reparto(GeomGrafo.Reparto)} controla si continúa o se repite por arista. */
        public PintableGrafo textura(Texturas.Textura textura) {
            this.textura = Objects.requireNonNull(textura, "textura");
            modo = null;
            return limpia();
        }

        public PintableGrafo textura(Texturas.Textura textura, Combinacion.Modo modo, int entorno) {
            this.textura = Objects.requireNonNull(textura, "textura");
            this.modo = Objects.requireNonNull(modo, "modo");
            this.entorno = entorno;
            return limpia();
        }

        /** Reparte la misma textura de forma continua por el Grafo o la reinicia en cada tramo entre nodos. */
        public PintableGrafo reparto(GeomGrafo.Reparto reparto) {
            this.reparto = Objects.requireNonNull(reparto, "reparto");
            return limpia();
        }

        public PintableGrafo mezcla(Mezcla mezcla) {
            this.mezcla = Objects.requireNonNull(mezcla, "mezcla");
            return limpia();
        }

        private PintableGrafo limpia() { cache.clear(); lateralesCache.clear(); return this; }

        @Override public Forma forma() {
            return new Forma() {
                @Override public Rectangle2D bounds() { return grafo.bounds(); }
                @Override public Shape silueta() { return grafo.silueta(); }
                @Override public boolean contiene(double x, double y) { return grafo.contiene(x, y); }
            };
        }

        /** Opt-in: al prepararse para un modelo, los rellenos que lo permiten interpolan en él (ver {@code Grafo.interpolacionNativa}). */
        public PintableGrafo nativa(boolean si) { this.nativa = si; return this; }

        @Override public Preparado prepara(Modelo modelo) {
            if (!nativa) return Pintable.super.prepara(modelo);
            Objects.requireNonNull(modelo, "modelo");
            return (x, y, opciones, salida) -> {
                GeomGrafo.Impacto impacto = grafo.impacto(x, y, opciones, reparto);
                if (impacto == null) return;
                Relleno preparado = cache.computeIfAbsent(new Clave(impacto.arista(), impacto.opciones()), k -> prepara(impacto));
                if (preparado instanceof color.RellenoModelo rm) {
                    double[] c = new double[4];
                    rm.aporte(impacto.punto(), modelo, c);
                    salida.accept(new Aporte((float) c[0], (float) c[1], (float) c[2], (float) c[3], impacto.cobertura(), impacto.altura()));
                } else
                    salida.accept(Aporte.de(modelo, preparado.argb(impacto.punto()), impacto.cobertura(), impacto.altura()));
            };
        }

        @Override public void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida) {
            GeomGrafo.Impacto impacto = grafo.impacto(x, y, opciones, reparto);
            if (impacto == null) return;
            Relleno preparado = cache.computeIfAbsent(new Clave(impacto.arista(), impacto.opciones()),
                    k -> prepara(impacto));
            salida.accept(new Muestra(preparado.argb(impacto.punto()), impacto.cobertura(), impacto.altura()));
        }

        /** Relleno de la gota listo para unas opciones: lateral (o textura, o ambos combinados), una sola vez. */
        private Relleno prepara(GeomGrafo.Impacto impacto) {
            Relleno base = rellenoBase(impacto);
            return textura == null
                    ? base.para(impacto.gota(), impacto.opciones())
                    : modo == null
                        ? Texturas.tira(textura).para(impacto.gota(), impacto.opciones())
                        : Combinacion.combinar(base, Texturas.tira(textura), modo, entorno)
                                .para(impacto.gota(), impacto.opciones());
        }

        /** Relleno lateral sin preparar de la arista (null = disco). */
        private Relleno rellenoBase(GeomGrafo.Impacto impacto) {
            GeomGrafo.Arista e = impacto.arista();
            if (e == null) {
                EstiloNodo n = estilos.get(grafo.nodos().get(0));
                if (n == null || (n.centro == null && n.sectores == null)) return disco;
                Colores.Lateral lat = Colores.Lateral.uniforme(centroDe(n));
                return Colores.cadenaLateral(lat, lat, mezcla);
            }
            Relleno explicito = rellenos.get(e);
            if (explicito != null) return explicito;
            return lateralesCache.computeIfAbsent(e, this::lateralDe);
        }

        /** Replica de la construcción del color lateral de {@link Grafo}: rellenos[i] de la gota de la arista. */
        private Relleno lateralDe(GeomGrafo.Arista e) {
            boolean inv = grafo.invertida(e);
            GeomGrafo.Nodo a = inv ? e.b() : e.a(), b = inv ? e.a() : e.b();
            Lado la = lado(a, e, !inv, inv), lb = lado(b, e, inv, inv);
            Degradado espina = espinas.get(e);
            if (la.normal == null && la.contra == null && lb.normal == null && lb.contra == null && espina == null)
                return Colores.cadenaLateral(la.lat, lb.lat, mezcla);
            Degradado sp = espina == null ? Degradado.entre(la.lat.centro(), lb.lat.centro(), mezcla)
                         : inv ? x -> espina.en(1 - x) : espina;
            return Colores.cadenaLateral(new Colores.Funciones(
                    la.normal != null ? la.normal : Degradado.entre(la.lat.centro(), la.lat.normal(), mezcla),
                    la.contra != null ? la.contra : Degradado.entre(la.lat.centro(), la.lat.contra(), mezcla),
                    sp,
                    lb.normal != null ? lb.normal : Degradado.entre(lb.lat.centro(), lb.lat.normal(), mezcla),
                    lb.contra != null ? lb.contra : Degradado.entre(lb.lat.centro(), lb.lat.contra(), mezcla)), mezcla);
        }

        private record Lado(Colores.Lateral lat, Degradado normal, Degradado contra) {}

        private static int centroDe(EstiloNodo n) {
            if (n == null) return 0xFFCCCCCC;
            return n.centro != null ? n.centro
                 : n.fNormal != null ? n.fNormal.en(0)
                 : (n.sectores != null && n.sectores.length > 0 ? n.sectores[0] : 0xFFCCCCCC);
        }

        /** Replica de {@code Grafo.lateralDe}, con las ramas y los sectores que da {@link GeomGrafo#ramas}. */
        private Lado lado(GeomGrafo.Nodo n, GeomGrafo.Arista e, boolean inicio, boolean invertida) {
            EstiloNodo s = estilos.get(n);
            if (s == null) s = new EstiloNodo();
            int centro = centroDe(s);
            List<GeomGrafo.Rama> br = grafo.ramas(n);
            int d = br.size();
            int[] col = new int[d];
            java.util.Arrays.fill(col, centro);
            Degradado[] fun = new Degradado[d];
            if (s.fNormal != null && s.fNormal != s.fContra && d != 2)
                throw new IllegalStateException("radios() solo en nodos de grado 2 (nodo " + grafo.nodos().indexOf(n) + "); con radio(f) vale cualquier grado");
            GeomGrafo.Arista primera = null;
            for (GeomGrafo.Arista f : grafo.aristas()) if (f.a() == n || f.b() == n) { primera = f; break; }
            if (s.sectores != null) {
                if (s.sectores.length != d)
                    throw new IllegalStateException("nodo " + grafo.nodos().indexOf(n) + ": sectores() recibió " + s.sectores.length
                            + " colores y el nodo tiene " + d + " rama" + (d == 1 ? "" : "s"));
                col = s.sectores;
                if (s.fNormal != null) java.util.Arrays.fill(fun, s.fNormal);
            } else if (s.contra != null) {
                if (d != 2) throw new IllegalStateException("lados() solo en nodos de grado 2 (nodo " + grafo.nodos().indexOf(n) + ")");
                for (int k = 0; k < d; k++)
                    if (br.get(k).arista() == primera) {
                        col = new int[2];
                        col[br.get(k).sectorContra()] = s.contra;
                        col[br.get(k).sectorNormal()] = s.normal;
                    }
            }
            if (s.fNormal != null && s.sectores == null) {
                if (s.fNormal == s.fContra) java.util.Arrays.fill(fun, s.fNormal);
                else
                    for (int k = 0; k < d; k++)
                        if (br.get(k).arista() == primera) {
                            fun[br.get(k).sectorContra()] = s.fContra;
                            fun[br.get(k).sectorNormal()] = s.fNormal;
                        }
            }
            for (int k = 0; k < d; k++) {
                GeomGrafo.Rama r = br.get(k);
                if (r.arista() == e && r.inicio() == inicio) {
                    int sc0 = r.sectorContra(), sc1 = r.sectorNormal();
                    return invertida
                            ? new Lado(new Colores.Lateral(col[sc1], centro, col[sc0], s.ajusteLateral, s.ajusteArco), fun[sc0], fun[sc1])
                            : new Lado(new Colores.Lateral(col[sc0], centro, col[sc1], s.ajusteLateral, s.ajusteArco), fun[sc1], fun[sc0]);
                }
            }
            return new Lado(Colores.Lateral.uniforme(centro), s.fNormal, s.fContra);
        }

        @Override public String toString() { return "PintableGrafo"; }

    }

    public static Forma forma(GeomGota gota) {
        Objects.requireNonNull(gota, "gota");
        return new Forma() {
            @Override public Rectangle2D bounds() { return gota.bounds(); }
            @Override public Shape silueta() {
                Shape borde = Contorno.de(gota).borde();
                return borde != null ? borde : new Path2D.Double();
            }
            @Override public boolean contiene(double x, double y) {
                return gota.mascara().contiene(x, y);
            }
        };
    }

    public static Envolvente envuelve(GeomGota gota, Relleno relleno, double altura) {
        return new Envolvente(forma(gota),
                (x, y, opciones, salida) -> emite(gota, relleno, altura, x, y, opciones, salida));
    }

    /** Puente temporal para que un Pintable use el Plotter raster actual sin que su estilo reciba el modelo. */
    public static Geometria paraPlotter(Pintable pintable) {
        Objects.requireNonNull(pintable, "pintable");
        Forma forma = pintable.forma();
        return new Geometria() {
            @Override public Rectangle2D bounds() { return forma.bounds(); }
            @Override public Shape silueta() { return forma.silueta(); }
            @Override public String label() { return null; }
            @Override public double altura() { return 0; }
            @Override public void aporta(double x, double y, Opciones opciones, Modelo modelo,
                                         Consumer<Aporte> salida) {
                pintable.aporta(x, y, opciones, m ->
                        salida.accept(Aporte.de(modelo, m.argb(), m.cobertura(), m.altura())));
            }
        };
    }

    private static void emite(GeomGota gota, Relleno relleno, double altura, double x, double y,
                              Opciones opciones, Consumer<Muestra> salida) {
        Relleno preparado = relleno.para(gota, opciones);
        opciones.solape().capas(gota, Coordenadas.de(gota, opciones), x, y,
                capa -> salida.accept(new Muestra(preparado.argb(capa.punto()), capa.cobertura(), altura)));
    }
}
