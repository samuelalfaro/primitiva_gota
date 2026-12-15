package color;

import geometria.coordenadas.Opciones;
import geometria.coordenadas.Punto;
import geometria.GeomGota;
import java.util.Objects;

/**
 * Composición de rellenos al estilo de glTexEnv: combina un relleno de color (Cf) con otro de textura (Ct) o con cualquier otro relleno. No
 * confundir con {@code Grafo}, que es la composición topológica de gotas.
 */
public final class Combinacion {

    private Combinacion() {}

    // ---------- Color x textura (al estilo de glTexEnv) ----------

    /**
     * Cómo se combinan el color de base Cf (el relleno de color) y el texel Ct (el relleno de textura),
     * con las fórmulas de glTexEnv sobre canales no premultiplicados y una textura RGBA:
     *   REPLACE : C = Ct              A = At
     *   MODULATE: C = Cf * Ct         A = Af * At
     *   DECAL   : C = Cf (1 - At) + Ct At    A = Af
     *   BLEND   : C = Cf (1 - Ct) + Ce Ct    A = Af * At     (Ce = color de entorno)
     *   ADD     : C = min(1, Cf + Ct)        A = Af * At
     */
    public enum Modo { REPLACE, MODULATE, DECAL, BLEND, ADD }

    /** Combina un relleno de color con uno de textura (o con cualquier otro relleno). BLEND usa Ce = negro. */
    public static Relleno combinar(Relleno color, Relleno textura, Modo modo) {
        return combinar(color, textura, modo, 0xFF000000);
    }

    /** Igual, con el color de entorno Ce de BLEND (su alfa se ignora, como en OpenGL el de GL_BLEND). */
    public static Relleno combinar(Relleno color, Relleno textura, Modo modo, int entorno) {
        Objects.requireNonNull(color, "color");
        Objects.requireNonNull(textura, "textura");
        Objects.requireNonNull(modo, "modo");
        return new Combinado(color, textura, modo, entorno);
    }

    private static final class Combinado implements Relleno {
        private final Relleno color, tex;
        private final Modo modo;
        private final int entorno;

        Combinado(Relleno color, Relleno tex, Modo modo, int entorno) {
            this.color = color; this.tex = tex; this.modo = modo; this.entorno = entorno;
        }

        @Override public Relleno para(GeomGota g, Opciones op) { return new Combinado(color.para(g, op), tex.para(g, op), modo, entorno); }

        @Override public int argb(Punto p) {
            return aplica(modo, color.argb(p), tex.argb(p), entorno);
        }
    }

    /** Fórmulas de glTexEnv; público en el paquete para poder contrastarlas en las pruebas. */
    public static int aplica(Modo modo, int cf, int ct, int ce) {
        double af = (cf >>> 24) / 255.0, at = (ct >>> 24) / 255.0, a;
        double[] r = new double[3];
        for (int i = 0; i < 3; i++) {
            int s = 16 - 8 * i;
            double f = ((cf >> s) & 0xFF) / 255.0, t = ((ct >> s) & 0xFF) / 255.0, e = ((ce >> s) & 0xFF) / 255.0;
            r[i] = switch (modo) {
                case REPLACE -> t;
                case MODULATE -> f * t;
                case DECAL -> f * (1 - at) + t * at;
                case BLEND -> f * (1 - t) + e * t;
                case ADD -> Math.min(1, f + t);
            };
        }
        a = switch (modo) {
            case REPLACE -> at;
            case DECAL -> af;
            default -> af * at;
        };
        return q(a) << 24 | q(r[0]) << 16 | q(r[1]) << 8 | q(r[2]);
    }

    private static int q(double v) { return (int) Math.round((v < 0 ? 0 : (v > 1 ? 1 : v)) * 255); }
}
