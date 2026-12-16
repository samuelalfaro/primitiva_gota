import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Lámina libre de Claude, duotono y para imprenta: medusas a la deriva entre un cielo de coral y un fondo de azul de Prusia.
 * Son dos tintas y dos placas, cada una con su trama (45° y 15°) y un pequeño desajuste, y se expresan en CMYK mediante una
 * receta por tinta; el resultado va a un TIFF CMYK con perfil. Donde las tintas se sobreimprimen salen los violetas y
 * los pardos, y las medusas «calan» el fondo para brillar: son papel y coral donde el mar es índigo.
 * <p>
 * El carácter lo da la elección de pigmentos ({@link #PRUSIA} y {@link #CORAL}), que son los dos únicos parámetros de color.
 */
public class L20261216_Medusas_by_Claude {
    static final int W = 1000, H = 1400, N = 3;

    /** Receta CMYK de cada tinta a plena carga (C, M, Y, K). */
    static final float[] PRUSIA = { 0.98f, 0.55f, 0.10f, 0.30f }, CORAL = { 0.00f, 0.72f, 0.38f, 0.00f };

    record Capa(Rectangle2D caja, AporteN.Geo geo) {}

    /** Una gota con un degradado de tintas [A, B] a lo largo de su trayectoria. {@code cantidad < 0} cala; {@code >= 0} sobreimprime. */
    static Capa capa(Gota g, float a1, float b1, float a2, float b2, double cantidad, double altura) {
        Opciones op = Opciones.POR_DEFECTO;
        var cortes = op.tira().cortes(g);
        var coord = Coordenadas.de(g, op);
        final double c1 = cortes.c1(), c3 = cortes.c3();
        AporteN.Geo geo = (x, y, out) -> op.solape().capas(g, coord, x, y, capa -> {
            double v = Math.max(0, Math.min(1, (capa.punto().uv().v() - c1) / (c3 - c1)));
            out.accept(new AporteN(new float[] { (float) (a1 + (a2 - a1) * v), (float) (b1 + (b2 - b1) * v) }, (float) cantidad, capa.cobertura(), altura));
        });
        return new Capa(g.bounds(), geo);
    }

    /** Como {@link #capa}, pero el degradado va de arriba abajo de la caja de la gota (para formas casi redondas, sin trayectoria clara). */
    static Capa capaY(Gota g, float a1, float b1, float a2, float b2, double cantidad, double altura) {
        Opciones op = Opciones.POR_DEFECTO;
        var coord = Coordenadas.de(g, op);
        Rectangle2D b = g.bounds();
        final double y0 = b.getMinY(), alto = b.getHeight();
        AporteN.Geo geo = (x, y, out) -> op.solape().capas(g, coord, x, y, capa -> {
            double v = Math.max(0, Math.min(1, (y - y0) / alto));
            out.accept(new AporteN(new float[] { (float) (a1 + (a2 - a1) * v), (float) (b1 + (b2 - b1) * v) }, (float) cantidad, capa.cobertura(), altura));
        });
        return new Capa(b, geo);
    }

    static Capa plana(Gota g, float a, float b, double cantidad, double altura) { return capa(g, a, b, a, b, cantidad, altura); }

    static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    static Gota curva(double x1, double y1, double r1, double tx1, double ty1, double x2, double y2, double r2, double tx2, double ty2) {
        return Gota.curva(new Point2D.Double(x1, y1), r1, new Gota.Vec(tx1, ty1), new Point2D.Double(x2, y2), r2, new Gota.Vec(tx2, ty2), Perfil.recto());
    }

    /** Una medusa de radio R en (x, y); lejania 0 = cerca, 1 = lejos (más pequeña y más pálida, y queda por detrás). */
    static void medusa(List<Capa> out, Random rnd, double x, double y, double R, double lejania, double altura) {
        final float d = (float) (1 - 0.55 * lejania);
        final double borde = y + 0.55 * R;                         // la altura del labio de la campana
        // los tentáculos: finos, largos y ondulados, desde el labio
        int tentaculos = 9 + (int) (R / 14);
        for (int i = 0; i < tentaculos; i++) {
            double dx = (i + 0.5) / tentaculos * 1.5 - 0.75, bx = x + dx * R, by = borde + 0.02 * R;
            double L = R * (1.3 + 1.9 * rnd.nextDouble()), ex = bx + R * (rnd.nextDouble() - 0.5) * 1.4;
            double r1 = Math.max(1.0, 0.022 * R), r2 = Math.max(0.5, 0.007 * R);
            out.add(capa(curva(bx, by, r1, R * (rnd.nextDouble() - 0.5) * 1.0, L * 0.95, ex, by + L, r2, R * (rnd.nextDouble() - 0.5) * 0.8, L * 0.95),
                    0, 0.9f * d, 0, 0.22f * d, -1, altura));
        }
        // los brazos orales: tres cintas más gruesas y cortas en el centro
        for (int i = -1; i <= 1; i++) {
            double bx = x + i * 0.2 * R, L = R * (0.9 + 0.5 * rnd.nextDouble());
            out.add(capa(curva(bx, borde, 0.05 * R, 0.2 * R * i, L * 0.6, bx + R * 0.3 * (rnd.nextDouble() - 0.5), borde + L, 0.012 * R, -0.25 * R * i, L * 0.6),
                    0, 0.95f * d, 0, 0.4f * d, -1, altura + 0.1));
        }
        // la campana: una cúpula calada, pálida arriba y más densa hacia el borde, y un labio ancho y plano debajo
        out.add(capaY(recta(x, y, 0.8 * R, x, y + 0.04 * R, 0.8 * R), 0, 0.08f * d, 0, 0.75f * d, -1, altura + 0.2));
        out.add(plana(recta(x - 0.64 * R, borde, 0.13 * R, x + 0.64 * R, borde, 0.13 * R), 0, 0.8f * d, -1, altura + 0.25));
        if (R >= 100) {
            // las costillas de la cúpula (sobreimpresas en azul) y las cuatro gónadas, como un trébol
            for (int k = 0; k < 9; k++) {
                double t = (k + 0.5) / 9 * 1.7 - 0.85;
                out.add(plana(recta(x + t * 0.12 * R, y - 0.62 * R, Math.max(0.7, 0.005 * R), x + t * 0.8 * R, borde - 0.12 * R, Math.max(1.0, 0.011 * R)), 1f * d, 0, 1, altura + 0.3));
            }
            double giro = rnd.nextDouble() * Math.PI;
            for (int k = 0; k < 4; k++) {
                double ang = giro + k * Math.PI / 2, ca = Math.cos(ang), sa = Math.sin(ang);
                out.add(plana(recta(x + 0.04 * R * ca, y + 0.12 * R + 0.04 * R * sa, 0.02 * R, x + 0.26 * R * ca, y + 0.12 * R + 0.2 * R * sa, 0.1 * R), 0.7f * d, 0, 1, altura + 0.4));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."), perfil = new File(args.length > 1 ? args[1] : "FOGRA39L_coated.icc");
        dir.mkdirs();
        Random rnd = new Random(20261216);
        List<Capa> capas = new ArrayList<>();
        // el mar: coral arriba, azul de Prusia abajo, mezclados en medio
        capas.add(capa(recta(W / 2.0, -150, 950, W / 2.0, H + 150, 950), 0.0f, 0.38f, 0.92f, 0.0f, 1, 0));
        // medusas de atrás adelante: x, y, radio, lejanía
        double[][] ms = { { 880, 170, 34, 1 }, { 110, 230, 30, 1 }, { 480, 250, 44, .9 }, { 200, 560, 74, .6 }, { 460, 470, 58, .7 }, { 780, 440, 82, .5 },
                          { 230, 1060, 120, .25 }, { 800, 1130, 104, .2 }, { 560, 760, 168, 0 } };
        for (int i = 0; i < ms.length; i++) medusa(capas, rnd, ms[i][0], ms[i][1], ms[i][2], ms[i][3], 10 + 20 * i);
        // nieve marina: motas de papel, algunas de coral
        for (int i = 0; i < 330; i++) {
            double px = rnd.nextDouble() * W, py = rnd.nextDouble() * H, r = 1.6 + 4.2 * Math.pow(rnd.nextDouble(), 2.5);
            boolean coral = py > H * 0.5 && rnd.nextDouble() < 0.3;
            capas.add(plana(recta(px, py, r, px + 0.4, py + 0.4, r), 0, coral ? 0.85f : 0, -0.9, 500));
        }
        RejillaN r = new RejillaN(N, () -> new Modelo.Placas(2));
        for (Capa c : capas) r.aporta(c.caja(), c.geo());
        float[][] placas = r.entinta(W, H);
        // la trama más oscura (la azul) a 45°, la coral a 15°; el coral queda un poco corrido, como en una máquina que no ajusta
        Estampa.Trama[] tramas = { new Estampa.Trama(7, 45), new Estampa.Trama(7, 15) };
        Estampa.Ajuste[] ajustes = { Estampa.Ajuste.NINGUNO, new Estampa.Ajuste(3, -2, 0.15) };
        float[][] cmyk = Estampa.duotono(placas, N, W, H, tramas, ajustes, PRUSIA, CORAL);
        File tif = new File(dir, "20261216_Medusas_render01_by_Claude.tif");
        TiffCmyk.escribe(cmyk, W, H, perfil, tif);
        System.out.println(tif.getAbsolutePath() + " " + tif.length() / 1024 + " KB");
    }
}
