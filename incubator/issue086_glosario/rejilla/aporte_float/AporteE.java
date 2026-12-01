import coordenadas.Punto;
import coordenadas.Opciones;
import forma.Gota;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;

/**
 * PROTOTIPO #86 (paralelo a {@link Aporte}, no la toca): un aporte cuyo color es una reflectancia espectral (n bandas, 13 con
 * {@code EspectralG(3)}) en lugar de tres números. Opacidad, cobertura y altura siguen siendo canales separados. El degradado de una
 * gota mezcla las reflectancias directamente en K/S (sin pasar por RGB) y la {@link RejillaE} las compone por capas con
 * Kubelka-Munk banda a banda.
 */
public record AporteE(double[] r, double opacidad, double cobertura, double altura) {

    /** Resolución espectral de todo el prototipo. */
    public static EspectralG ESP = new EspectralG(3);

    /** Color de un punto: reflectancia a espesor infinito (por banda) y opacidad (espesor de la capa). */
    public record ColorE(double[] r, double opacidad) {
        static ColorE mezcla(ColorE p, ColorE q, double t) {
            double op = p.opacidad + (q.opacidad - p.opacidad) * t;
            if (t <= 0 || p.r == q.r) return new ColorE(p.r, op);
            if (t >= 1) return new ColorE(q.r, op);
            return new ColorE(ESP.mezclaR(p.r, q.r, 1 - t, t), op);
        }
    }

    /** x ∈ [0, 1] → ColorE. */
    @FunctionalInterface public interface Degradado { ColorE en(double x); }

    public interface GeometriaE {
        Rectangle2D bounds();
        void aporta(double x, double y, Consumer<AporteE> out);
    }

    /** Una Gota con las cinco funciones (la espina se toma constante: color del centro), como {@link Aporte#gota}. */
    public static GeometriaE gota(Gota gota, Degradado normal1, Degradado contra1, Degradado normal2, Degradado contra2, double altura, Opciones op) {
        final var cortes = op.tira().cortes(gota);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        return new GeometriaE() {
            @Override public Rectangle2D bounds() { return gota.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                op.solape().capas(gota, coordenadas.Coordenadas.de(gota, op), x, y, capa -> {
                    ColorE c = color(capa.punto());
                    out.accept(new AporteE(c.r, c.opacidad, capa.cobertura(), altura));
                });
            }
            ColorE color(Punto p) {
                var uv = p.uv();
                double[] d = coordenadas.Coordenadas.discoTapa(uv, a1, a3);
                if (d != null) {
                    boolean primera = d[2] == 0;
                    double s = Math.min(1, Math.hypot(d[0], d[1])), th = Math.atan2(d[1], d[0]);
                    return ColorE.mezcla((primera ? normal1 : normal2).en(s), (primera ? contra1 : contra2).en(s), th / Math.PI);
                }
                double u = Math.max(0, Math.min(1, uv.u()));
                double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1)));
                boolean haciaContra = u <= 0.5;
                double x = haciaContra ? 1 - 2 * u : 2 * u - 1;
                return ColorE.mezcla((haciaContra ? contra1 : normal1).en(x), (haciaContra ? contra2 : normal2).en(x), v);
            }
        };
    }
}
