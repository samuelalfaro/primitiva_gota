package issue086_arquitectura;

import color.Modelo;
import color.Relleno;
import color.Colores;
import color.Combinacion;
import color.Degradado;
import color.Mezcla;
import color.Texturas;
import coordenadas.Cortes;
import coordenadas.Contorno;
import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
import geometria.Aporte;
import geometria.Geometria;
import geometria.composicion.Grafo;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.IdentityHashMap;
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

    /** Capacidad de emitir fragmentos pintables; deliberadamente no recibe un modelo de color. */
    public interface Pintable {
        Forma forma();
        void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida);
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
        private final Gota gota;
        private final Relleno relleno;
        private final double altura;

        public GotaConRelleno(Gota gota, Relleno relleno, double altura) {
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

        public void aporta(double x, double y, Opciones opciones, Consumer<Aporte> salida) {
            for (Pintable p : elementos) {
                p.aporta(x, y, opciones,
                        m -> salida.accept(Aporte.de(modelo, m.argb(), m.cobertura(), m.altura())));
            }
        }
    }

    /** Apariencia externa del Grafo: el Grafo decide la cinta y las coordenadas; aquí viven rellenos y textura. */
    public static final class PintableGrafo implements Pintable {
        private final Grafo grafo;
        private final Map<Grafo.Arista, Relleno> rellenos = new IdentityHashMap<>();
        private final Map<Grafo.Nodo, EstiloNodo> estilos = new IdentityHashMap<>();
        private Relleno disco = Relleno.solido(0xFFCCCCCC);
        private Texturas.Textura textura;
        private Combinacion.Modo modo;
        private int entorno = 0xFF000000;
        private Mezcla mezcla = Mezcla.LCH;
        private Grafo.Reparto reparto = Grafo.Reparto.GLOBAL;

        public PintableGrafo(Grafo grafo) {
            this.grafo = Objects.requireNonNull(grafo, "grafo");
        }

        public final class EstiloNodo {
            private Degradado normal, contra;
            private Texturas.Textura textura;

            public EstiloNodo radio(Degradado f) {
                normal = contra = Objects.requireNonNull(f, "radio");
                return this;
            }

            public EstiloNodo radios(Degradado normal, Degradado contra) {
                this.normal = Objects.requireNonNull(normal, "normal");
                this.contra = Objects.requireNonNull(contra, "contra");
                return this;
            }

            public EstiloNodo textura(Texturas.Textura textura) {
                this.textura = Objects.requireNonNull(textura, "textura");
                return this;
            }
        }

        public EstiloNodo nodo(Grafo.Nodo nodo) {
            if (!grafo.nodos().contains(nodo)) throw new IllegalArgumentException("nodo ajeno al Grafo");
            return estilos.computeIfAbsent(nodo, n -> new EstiloNodo());
        }

        public PintableGrafo arista(Grafo.Arista arista, Relleno relleno) {
            if (!grafo.aristas().contains(arista)) throw new IllegalArgumentException("arista ajena al Grafo");
            rellenos.put(arista, Objects.requireNonNull(relleno, "relleno"));
            return this;
        }

        public PintableGrafo disco(Relleno relleno) {
            disco = Objects.requireNonNull(relleno, "relleno");
            return this;
        }

        public PintableGrafo textura(Texturas.Textura textura) {
            this.textura = Objects.requireNonNull(textura, "textura");
            modo = null;
            return this;
        }

        public PintableGrafo textura(Texturas.Textura textura, Combinacion.Modo modo, int entorno) {
            this.textura = Objects.requireNonNull(textura, "textura");
            this.modo = Objects.requireNonNull(modo, "modo");
            this.entorno = entorno;
            return this;
        }

        public PintableGrafo reparto(Grafo.Reparto reparto) {
            this.reparto = Objects.requireNonNull(reparto, "reparto");
            return this;
        }

        public PintableGrafo mezcla(Mezcla mezcla) {
            this.mezcla = Objects.requireNonNull(mezcla, "mezcla");
            return this;
        }

        @Override public Forma forma() {
            return new Forma() {
                @Override public Rectangle2D bounds() { return grafo.bounds(); }
                @Override public Shape silueta() { return grafo.silueta(); }
                @Override public boolean contiene(double x, double y) { return grafo.contiene(x, y); }
            };
        }

        @Override public void aporta(double x, double y, Opciones opciones, Consumer<Muestra> salida) {
            Grafo.Impacto impacto = grafo.impacto(x, y, opciones, reparto);
            if (impacto == null) return;
            Relleno base = rellenoBase(impacto);
            Relleno preparado = textura == null
                    ? base.para(impacto.gota(), impacto.opciones())
                    : modo == null
                        ? Texturas.tira(textura).para(impacto.gota(), impacto.opciones())
                        : Combinacion.combinar(base, Texturas.tira(textura), modo, entorno)
                                .para(impacto.gota(), impacto.opciones());
            Texturas.Textura texturaNodo = texturaNodo(impacto);
            if (texturaNodo != null)
                preparado = Texturas.tira(texturaNodo).para(impacto.gota(), impacto.opciones());
            salida.accept(new Muestra(preparado.argb(impacto.punto()), impacto.cobertura(), impacto.altura()));
        }

        private Relleno rellenoBase(Grafo.Impacto impacto) {
            if (impacto.arista() != null) {
                Relleno explicito = rellenos.get(impacto.arista());
                if (explicito != null) return explicito;
            }
            EstiloNodo a = estilos.get(impacto.inicio()), b = estilos.get(impacto.fin());
            if ((a == null || a.normal == null) && (b == null || b.normal == null))
                return disco;
            Degradado an = normal(a), ac = contra(a), bn = normal(b), bc = contra(b);
            int ca = an.en(0), cb = bn.en(0);
            Degradado espina = Degradado.entre(ca, cb, mezcla);
            return Colores.cadenaLateral(new Colores.Funciones(an, ac, espina, bn, bc), mezcla);
        }

        private Degradado normal(EstiloNodo estilo) {
            return estilo == null || estilo.normal == null ? Degradado.constante(0xFFCCCCCC) : estilo.normal;
        }

        private Degradado contra(EstiloNodo estilo) {
            return estilo == null || estilo.contra == null ? Degradado.constante(0xFFCCCCCC) : estilo.contra;
        }

        private Texturas.Textura texturaNodo(Grafo.Impacto impacto) {
            if (impacto.arista() == null) return null;
            Cortes cortes = impacto.opciones().tira().cortes(impacto.gota());
            double[] tapa = Coordenadas.discoTapa(impacto.punto().uv(), cortes.c1(), cortes.c3());
            if (tapa == null) return null;
            Grafo.Nodo nodo = tapa[2] == 0 ? impacto.inicio() : impacto.fin();
            if (grafo.grado(nodo) != 1) return null;
            EstiloNodo estilo = estilos.get(nodo);
            return estilo == null ? null : estilo.textura;
        }
    }

    public static Forma forma(Gota gota) {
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

    public static Envolvente envuelve(Gota gota, Relleno relleno, double altura) {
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

    private static void emite(Gota gota, Relleno relleno, double altura, double x, double y,
                              Opciones opciones, Consumer<Muestra> salida) {
        Relleno preparado = relleno.para(gota, opciones);
        opciones.solape().capas(gota, Coordenadas.de(gota, opciones), x, y,
                capa -> salida.accept(new Muestra(preparado.argb(capa.punto()), capa.cobertura(), altura)));
    }
}
