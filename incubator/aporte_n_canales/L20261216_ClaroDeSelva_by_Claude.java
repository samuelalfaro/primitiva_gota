import forma.Gota;
import forma.Perfil;
import java.awt.geom.Point2D;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Lámina libre de Claude, duotono y sin tramas: un claro de selva visto entre hojas. Mandan las formas: dos tintas planas,
 * unas hojas que se superponen (donde se cruzan las tintas se oscurecen: el verde profundo nace de un teal y un ocre) y
 * unas nervaduras que «calan» y dejan pasar el papel. Cada hoja son dos gotas que comparten el vientre, porque el radio de
 * una gota es monótono y una hoja es ancha en medio y acaba en punta por los dos lados.
 * <p>
 * Los pigmentos ({@link #TEAL} y {@link #OCRE}) son, de nuevo, lo único de color.
 */
public class L20261216_ClaroDeSelva_by_Claude {
    static final int W = 1000, H = 1400, N = 3;

    /** Receta CMYK de cada tinta a plena carga (C, M, Y, K). */
    static final float[] TEAL = { 0.92f, 0.12f, 0.42f, 0.12f }, OCRE = { 0.00f, 0.28f, 0.92f, 0.04f };

    static Point2D.Double lerp(Point2D.Double a, Point2D.Double b, double t) { return new Point2D.Double(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t); }

    /** Un tramo de una Bézier cúbica (p0, p1, p2, p3) entre t = a y t = b, como camino de gota con radios r1 → r2. */
    static Gota tramo(Point2D.Double[] p, double a, double b, double r1, double r2, Perfil perfil) {
        Point2D.Double[] q = subdivide(subdivide(p, b, true), a / b, false);
        return Gota.curva(q[0], r1, new Gota.Vec(q[1].x - q[0].x, q[1].y - q[0].y), q[3], r2, new Gota.Vec(q[2].x - q[3].x, q[2].y - q[3].y), perfil);
    }

    /** De Casteljau: el tramo [0, t] (izquierda) o [t, 1] (derecha) de la cúbica p. */
    static Point2D.Double[] subdivide(Point2D.Double[] p, double t, boolean izquierda) {
        Point2D.Double a = lerp(p[0], p[1], t), b = lerp(p[1], p[2], t), c = lerp(p[2], p[3], t), d = lerp(a, b, t), e = lerp(b, c, t), f = lerp(d, e, t);
        return izquierda ? new Point2D.Double[] { p[0], a, d, f } : new Point2D.Double[] { f, e, c, p[3] };
    }

    static Point2D.Double punto(Point2D.Double[] p, double t) { return subdivide(p, t, true)[3]; }

    static Point2D.Double dir(Point2D.Double[] p, double t) {
        double u = 1 - t;
        double x = 3 * (u * u * (p[1].x - p[0].x) + 2 * u * t * (p[2].x - p[1].x) + t * t * (p[3].x - p[2].x));
        double y = 3 * (u * u * (p[1].y - p[0].y) + 2 * u * t * (p[2].y - p[1].y) + t * t * (p[3].y - p[2].y));
        double n = Math.hypot(x, y);
        return new Point2D.Double(x / n, y / n);
    }

    /** La unión de dos capas como una sola: en cada punto, la de mayor cobertura. Así el vientre compartido no se imprime dos veces. */
    static L20261216_Medusas_by_Claude.Capa union(L20261216_Medusas_by_Claude.Capa x, L20261216_Medusas_by_Claude.Capa y) {
        AporteN.Geo geo = (px, py, out) -> {
            AporteN[] mejor = { null };
            java.util.function.Consumer<AporteN> elige = a -> { if (mejor[0] == null || a.cobertura() > mejor[0].cobertura()) mejor[0] = a; };
            x.geo().aporta(px, py, elige);
            y.geo().aporta(px, py, elige);
            if (mejor[0] != null) out.accept(mejor[0]);
        };
        return new L20261216_Medusas_by_Claude.Capa(x.caja().createUnion(y.caja()), geo);
    }

    /**
     * Una hoja de largo L que sale de (bx, by) hacia el ángulo grados (0 = derecha, -90 = arriba) y se arquea curva grados.
     * tinta 0 = teal, 1 = ocre; densidad de la tinta; la nervadura cala.
     */
    static void hoja(List<L20261216_Medusas_by_Claude.Capa> out, double bx, double by, double grados, double L, double curva, double ancho, int tinta, float dens, double altura) {
        double a0 = Math.toRadians(grados), a1 = Math.toRadians(grados + curva);
        Point2D.Double[] p = { new Point2D.Double(bx, by), new Point2D.Double(bx + Math.cos(a0) * L / 3, by + Math.sin(a0) * L / 3), null, null };
        Point2D.Double fin = new Point2D.Double(bx + L * (Math.cos(a0) + Math.cos(a1)) / 2, by + L * (Math.sin(a0) + Math.sin(a1)) / 2);
        p[3] = fin;
        p[2] = new Point2D.Double(fin.x - Math.cos(a1) * L / 3, fin.y - Math.sin(a1) * L / 3);
        final double s = 0.42, w = ancho * L;
        Perfil suave = Perfil.tangentes(0, 0);
        float a = tinta == 0 ? dens : 0, b = tinta == 1 ? dens : 0;
        out.add(union(L20261216_Medusas_by_Claude.plana(tramo(p, 0, s, 1.2, w, suave), a, b, 1, altura),
                      L20261216_Medusas_by_Claude.plana(tramo(p, s, 1, w, 1.0, suave), a, b, 1, altura)));
        // nervadura central y nervios laterales: calados (dejan ver el papel)
        out.add(L20261216_Medusas_by_Claude.plana(tramo(p, 0, 0.94, Math.max(1.4, 0.0045 * L), 0.6, Perfil.recto()), 0, 0, -1, altura + 0.5));
        int pares = 4 + (int) (L / 150);
        for (int i = 1; i <= pares; i++) {
            double t = 0.08 + 0.78 * i / (pares + 1.0), ancho_t = w * Math.pow(Math.sin(Math.PI * Math.min(1, t / (2 * s) * (t < s ? 1 : 1))), 0.8);
            Point2D.Double c = punto(p, t), d = dir(p, t);
            for (int lado = -1; lado <= 1; lado += 2) {
                double ang = Math.atan2(d.y, d.x) + lado * Math.toRadians(52), largo = Math.max(8, 0.78 * ancho_t / Math.sin(Math.toRadians(52)) * (1 - 0.35 * t));
                out.add(L20261216_Medusas_by_Claude.plana(L20261216_Medusas_by_Claude.recta(c.x, c.y, Math.max(0.9, 0.0016 * L), c.x + Math.cos(ang) * largo, c.y + Math.sin(ang) * largo, 0.5), 0, 0, -1, altura + 0.5));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."), perfil = new File(args.length > 1 ? args[1] : "FOGRA39L_coated.icc");
        dir.mkdirs();
        Random rnd = new Random(20261216);
        List<L20261216_Medusas_by_Claude.Capa> capas = new ArrayList<>();
        // el sol (ocre macizo) y una luna pálida de teal, que al cruzarse dan verde
        capas.add(L20261216_Medusas_by_Claude.plana(L20261216_Medusas_by_Claude.recta(660, 520, 230, 660.4, 520.4, 230), 0, 1, 1, 0));
        capas.add(L20261216_Medusas_by_Claude.plana(L20261216_Medusas_by_Claude.recta(380, 430, 310, 380.4, 430.4, 310), 0.26f, 0, 1, 1));
        // grupos de hojas: origen, ángulos y largos
        double[][] grupos = {
            // bx, by, ángulo inicial, paso, número, largo mínimo, largo máximo
            { 40, 1430, -84, 17, 4, 760, 1020 },       // abajo a la izquierda, abanico hacia arriba y a la derecha
            { 960, 1430, -96, -17, 4, 740, 1000 },     // abajo a la derecha, hacia arriba y a la izquierda
            { 500, 1470, -104, 14, 3, 430, 580 },      // abajo en el centro, más cortas
            { -20, -30, 76, -16, 3, 560, 820 },        // arriba a la izquierda, colgando
            { 1020, -30, 104, 16, 2, 520, 720 },       // arriba a la derecha, colgando
        };
        double altura = 10;
        for (int gi = 0; gi < grupos.length; gi++) {
            double[] g = grupos[gi];
            for (int i = 0; i < (int) g[4]; i++) {
                double ang = g[2] + i * g[3] + (rnd.nextDouble() - 0.5) * 5, L = g[5] + (g[6] - g[5]) * rnd.nextDouble();
                double lado = Math.cos(Math.toRadians(ang)) >= 0 ? 1 : -1;
                int tinta = (i + gi) % 2;
                float dens = tinta == 0 ? 0.82f + 0.1f * (float) rnd.nextDouble() : 0.58f + 0.12f * (float) rnd.nextDouble();
                hoja(capas, g[0], g[1], ang, L, lado * (6 + 12 * rnd.nextDouble()), 0.10 + 0.045 * rnd.nextDouble(), tinta, dens, altura);
                altura += 2;
            }
        }
        RejillaN r = new RejillaN(N, () -> new Modelo.Placas(2));
        for (var c : capas) r.aporta(c.caja(), c.geo());
        float[][] placas = r.entinta(W, H);
        // sin tramas: tintas planas. El ocre queda un poco corrido, como en una máquina que no ajusta
        float[][] cmyk = Estampa.duotono(placas, N, W, H, null, new Estampa.Ajuste[] { Estampa.Ajuste.NINGUNO, new Estampa.Ajuste(2.5, -1.5, 0.1) }, TEAL, OCRE);
        File tif = new File(dir, "20261216_ClaroDeSelva_render01_by_Claude.tif");
        TiffCmyk.escribe(cmyk, W, H, perfil, tif);
        System.out.println(tif.getAbsolutePath() + " " + tif.length() / 1024 + " KB");
    }
}
