import coordenadas.Punto;
import coordenadas.Opciones;
import forma.Gota;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;

/**
 * PROTOTIPO #86 (paralelo a {@link Aporte}, no la toca): un aporte cuyo color es una reflectancia espectral (n bandas, 13 con
 * {@code EspectralG(3)}) en lugar de tres números. Además del color lleva dos parámetros de pigmento que llegan hasta la
 * {@link RejillaE}: la dispersión {@code s} (S de Kubelka-Munk, escalar por pigmento; con S = 1 todos los pigmentos cubren igual) y el
 * espesor de la capa (sustituye a «opacidad × XMAX»). Cobertura y altura siguen siendo canales separados. La fuerza de tinte solo
 * interviene al mezclar dos pigmentos (el degradado de una gota), así que no viaja con el aporte. El degradado mezcla las
 * reflectancias directamente en K y S (sin pasar por RGB) y la Rejilla las compone por capas con Kubelka-Munk banda a banda,
 * con espesor óptico s · espesor.
 */
public record AporteE(double[] r, double s, double espesor, double cobertura, double altura) {

    /** Resolución espectral de todo el prototipo. */
    public static EspectralG ESP = new EspectralG(3);

    /** Color de un punto: reflectancia a espesor infinito (por banda), dispersión, fuerza de tinte y espesor de la capa. */
    public record ColorE(double[] r, double s, double tinte, double espesor) {
        static ColorE mezcla(ColorE p, ColorE q, double t) {
            double e = p.espesor + (q.espesor - p.espesor) * t;
            if (t <= 0 || p.r == q.r) return new ColorE(p.r, p.s, p.tinte, e);
            if (t >= 1) return new ColorE(q.r, q.s, q.tinte, e);
            EspectralG.RS m = ESP.mezclaRS(p.r, q.r, 1 - t, t, p.s, q.s, p.tinte, q.tinte);
            return new ColorE(m.r(), m.s(), p.tinte + (q.tinte - p.tinte) * t, e);
        }
    }

    /** x ∈ [0, 1] → ColorE. */
    @FunctionalInterface public interface Degradado { ColorE en(double x); }

    public interface GeometriaE {
        Rectangle2D bounds();
        void aporta(double x, double y, Consumer<AporteE> out);
    }

    /** Una Gota con las cinco funciones y la espina «lineal» (sin corrección), como {@link Aporte#gota}. */
    public static GeometriaE gota(Gota gota, Degradado normal1, Degradado contra1, Degradado normal2, Degradado contra2, double altura, Opciones op) {
        return gota(gota, normal1, contra1, null, normal2, contra2, altura, op);
    }

    /**
     * Una Gota con las cinco funciones, en el orden de {@code Colores.Funciones}. La espina (función de v ∈ [0, 1] entre los dos
     * centros; {@code null} = lineal) entra como en {@code Colores.CadenaFunciones}: cada mitad del cuerpo es un parche de Coons con
     * el borde exterior deducido lineal, que se reduce a la mezcla de los dos radios a lo largo de v más la corrección
     * {@code (1 − x) · (espina(v) − mezcla lineal de los centros)}. La corrección se aplica al espesor, a la dispersión S y al color
     * (en K/S por banda, donde la mezcla es lineal; se recorta a K/S ≥ 0 y S ≥ 0,001): así la carga del pincel puede cambiar a lo largo de la
     * pincelada con una espina hecha con {@link Carga}. Si la espina es justo la mezcla lineal de sus extremos, o su reflectancia es la misma
     * en todo v, el color no se toca (solo el espesor). Las tapas siguen siendo constantes.
     */
    public static GeometriaE gota(Gota gota, Degradado normal1, Degradado contra1, Degradado espina, Degradado normal2, Degradado contra2, double altura, Opciones op) {
        final var cortes = op.tira().cortes(gota);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        final ColorE ce1 = espina == null ? null : espina.en(0), ce2 = espina == null ? null : espina.en(1);
        return new GeometriaE() {
            @Override public Rectangle2D bounds() { return gota.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                op.solape().capas(gota, coordenadas.Coordenadas.de(gota, op), x, y, capa -> {
                    ColorE c = color(capa.punto());
                    out.accept(new AporteE(c.r, c.s, c.espesor, capa.cobertura(), altura));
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
                ColorE c = ColorE.mezcla((haciaContra ? contra1 : normal1).en(x), (haciaContra ? contra2 : normal2).en(x), v);
                if (espina == null) return c;
                ColorE ev = espina.en(v), lin = ColorE.mezcla(ce1, ce2, v);
                double w = 1 - x, esp = Math.max(0, c.espesor + w * (ev.espesor - lin.espesor));
                double[] r = c.r;
                double ds = ev.s - lin.s;
                boolean igual = ev.r == lin.r && ds == 0;
                if (!igual) { igual = ds == 0; for (int i = 0; igual && i < r.length; i++) igual = ev.r[i] == lin.r[i]; }
                if (igual) return new ColorE(r, c.s, c.tinte, esp);
                double[] o = new double[r.length];
                for (int i = 0; i < r.length; i++) {
                    double k = ks(r[i]) + w * (ks(ev.r[i]) - ks(lin.r[i]));
                    o[i] = k <= 0 ? 1 : 1 + k - Math.sqrt(k * k + 2 * k);
                }
                return new ColorE(o, Math.max(1e-3, c.s + w * ds), c.tinte, esp);
            }
            /** K/S de una reflectancia a espesor infinito (Kubelka-Munk). */
            double ks(double r) { r = Math.max(1e-6, Math.min(1, r)); return (1 - r) * (1 - r) / (2 * r); }
        };
    }
}
