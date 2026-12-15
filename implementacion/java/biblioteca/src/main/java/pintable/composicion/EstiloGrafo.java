package pintable.composicion;

import color.Colores;
import color.Combinacion;
import color.Degradado;
import color.Mezcla;
import color.Relleno;
import color.Texturas;
import geometria.composicion.GeomGrafo.Arista;
import geometria.composicion.GeomGrafo.Nodo;
import geometria.composicion.GeomGrafo.Rama;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import geometria.composicion.GeomGrafo;

/**
 * El aspecto de un {@link Grafo}: color de los nodos (centro, lados, sectores, funciones radiales), color del eje de cada
 * arista, mezcla y textura. El Grafo decide la topología y la geometría y le pregunta a su estilo qué {@link Relleno} lleva cada
 * gota; el estilo solo conoce la topología por la vista de solo lectura del Grafo ({@link GeomGrafo#ramas}, {@link GeomGrafo#nodos},
 * {@link GeomGrafo#aristas}). La API de color de {@link Grafo.Nodo} y {@link Grafo.Arista} escribe aquí.
 */
final class EstiloGrafo {

    /** Lo que se ha dado de color a un nodo. */
    static final class DatosNodo {
        Integer centro, contra, normal;
        int[] sectores;
        double ajusteLateral = 0.5, ajusteArco = 0.5;
        Degradado fNormal, fContra;

        void color(int argb) { centro = argb; sectores = null; contra = normal = null; }
        void centro(int argb) { centro = argb; }
        void lados(int contra, int normal) { this.contra = contra; this.normal = normal; sectores = null; }
        void sectores(int... colores) { sectores = colores.clone(); contra = normal = null; }
        void radio(Degradado f) { fNormal = fContra = Objects.requireNonNull(f, "radio"); }
        void radios(Degradado normal, Degradado contra) {
            fNormal = Objects.requireNonNull(normal, "normal");
            fContra = Objects.requireNonNull(contra, "contra");
        }

        boolean sinSectoresNiFunciones() { return sectores == null && contra == null && normal == null && fNormal == null && fContra == null; }

        /** Color del eje del nodo: el dado, o el de la función radial, o el primer sector, o el gris por defecto. */
        int centroResuelto() {
            return centro != null ? centro
                 : fNormal != null ? fNormal.en(0)
                 : (sectores != null && sectores.length > 0 ? sectores[0] : COLOR_POR_DEFECTO);
        }
    }

    static final int COLOR_POR_DEFECTO = 0xFFCCCCCC;
    private static final DatosNodo VACIO = new DatosNodo();

    private final Map<Nodo, DatosNodo> nodos = new IdentityHashMap<>();
    private final Map<Arista, Degradado> espinas = new IdentityHashMap<>();
    Mezcla mezcla = Mezcla.LCH;
    volatile boolean nativa;                   // opt-in: los rellenos interpolan en el modelo de la escena, sin pasar por ARGB
    private Texturas.Textura textura;          // null: color lateral de los nodos
    private Combinacion.Modo modo;             // null con textura: la textura sola (REPLACE)
    private int entorno = 0xFF000000;          // color de entorno de BLEND

    DatosNodo nodo(Nodo n) { return nodos.computeIfAbsent(n, k -> new DatosNodo()); }

    private DatosNodo datos(Nodo n) { DatosNodo d = nodos.get(n); return d != null ? d : VACIO; }

    void espina(Arista e, Degradado f) { espinas.put(e, Objects.requireNonNull(f, "espina")); }

    void textura(Texturas.Textura tex, Combinacion.Modo m, int entorno) {
        this.textura = Objects.requireNonNull(tex, "textura");
        this.modo = m;
        this.entorno = entorno;
    }

    void sinTextura() { textura = null; modo = null; }

    /** Lanza si el nodo sin aristas (el disco) tiene sectores, lados o funciones radiales. */
    void validaDisco(Nodo n) {
        if (!datos(n).sinSectoresNiFunciones())
            throw new IllegalStateException("nodo " + id(n) + " sin aristas: un disco solo admite color(c) o centro(c), sin sectores, lados ni radio(f)");
    }

    /** El relleno del disco (un nodo sin aristas). */
    Relleno disco(Nodo n) {
        Integer c = datos(n).centro;
        Colores.Lateral lat = Colores.Lateral.uniforme(c != null ? c : COLOR_POR_DEFECTO);
        return Colores.cadenaLateral(lat, lat, mezcla);
    }

    /**
     * El relleno lateral de la gota de cada arista, en el orden de las aristas. {@code invertida[i]} dice si la gota de la arista i
     * va de b a a.
     */
    List<Relleno> laterales(GeomGrafo g, boolean[] invertida) {
        List<Relleno> rs = new ArrayList<>();
        List<Arista> aristas = g.aristas();
        for (int i = 0; i < aristas.size(); i++) {
            Arista ea = aristas.get(i);
            boolean v = invertida[i];                               // la gota va en el sentido del recorrido, no del orden en que se escribió la arista
            Nodo A = v ? ea.b() : ea.a(), B = v ? ea.a() : ea.b();
            Lado la = lateralDe(g, A, ea, !v, v), lb = lateralDe(g, B, ea, v, v);
            if (la.normal == null && la.contra == null && lb.normal == null && lb.contra == null && espinas.get(ea) == null)
                rs.add(Colores.cadenaLateral(la.lat, lb.lat, mezcla));
            else rs.add(Colores.cadenaLateral(funcionesDe(la, lb, ea, v), mezcla));
        }
        return rs;
    }

    /** Los rellenos con los que se pinta: los laterales, o la textura (sola o combinada con ellos). */
    List<Relleno> pintado(List<Relleno> laterales) {
        if (textura == null) return laterales;
        List<Relleno> rs = new ArrayList<>();
        for (Relleno r : laterales)
            rs.add(modo == null ? Texturas.tira(textura) : Combinacion.combinar(r, Texturas.tira(textura), modo, entorno));
        return rs;
    }

    /** Colores de un extremo de gota y, si el nodo las tiene, sus funciones de color (null = mezcla lineal). */
    private record Lado(Colores.Lateral lat, Degradado normal, Degradado contra) {}

    private Colores.Funciones funcionesDe(Lado a, Lado b, Arista e, boolean invertida) {
        Mezcla m = mezcla;
        Degradado espina = espinas.get(e);
        Degradado eje = espina == null ? Degradado.entre(a.lat.centro(), b.lat.centro(), m)
                      : invertida ? x -> espina.en(1 - x) : espina;
        return new Colores.Funciones(
            a.normal != null ? a.normal : Degradado.entre(a.lat.centro(), a.lat.normal(), m),
            a.contra != null ? a.contra : Degradado.entre(a.lat.centro(), a.lat.contra(), m),
            eje,
            b.normal != null ? b.normal : Degradado.entre(b.lat.centro(), b.lat.normal(), m),
            b.contra != null ? b.contra : Degradado.entre(b.lat.centro(), b.lat.contra(), m));
    }

    private static int id(Nodo n) { return n.id(); }

    private static Arista primeraDe(GeomGrafo g, Nodo n) {
        for (Arista f : g.aristas()) if (f.a() == n || f.b() == n) return f;
        return null;
    }

    private Lado lateralDe(GeomGrafo g, Nodo n, Arista e, boolean inicio, boolean invertida) {
        DatosNodo d0 = datos(n);
        int centro = d0.centroResuelto();
        List<Rama> br = g.ramas(n);
        int d = br.size();
        int[] col = new int[d];
        Arrays.fill(col, centro);
        Degradado[] fun = new Degradado[d];
        if (d0.fNormal != null && d0.fNormal != d0.fContra && d != 2)
            throw new IllegalStateException("radios() solo en nodos de grado 2 (nodo " + id(n) + "); con radio(f) vale cualquier grado");
        if (d0.sectores != null) {
            if (d0.sectores.length != d) throw new IllegalStateException(mensajeSectores(n, d0, br));
            col = d0.sectores;
            if (d0.fNormal != null) Arrays.fill(fun, d0.fNormal);
        } else if (d0.contra != null) {
            if (d != 2) throw new IllegalStateException("lados() solo en nodos de grado 2 (nodo " + id(n) + ")");
            Arista primera = primeraDe(g, n);
            for (int k = 0; k < d; k++)
                if (br.get(k).arista() == primera) {
                    col = new int[2];
                    col[br.get(k).sectorContra()] = d0.contra;
                    col[br.get(k).sectorNormal()] = d0.normal;
                }
        }
        if (d0.fNormal != null && d0.sectores == null) {
            if (d0.fNormal == d0.fContra) Arrays.fill(fun, d0.fNormal);
            else {
                Arista primera = primeraDe(g, n);
                for (int k = 0; k < d; k++)
                    if (br.get(k).arista() == primera) { fun[br.get(k).sectorContra()] = d0.fContra; fun[br.get(k).sectorNormal()] = d0.fNormal; }
            }
        }
        for (int k = 0; k < d; k++) {
            Rama r = br.get(k);
            if (r.arista() == e && r.inicio() == inicio) {
                int sc0 = r.sectorContra(), sc1 = r.sectorNormal();
                return invertida ? new Lado(new Colores.Lateral(col[sc1], centro, col[sc0], d0.ajusteLateral, d0.ajusteArco),   // la gota va al revés: normal y contra se cambian
                                            fun[sc0], fun[sc1])
                                 : new Lado(new Colores.Lateral(col[sc0], centro, col[sc1], d0.ajusteLateral, d0.ajusteArco),
                                            fun[sc1], fun[sc0]);
            }
        }
        return new Lado(Colores.Lateral.uniforme(centro), d0.fNormal, d0.fContra);
    }

    /**
     * Mensaje de sectores() con el número de colores que no cuadra: dice cuántos colores hacen falta y por qué (qué
     * aristas llegan al nodo, con su ángulo y el nodo del otro extremo), en el orden en que se esperan los colores.
     */
    private static String mensajeSectores(Nodo n, DatosNodo d0, List<Rama> br) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("nodo %d (x=%.1f, y=%.1f): sectores() recibió %d colores y el nodo tiene %d rama%s; hace falta un color por rama",
                id(n), n.x(), n.y(), d0.sectores.length, br.size(), br.size() == 1 ? "" : "s"));
        sb.append(", en orden de ángulo de salida creciente, en (-180°, 180°] (atan2 con y hacia abajo: 0° = +x, 90° = hacia abajo en pantalla; es la tangente con que sale la rama del nodo, no la dirección al otro nodo). Ramas: ");
        for (int k = 0; k < br.size(); k++) {
            Rama b = br.get(k);
            Nodo otro = b.inicio() ? b.arista().b() : b.arista().a();
            if (k > 0) sb.append("; ");
            sb.append(String.format("%d.ª sale a %.0f° (arista hacia el nodo %d)", k + 1, Math.toDegrees(b.angulo()), id(otro)));
        }
        sb.append(". Si la cuenta no es la esperada, quizá falta o sobra una arista (o se añadió otra después de dar los colores).");
        return sb.toString();
    }
}
