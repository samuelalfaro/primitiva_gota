package pintado;

import color.EspectralG;
import color.Oklab;
import coordenadas.Punto;
import coordenadas.Opciones;
import forma.Gota;
import geometria.Geometria;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;

/**
 * PROTOTIPO #86 (paralelo a la API, no la toca): un aporte con los canales separados.
 * Color en Oklab (L, a, b; sin premultiplicar y sin recortar), opacidad del material, cobertura de la forma y altura.
 */
public record Aporte(double L, double a, double b, double opacidad, double cobertura, double altura) {

    /** Color de un punto de la geometría: pigmento (Oklab) y opacidad, sin cobertura ni altura. */
    public record Color(double L, double a, double b, double opacidad) {
        /** Espacio en el que se mezclan dos colores de una función (degradados): lineal en Oklab o en K/S (Kubelka-Munk). */
        public enum Mezcla { OKLAB, KM, ESPECTRAL }
        public static Mezcla MEZCLA = Mezcla.OKLAB;
        /** Resolución de la mezcla ESPECTRAL: por defecto las 38 bandas; {@code new EspectralG(3)} son 13 bandas. */
        public static EspectralG ESP = new EspectralG(1);

        static Color mezcla(Color p, Color q, double t) {
            double op = p.opacidad + (q.opacidad - p.opacidad) * t;
            if (MEZCLA == Mezcla.ESPECTRAL && (t <= 0 || (p.L == q.L && p.a == q.a && p.b == q.b))) return new Color(p.L, p.a, p.b, op);
            if (MEZCLA == Mezcla.ESPECTRAL && t >= 1) return new Color(q.L, q.a, q.b, op);
            if (MEZCLA == Mezcla.ESPECTRAL) {
                double[] a = new double[3], b = new double[3], o = new double[3];
                Oklab.aLineal(p.L, p.a, p.b, a); Oklab.aLineal(q.L, q.a, q.b, b);
                for (int i = 0; i < 3; i++) { a[i] = Math.max(0, Math.min(1, a[i])); b[i] = Math.max(0, Math.min(1, b[i])); }
                double[] m = ESP.mezcla(a, b, 1 - t, t);
                Oklab.desdeLineal(m[0], m[1], m[2], o);
                return new Color(o[0], o[1], o[2], op);
            }
            if (MEZCLA == Mezcla.KM) {
                double[] a = new double[3], b = new double[3], o = new double[3], m = new double[3];
                Oklab.aLineal(p.L, p.a, p.b, a); Oklab.aLineal(q.L, q.a, q.b, b);
                for (int i = 0; i < 3; i++) {
                    double ra = Math.max(0.003, Math.min(0.997, a[i])), rb = Math.max(0.003, Math.min(0.997, b[i]));
                    double ka = (1 - ra) * (1 - ra) / (2 * ra), kb = (1 - rb) * (1 - rb) / (2 * rb);
                    double x = ka + (kb - ka) * t;
                    m[i] = 1 + x - Math.sqrt(x * x + 2 * x);
                }
                Oklab.desdeLineal(m[0], m[1], m[2], o);
                return new Color(o[0], o[1], o[2], op);
            }
            return new Color(p.L + (q.L - p.L) * t, p.a + (q.a - p.a) * t, p.b + (q.b - p.b) * t, op);
        }
    }

    /** x ∈ [0, 1] → Color (el equivalente en float de {@code color.Degradado}). */
    @FunctionalInterface public interface Degradado { Color en(double x); }

    /** Geometría que aporta con los canales separados (el equivalente de {@code Geometria.capas}). */
    public interface GeometriaF {
        Rectangle2D bounds();
        void aporta(double x, double y, Consumer<Aporte> out);
    }

    /** Puente: cualquier Geometria actual (Gota, Grafo, Grupo) aporta por su {@code capas}; el ARGB entra a Oklab, alfa → opacidad. */
    public static GeometriaF de(Geometria g, Opciones op) {
        return new GeometriaF() {
            @Override public Rectangle2D bounds() { return g.bounds(); }
            @Override public void aporta(double x, double y, Consumer<Aporte> out) {
                g.aporta(x, y, op, t -> {
                    double[] o = Oklab.desdeSrgb(t.argb());
                    out.accept(new Aporte(o[0], o[1], o[2], (t.argb() >>> 24) / 255.0, t.cobertura(), t.altura()));
                });
            }
        };
    }

    /** Una Gota con las cinco funciones en float (la espina se toma constante: color del centro). */
    public static GeometriaF gota(Gota gota, Degradado normal1, Degradado contra1, Degradado normal2, Degradado contra2, double altura, Opciones op) {
        final var cortes = op.tira().cortes(gota);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        final Color c1 = normal1.en(0), c2 = normal2.en(0);
        return new GeometriaF() {
            @Override public Rectangle2D bounds() { return gota.bounds(); }
            @Override public void aporta(double x, double y, Consumer<Aporte> out) {
                op.solape().capas(gota, coordenadas.Coordenadas.de(gota, op), x, y, capa -> {
                    Color c = color(capa.punto());
                    out.accept(new Aporte(c.L, c.a, c.b, c.opacidad, capa.cobertura(), altura));
                });
            }
            Color color(Punto p) {
                var uv = p.uv();
                double[] d = coordenadas.Coordenadas.discoTapa(uv, a1, a3);
                if (d != null) {
                    boolean primera = d[2] == 0;
                    double s = Math.min(1, Math.hypot(d[0], d[1])), th = Math.atan2(d[1], d[0]);
                    return Color.mezcla((primera ? normal1 : normal2).en(s), (primera ? contra1 : contra2).en(s), th / Math.PI);
                }
                double u = Math.max(0, Math.min(1, uv.u()));
                double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1)));
                boolean haciaContra = u <= 0.5;
                double x = haciaContra ? 1 - 2 * u : 2 * u - 1;
                return Color.mezcla((haciaContra ? contra1 : normal1).en(x), (haciaContra ? contra2 : normal2).en(x), v);
            }
        };
    }
}
