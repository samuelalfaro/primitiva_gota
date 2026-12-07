import pintado.PruebaCarga;
import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import pintado.AporteE;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import javax.imageio.ImageIO;
import pintado.Carga;
import pintado.Rejilla;
import pintado.RejillaE;
import utils.Ruido2D;

/**
 * L20261203_Marea_by_Claude — un atardecer sobre el mar para probar a la vez los pinceles nuevos: la carga del pincel ({@link Carga}) que cambia a lo largo
 * de la pincelada (espina con color, con los extremos iguales a los centros de los radios) y el ruido simplex ({@link Ruido2D}) en coordenadas uv
 * como pincel seco, con un umbral que sube hacia los bordes laterales para que la pintura se deshaga hacia ellos (idea de Samuel,
 * {@link PruebaPinceladaSeca}). Cielo: cinco pinceladas anchas de azul-rojo a amarillo, con más naranja hacia el sol; mar: ocho pinceladas
 * onduladas que se calientan hacia el reflejo; reflejo: pinceladas cortas. Mezcla por volumen. Escribe marea_by_claude.png.
 */
public class L20261203_Marea_by_Claude {
    static final int W = 900, H = 620, FONDO = 0xFFF5F1E8;
    static final Carga.Pigmento[] P = PruebaCarga.P;   // azul, amarillo, rojo

    static double suave(double a, double b, double x) { double t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    /**
     * Pincel seco: toma la geometría {@code in} y multiplica su espesor por una máscara de ruido en uv (a lo largo = v·d, a lo ancho = l·radio):
     * el umbral sube de {@code u0} en la espina a {@code u0 + sube} en los bordes laterales, así que la pintura se rompe hacia ellos.
     */
    static AporteE.GeometriaE seca(Gota g, AporteE.GeometriaE in, Point2D c1, Point2D c2, DoubleBinaryOperator ruido, double desfase, double u0, double sube, Opciones op) {
        final var cortes = op.tira().cortes(g);
        final double a1 = cortes.c1(), a3 = cortes.c3(), d = c1.distance(c2);
        return new AporteE.GeometriaE() {
            @Override public Rectangle2D bounds() { return in.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                final double[] m = { 1 };
                boolean[] hay = { false };
                op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
                    if (hay[0]) return;
                    hay[0] = true;
                    var uv = capa.punto().uv();
                    double[] t = Coordenadas.discoTapa(uv, a1, a3);
                    double along, lat, l;
                    if (t != null) { boolean p = t[2] == 0; along = p ? -t[1] : d + t[1]; lat = t[0]; l = Math.min(1, Math.abs(t[0])); }
                    else {
                        double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1))), u = Math.max(0, Math.min(1, uv.u()));
                        along = v * d; lat = 2 * u - 1; l = Math.abs(lat);
                    }
                    double nu = ruido.applyAsDouble(along + desfase, lat * 40 + desfase * 0.37);
                    double thr = u0 + sube * Math.pow(l, 1.5);
                    m[0] = suave(thr - 0.06, thr + 0.06, nu);
                });
                in.aporta(x, y, a -> out.accept(new AporteE(a.r(), a.s(), a.espesor() * m[0], a.cobertura(), a.altura())));
            }
        };
    }

    static Gota curva(Point2D c1, double r1, Point2D c2, double r2, Vec v1, Vec v2) { return Gota.curva(c1, r1, v1, c2, r2, v2, Perfil.recto()); }

    /** Una pincelada con la carga w1 → w2 (azul, amarillo, rojo) más un pico {@code extra} (suma de pesos) hacia v ≈ 0,68, que se anula en los extremos. */
    static void pincel(RejillaE rj, Gota g, Point2D c1, Point2D c2, double[] w1, double[] w2, double[] extra, DoubleUnaryOperator ley,
                       DoubleBinaryOperator ruido, double desfase, double u0, double sube, double altura) {
        double e0 = ley.applyAsDouble(0), e1 = ley.applyAsDouble(1);
        AporteE.Degradado r1 = Carga.carga(P, w1, Carga.Concentracion.VOLUMEN, x -> e0 * (1 - 0.65 * x * x));
        AporteE.Degradado r2 = Carga.carga(P, w2, Carga.Concentracion.VOLUMEN, x -> e1 * (1 - 0.65 * x * x));
        AporteE.Degradado espina = Carga.carga(P, v -> {
            double pico = Math.pow(Math.sin(Math.PI * Math.pow(v, 1.8)), 6);
            double[] w = new double[3];
            for (int i = 0; i < 3; i++) w[i] = Math.max(0, w1[i] + (w2[i] - w1[i]) * v + extra[i] * pico);
            return w;
        }, Carga.Concentracion.VOLUMEN, x -> ley.applyAsDouble(x));
        // la espina recibe v ∈ [0, 1] y devuelve el espesor de la ley en v: se usa el mismo argumento
        AporteE.Degradado esp = v -> { var m = espina.en(v); return new AporteE.ColorE(m.r(), m.s(), m.tinte(), ley.applyAsDouble(v)); };
        var geo = AporteE.gota(g, r1, r1, esp, r2, r2, altura, Opciones.POR_DEFECTO);
        rj.aporta(ruido == null ? geo : seca(g, geo, c1, c2, ruido, desfase, u0, sube, Opciones.POR_DEFECTO));
    }

    static DoubleUnaryOperator agota(double a, double b) { return v -> b + (a - b) * Math.pow(1 - v, 1.4); }

    static final double[] SIN = { 0, 0, 0 };

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        DoubleBinaryOperator cielo = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 38));
        DoubleBinaryOperator mar = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 22));
        Vec cero = new Vec(0, 0);

        // cielo: cinco pinceladas anchas, del azul-rojo de arriba al amarillo del horizonte; más naranja a la derecha, hacia el sol
        double[][] y = { { 40, 36 }, { 115, 120 }, { 185, 188 }, { 250, 252 }, { 300, 300 } }, rad = { { 62, 62 }, { 58, 56 }, { 55, 52 }, { 48, 44 }, { 40, 36 } };
        double[][][] w = {
            { { 0.75, 0.0, 0.25 }, { 0.55, 0.15, 0.30 } }, { { 0.55, 0.05, 0.4 }, { 0.2, 0.4, 0.4 } }, { { 0.3, 0.2, 0.5 }, { 0.0, 0.55, 0.45 } },
            { { 0.1, 0.45, 0.45 }, { 0.0, 0.8, 0.2 } }, { { 0.0, 0.7, 0.3 }, { 0.0, 0.95, 0.05 } } };
        for (int i = 0; i < 5; i++) {
            Point2D a = new Point2D.Double(-70, y[i][0]), b = new Point2D.Double(970, y[i][1]);
            pincel(rj, curva(a, rad[i][0], b, rad[i][1], new Vec(260, -6), new Vec(-260, 6)), a, b, w[i][0], w[i][1], new double[] { 0, 0.15, 0.2 }, agota(0.42, 0.2),
                   cielo, 31 * i, 0.18, 0.5, 0.1 + 0.01 * i);
        }
        // sol
        Point2D s1 = new Point2D.Double(640, 300), s2 = new Point2D.Double(640, 304);
        pincel(rj, curva(s1, 64, s2, 64, cero, cero), s1, s2, new double[] { 0, 0.92, 0.08 }, new double[] { 0, 0.85, 0.15 }, SIN, v -> 0.7, null, 0, 0, 0, 0.3);

        // mar: ocho pinceladas de más lejos a más cerca, azul oscuro con un calentón hacia el reflejo; el pincel se seca más cuanto más cerca
        for (int i = 0; i < 8; i++) {
            double t = i / 7.0, yy = 335 + 270 * Math.pow(t, 1.15), r = 20 + 30 * t;
            Point2D a = new Point2D.Double(-70, yy + 6 * Math.sin(i * 1.7)), b = new Point2D.Double(970, yy - 8 * Math.cos(i * 1.3));
            double[] w1 = { 0.8 - 0.1 * t, 0.0, 0.2 + 0.1 * t }, w2 = { 0.65 - 0.1 * t, 0.12, 0.23 };
            pincel(rj, curva(a, r, b, r * 0.9, new Vec(250, -18 - 10 * t), new Vec(-250, 20 + 10 * t)), a, b, w1, w2, new double[] { -0.6, 0.6 + 0.2 * t, 0.2 }, agota(0.5, 0.25),
                   mar, 53 * i, 0.15 + 0.1 * t, 0.45 + 0.2 * t, 0.4 + 0.01 * i);
        }
        // reflejo del sol: pinceladas horizontales cortas, cada vez más anchas
        for (int i = 0; i < 14; i++) {
            double t = i / 13.0, yy = 345 + 245 * t, len = 28 + 120 * t * (0.7 + 0.3 * Math.sin(i * 2.3));
            double cx = 640 + 30 * Math.sin(i * 1.9) * (0.4 + t);
            Point2D a = new Point2D.Double(cx - len, yy), b = new Point2D.Double(cx + len, yy + 2);
            pincel(rj, curva(a, 2.5 + 4 * t, b, 2 + 4 * t, cero, cero), a, b, new double[] { 0, 0.85, 0.15 }, new double[] { 0, 0.7, 0.3 }, SIN, v -> 0.3, null, 0, 0, 0, 0.7);
        }

        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        var st = rj.prensa(im);
        ImageIO.write(im, "png", new File(dir, "marea_by_claude.png"));
        System.out.printf("marea_by_claude.png: %.1f s, profundidad máxima %d%n", st.nanos() / 1e9, st.maxProfundidad());
    }
}
