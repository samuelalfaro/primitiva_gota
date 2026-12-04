import coordenadas.Coordenadas;
import coordenadas.Opciones;
import coordenadas.Punto;
import forma.Gota;
import forma.Gota.Vec;
import forma.Perfil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.Arrays;
import java.util.Random;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Estudio #86: una textura 2D procedural de un solo canal (ruido de gradientes tipo Perlin, 4 octavas rotadas) sobre toda la gota, para ver
 * si el cambio entre las tapas polares y la cinta uv se resuelve. Las coordenadas de la textura son físicas: a lo largo de la espina y a lo
 * ancho en unidades de píxel. En la cinta, a lo largo = v local · longitud de la espina, a lo ancho = (2u − 1) · radio; en una tapa, el
 * disco unidad (l, a) de {@link Coordenadas#discoTapa} da a lo ancho = l · radio y a lo largo = ∓ a · radio (a ≥ 0 hacia fuera). Control: la
 * misma textura en coordenadas del plano. En una gota recta de radio constante las dos deben coincidir píxel a píxel (salvo el espejo del
 * lado). Escribe {@code ruido_gota.png}.
 */
public class PruebaRuidoGota {
    static final int W = 1000, H = 760, FONDO = 0xFFF5F1E8;

    /** Ruido de gradientes 2D con 4 octavas, cada una girada un ángulo distinto para disimular la rejilla. Valores en [0, 1]. */
    /** Generador de ruido en [0, 1] con longitud de onda base (para poder cambiar de ruido en las pruebas). */
    interface Ruido { double fbm(double x, double y, double longitudOnda); }

    static final class Perlin implements Ruido {
        final int[] p = new int[512];
        final double[] ang = new double[256];
        Perlin(long semilla) {
            Random r = new Random(semilla);
            int[] t = new int[256]; for (int i = 0; i < 256; i++) t[i] = i;
            for (int i = 255; i > 0; i--) { int j = r.nextInt(i + 1), a = t[i]; t[i] = t[j]; t[j] = a; }
            for (int i = 0; i < 512; i++) p[i] = t[i & 255];
            for (int i = 0; i < 256; i++) ang[i] = r.nextDouble() * 2 * Math.PI;
        }
        double grad(int ix, int iy, double dx, double dy) {
            double a = ang[p[(p[ix & 255] + iy) & 255]];
            return Math.cos(a) * dx + Math.sin(a) * dy;
        }
        double ruido(double x, double y) {
            int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
            double fx = x - ix, fy = y - iy, u = fx * fx * fx * (fx * (6 * fx - 15) + 10), v = fy * fy * fy * (fy * (6 * fy - 15) + 10);
            double a = grad(ix, iy, fx, fy), b = grad(ix + 1, iy, fx - 1, fy), c = grad(ix, iy + 1, fx, fy - 1), d = grad(ix + 1, iy + 1, fx - 1, fy - 1);
            return a + u * (b - a) + v * (c - a) + u * v * (a - b - c + d);   // ≈ [−0,7, 0,7]
        }
        /** 4 octavas de frecuencia ×2,03, amplitud ×0,5 y giro de 37° por octava; resultado en [0, 1]. */
        @Override public double fbm(double x, double y, double longitudOnda) {
            double s = 0, amp = 1, tot = 0, f = 1 / longitudOnda;
            for (int o = 0; o < 4; o++) {
                double a = Math.toRadians(37 * o), c = Math.cos(a), sn = Math.sin(a);
                s += amp * ruido(f * (c * x - sn * y) + 17.3 * o, f * (sn * x + c * y) + 5.1 * o);
                tot += amp; amp *= 0.5; f *= 2.03;
            }
            return Math.max(0, Math.min(1, 0.5 + 0.5 * s / tot / 0.7));
        }
    }

    @FunctionalInterface interface Tex { double en(double along, double lat); }

    static double suave(double a, double b, double x) { double t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    /** Gota con el pigmento fijo y el espesor dado por una textura 2D en coordenadas físicas de la gota (uv) o del plano (control). */
    static AporteE.GeometriaE gotaTex(Gota g, double r1, double r2, double L, double[] pig, Tex tex, boolean enPlano, double c0x, double c0y, double signo, Opciones op) {
        final var cortes = op.tira().cortes(g);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        return new AporteE.GeometriaE() {
            @Override public Rectangle2D bounds() { return g.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
                    double esp;
                    if (enPlano) esp = tex.en(x - c0x, y - c0y);
                    else {
                        var uv = capa.punto().uv();
                        double[] d = Coordenadas.discoTapa(uv, a1, a3);
                        if (d != null) {
                            boolean primera = d[2] == 0;
                            double r = primera ? r1 : r2;
                            esp = tex.en(primera ? -r * d[1] : L + r * d[1], signo * r * d[0]);
                        } else {
                            double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1)));
                            double u = Math.max(0, Math.min(1, uv.u()));
                            esp = tex.en(v * L, signo * (2 * u - 1) * (r1 + (r2 - r1) * v));
                        }
                    }
                    out.accept(new AporteE(pig, 1, esp, capa.cobertura(), 1));
                });
            }
        };
    }

    static Tex suaveTex(Perlin n) { return (a, l) -> 0.03 + 0.37 * n.fbm(a, l, 34); }

    /** Pincel seco: hay pintura donde el ruido supera un umbral que sube a lo largo; borde duro pero irregular. */
    static Tex secoTex(Perlin n, double L) {
        return (a, l) -> {
            double u = 0.30 + 0.35 * Math.max(0, Math.min(1, a / L));
            return 0.02 + 0.38 * suave(u - 0.04, u + 0.04, n.fbm(a, l, 34));
        };
    }

    static Gota recta(double x1, double y, double r1, double x2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y), r1, new Point2D.Double(x2, y), r2, Perfil.recto());
    }

    static BufferedImage lienzo() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        return im;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        double[] azul = TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.AZUL);
        Perlin n = new Perlin(86);
        Opciones op = Opciones.POR_DEFECTO;
        double x1 = 100, x2 = 900, R = 42, L = x2 - x1;

        // calibrado: recta de radio constante, control en el plano frente a uv, con los dos signos del lado
        double[] dif = new double[2]; double[] sg = { 1, -1 };
        for (int k = 0; k < 2; k++) {
            RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
            Gota g1 = recta(x1, 80, R, x2, R), g2 = recta(x1, 220, R, x2, R);
            rj.aporta(gotaTex(g1, R, R, L, azul, suaveTex(n), true, x1, 80, 1, op));
            rj.aporta(gotaTex(g2, R, R, L, azul, suaveTex(n), false, 0, 0, sg[k], op));
            BufferedImage im = lienzo(); rj.prensa(im);
            int max = 0; double sum = 0; long cnt = 0;
            for (int y = -R2(); y <= R2(); y++) for (int x = 40; x < 960; x++) {
                int a = im.getRGB(x, 80 + y), b = im.getRGB(x, 220 + y);
                int m = 0; for (int sh = 0; sh < 24; sh += 8) m = Math.max(m, Math.abs(((a >> sh) & 255) - ((b >> sh) & 255)));
                max = Math.max(max, m); sum += m; cnt++;
            }
            dif[k] = sum / cnt;
            System.out.printf("signo %+.0f: diferencia máxima %d niveles, media %.3f%n", sg[k], max, sum / cnt);
        }
        double signo = dif[0] <= dif[1] ? 1 : -1;

        RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
        // 1) control en el plano, 2) uv, 3) uv con el pincel seco, afinada de 46 a 22
        rj.aporta(gotaTex(recta(x1, 70, R, x2, R), R, R, L, azul, suaveTex(n), true, x1, 70, 1, op));
        rj.aporta(gotaTex(recta(x1, 180, R, x2, R), R, R, L, azul, suaveTex(n), false, 0, 0, signo, op));
        rj.aporta(gotaTex(recta(x1, 295, 46, x2, 22), 46, 22, L, azul, secoTex(n, L), false, 0, 0, signo, op));
        // 4) gota curva en S con ruido suave y 5) con pincel seco
        for (int i = 0; i < 2; i++) {
            Point2D.Double c1 = new Point2D.Double(90, 420 + i * 170), c2 = new Point2D.Double(910, 420 + i * 170);
            Vec v1 = new Vec(260, 150), v2 = new Vec(-260, -150);
            double len = 0, px = c1.x, py = c1.y;
            for (int s = 1; s <= 400; s++) {
                double t = s / 400.0, u = 1 - t;
                double bx = u * u * u * c1.x + 3 * u * u * t * (c1.x + v1.x()) + 3 * u * t * t * (c2.x + v2.x()) + t * t * t * c2.x;
                double by = u * u * u * c1.y + 3 * u * u * t * (c1.y + v1.y()) + 3 * u * t * t * (c2.y + v2.y()) + t * t * t * c2.y;
                len += Math.hypot(bx - px, by - py); px = bx; py = by;
            }
            Gota g = Gota.curva(c1, 36, v1, c2, 24, v2, Perfil.recto());
            rj.aporta(gotaTex(g, 36, 24, len, azul, i == 0 ? suaveTex(n) : secoTex(n, len), false, 0, 0, signo, op));
        }
        BufferedImage im = lienzo();
        rj.prensa(im);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.setColor(Color.DARK_GRAY);
        g.drawString("control: la textura en coordenadas del plano", 20, 18);
        g.drawString("misma textura en uv (física): cinta + tapas", 20, 128);
        g.drawString("uv, pincel seco (umbral que sube a lo largo), radio 46 → 22", 20, 240);
        g.drawString("curva en S, ruido suave en uv", 20, 345);
        g.drawString("curva en S, pincel seco en uv", 20, 515);
        g.dispose();
        ImageIO.write(im, "png", new File(dir, "ruido_gota.png"));
    }
    static int R2() { return 40; }
}
