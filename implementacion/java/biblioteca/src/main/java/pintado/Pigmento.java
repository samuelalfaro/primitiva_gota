package pintado;

import color.EspectralG;
import color.Modelo;
import color.Oklab;
import coordenadas.Contorno;
import coordenadas.Coordenadas;
import coordenadas.Opciones;
import coordenadas.Punto;
import forma.Camino;
import forma.Gota;
import geometria.Aporte;
import geometria.Geometria;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Consumer;

/**
 * PROTOTIPO #86: el color de un punto como pigmento: Oklab (L, a, b; sin recortar) y opacidad del material, sin cobertura
 * ni altura. Con {@link #gota} se obtiene una {@link Geometria} que colorea una gota con degradados de pigmentos.
 */
public record Pigmento(double L, double a, double b, double opacidad) {

    /** Espacio en el que se mezclan dos colores de una función (degradados): lineal en Oklab o en K/S (Kubelka-Munk). */
    public enum Mezcla { OKLAB, KM, ESPECTRAL }
    public static Mezcla MEZCLA = Mezcla.OKLAB;
    /** Resolución de la mezcla ESPECTRAL: por defecto las 38 bandas; {@code new EspectralG(3)} son 13 bandas. */
    public static EspectralG ESP = new EspectralG(1);

    static Pigmento mezcla(Pigmento p, Pigmento q, double t) {
        double op = p.opacidad() + (q.opacidad() - p.opacidad()) * t;
        if (MEZCLA == Mezcla.ESPECTRAL && (t <= 0 || (p.L() == q.L() && p.a() == q.a() && p.b() == q.b()))) return new Pigmento(p.L(), p.a(), p.b(), op);
        if (MEZCLA == Mezcla.ESPECTRAL && t >= 1) return new Pigmento(q.L(), q.a(), q.b(), op);
        if (MEZCLA == Mezcla.ESPECTRAL) {
            double[] a = new double[3], b = new double[3], o = new double[3];
            Oklab.aLineal(p.L(), p.a(), p.b(), a); Oklab.aLineal(q.L(), q.a(), q.b(), b);
            for (int i = 0; i < 3; i++) { a[i] = Math.max(0, Math.min(1, a[i])); b[i] = Math.max(0, Math.min(1, b[i])); }
            double[] m = ESP.mezcla(a, b, 1 - t, t);
            Oklab.desdeLineal(m[0], m[1], m[2], o);
            return new Pigmento(o[0], o[1], o[2], op);
        }
        if (MEZCLA == Mezcla.KM) {
            double[] a = new double[3], b = new double[3], o = new double[3], m = new double[3];
            Oklab.aLineal(p.L(), p.a(), p.b(), a); Oklab.aLineal(q.L(), q.a(), q.b(), b);
            for (int i = 0; i < 3; i++) {
                double ra = Math.max(0.003, Math.min(0.997, a[i])), rb = Math.max(0.003, Math.min(0.997, b[i]));
                double ka = (1 - ra) * (1 - ra) / (2 * ra), kb = (1 - rb) * (1 - rb) / (2 * rb);
                double x = ka + (kb - ka) * t;
                m[i] = 1 + x - Math.sqrt(x * x + 2 * x);
            }
            Oklab.desdeLineal(m[0], m[1], m[2], o);
            return new Pigmento(o[0], o[1], o[2], op);
        }
        return new Pigmento(p.L() + (q.L() - p.L()) * t, p.a() + (q.a() - p.a()) * t, p.b() + (q.b() - p.b()) * t, op);
    }

    /** x ∈ [0, 1] → Pigmento (el equivalente en float de {@code color.Degradado}). */
    @FunctionalInterface public interface Degradado { Pigmento en(double x); }

    /**
     * Una Gota con las cinco funciones en pigmentos (la espina se toma constante: color del centro). Es una {@link Geometria}
     * más: los pigmentos (Oklab) se entregan en el modelo que pide quien compone, y las opciones son las de {@code aporta}.
     */
    public static Geometria gota(Gota gota, Degradado normal1, Degradado contra1, Degradado normal2, Degradado contra2, double altura) {
        return new GotaPigmento(gota, normal1, contra1, normal2, contra2, altura);
    }

    private static final class GotaPigmento implements Geometria {
        private final Gota gota;
        private final Degradado normal1, contra1, normal2, contra2;
        private final double altura;
        private final ConcurrentMap<Opciones, double[]> cortes = new ConcurrentHashMap<>();     // c1 y c3 dependen de la tira

        GotaPigmento(Gota gota, Degradado normal1, Degradado contra1, Degradado normal2, Degradado contra2, double altura) {
            this.gota = java.util.Objects.requireNonNull(gota, "gota");
            this.normal1 = normal1; this.contra1 = contra1; this.normal2 = normal2; this.contra2 = contra2;
            this.altura = altura;
        }

        @Override public Rectangle2D bounds() { return gota.bounds(); }
        @Override public Shape silueta() { Shape b = Contorno.de(gota).borde(); return b != null ? b : new Path2D.Double(); }
        @Override public String label() { return null; }
        @Override public double altura() { return altura; }
        @Override public List<? extends Camino> caminos() { return List.of(gota); }

        @Override public void aporta(double x, double y, Opciones op, Modelo modelo, Consumer<Aporte> out) {
            final double[] ac = cortes.computeIfAbsent(op, o -> { var c = o.tira().cortes(gota); return new double[] { c.c1(), c.c3() }; });
            final double[] m = new double[3];
            op.solape().capas(gota, Coordenadas.de(gota, op), x, y, capa -> {
                Pigmento c = color(capa.punto(), ac[0], ac[1]);
                modelo.desde(Modelo.OKLAB, c.L, c.a, c.b, m);
                out.accept(new Aporte((float) m[0], (float) m[1], (float) m[2], (float) c.opacidad, capa.cobertura(), altura));
            });
        }

        private Pigmento color(Punto p, double a1, double a3) {
            var uv = p.uv();
            double[] d = Coordenadas.discoTapa(uv, a1, a3);
            if (d != null) {
                boolean primera = d[2] == 0;
                double s = Math.min(1, Math.hypot(d[0], d[1])), th = Math.atan2(d[1], d[0]);
                return mezcla((primera ? normal1 : normal2).en(s), (primera ? contra1 : contra2).en(s), th / Math.PI);
            }
            double u = Math.max(0, Math.min(1, uv.u()));
            double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1)));
            boolean haciaContra = u <= 0.5;
            double x = haciaContra ? 1 - 2 * u : 2 * u - 1;
            return mezcla((haciaContra ? contra1 : normal1).en(x), (haciaContra ? contra2 : normal2).en(x), v);
        }
    }
}
