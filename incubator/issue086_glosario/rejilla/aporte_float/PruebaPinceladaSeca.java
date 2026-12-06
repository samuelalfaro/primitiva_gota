import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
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
import java.util.function.Consumer;
import java.util.function.DoubleBinaryOperator;
import javax.imageio.ImageIO;
import forma.Perfil;

/**
 * Estudio #86 (lluvia de ideas de Samuel): la diferencia entre el ruido en uv y el mismo ruido en el plano (marco de la muestra), que vale cero en
 * la espina y crece con la distancia lateral, como máscara de una pincelada que se deshace hacia los bordes. Seis variantes sobre la gota de
 * {@link PruebaRuidoCosturas} (d = 5, radios 3 y 1) con simplex 2D de {@link Ruido2D}; D = |ruido(uv) − ruido(plano)|, l = distancia lateral / radio,
 * dist = |T_uv − T_plano| / radio (en píxeles, normalizada). Escribe {@code pincelada_seca.png}.
 */
public class PruebaPinceladaSeca {
    static final String[] ET = {
        "A. ruido en uv, sin máscara (control)",
        "B. diferencia D invertida: pintura donde coinciden",
        "C. D invertida × distancia lateral (sólido en la espina)",
        "D. solo la distancia |T_uv − T_plano| (sin ruido)",
        "E. pincel seco: el umbral del ruido sube con la distancia",
        "F. D directa: la pintura aparece hacia los bordes" };

    static double suave(double a, double b, double x) { double t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    static AporteE.GeometriaE geo(Gota g, DoubleBinaryOperator ruido, int variante, double[] pig, Opciones op) {
        final var cortes = op.tira().cortes(g);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        final double X1 = PruebaRuidoCosturas.X1, Y0 = PruebaRuidoCosturas.Y0, R1 = PruebaRuidoCosturas.R1, R2 = PruebaRuidoCosturas.R2, L = PruebaRuidoCosturas.L;
        return new AporteE.GeometriaE() {
            @Override public Rectangle2D bounds() { return g.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
                    var uv = capa.punto().uv();
                    var m = capa.punto().muestra();
                    double[] d = Coordenadas.discoTapa(uv, a1, a3);
                    double rm = R1 + (R2 - R1) * m.t();
                    double alongM = m.t() * L + m.axial() * rm, latM = m.lateral() * rm;
                    double alongU, latU, w;   // w = (2u − 1) o l de la tapa, para fijar el signo
                    if (d != null) { boolean p = d[2] == 0; double r = p ? R1 : R2; alongU = p ? -r * d[1] : L + r * d[1]; w = d[0]; latU = r * d[0]; }
                    else {
                        double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1))), u = Math.max(0, Math.min(1, uv.u()));
                        w = 2 * u - 1; alongU = v * L; latU = w * (R1 + (R2 - R1) * v);
                    }
                    if (latM * latU < 0) latU = -latU;   // mismo convenio de lado que la muestra
                    double nu = ruido.applyAsDouble(alongU, latU), np = ruido.applyAsDouble(alongM, latM);
                    double D = Math.abs(nu - np), l = Math.min(1, Math.abs(latM) / rm), dist = Math.hypot(alongU - alongM, latU - latM) / rm;
                    double e = switch (variante) {
                        case 0 -> nu;
                        case 1 -> 1 - Math.min(1, D / 0.2);
                        case 2 -> 1 - Math.min(1, D / 0.2) * suave(0.1, 0.9, l);
                        case 3 -> 1 - suave(0, 0.6, dist);
                        case 4 -> { double thr = 0.30 + 0.30 * suave(0, 0.8, dist); yield suave(thr - 0.04, thr + 0.04, nu); }
                        default -> Math.min(1, D / 0.2);
                    };
                    double esp = variante == 0 ? 0.03 + 0.37 * e : 0.02 + 0.38 * e;
                    out.accept(new AporteE(pig, 1, esp, capa.cobertura(), 1));
                });
            }
        };
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        int PW = PruebaRuidoCosturas.PW, PH = PruebaRuidoCosturas.PH;
        double[] azul = TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.AZUL);
        DoubleBinaryOperator ruido = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 30));
        BufferedImage out = new BufferedImage(3 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        for (int i = 0; i < 6; i++) {
            Gota gota = Gota.lineal(new Point2D.Double(PruebaRuidoCosturas.X1, PruebaRuidoCosturas.Y0), PruebaRuidoCosturas.R1, new Point2D.Double(PruebaRuidoCosturas.X2, PruebaRuidoCosturas.Y0), PruebaRuidoCosturas.R2, Perfil.recto());
            RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
            rj.aporta(geo(gota, ruido, i, azul, Opciones.POR_DEFECTO));
            BufferedImage im = new BufferedImage(PW, PH, BufferedImage.TYPE_INT_ARGB);
            Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), PruebaRuidoCosturas.FONDO);
            rj.prensa(im);
            g.drawImage(im, (i % 3) * PW, (i / 3) * PH, null);
            g.setColor(Color.DARK_GRAY); g.drawString(ET[i], (i % 3) * PW + 8, (i / 3) * PH + 16);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "pincelada_seca.png"));
    }
}
