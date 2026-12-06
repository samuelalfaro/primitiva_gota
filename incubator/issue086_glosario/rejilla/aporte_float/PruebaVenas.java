import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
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
import java.util.function.Consumer;
import java.util.function.DoubleBinaryOperator;
import javax.imageio.ImageIO;

/**
 * Estudio #86: el efecto venoso de {@link PruebaPinceladaSeca} (variante F, diferencia de dos ruidos) logrado de otras formas, sobre la misma gota
 * (d = 5, radios 3 y 1) y en coordenadas uv. Las venas son las curvas de nivel cero de un campo. Variantes:
 * F referencia (diferencia uv − plano, de PruebaPinceladaSeca); G un solo ruido, |n − 0,5| (venas = cruces por la media); H un solo ruido con
 * seno al estilo mármol, sin(2π a / 48 + 14 (2n − 1)); I diferencia del simplex 3D en dos instantes muy separados (t = 0 y t = 200); J lo mismo con
 * instantes muy próximos (t = 0 y t = 3, venas de la derivada temporal). Escribe {@code venas.png}.
 */
public class PruebaVenas {
    static final String[] ET = {
        "F. diferencia uv − plano (referencia)",
        "G. un solo ruido: |n − 0,5| (cruces por la media)",
        "H. un solo ruido con seno al estilo mármol",
        "I. 3D: diferencia de dos instantes lejanos (t = 0, 200)",
        "J. 3D: dos instantes próximos (t = 0, 3)",
        "K. G con dos niveles: |n − 0,5| y |n − 0,38|" };

    static AporteE.GeometriaE geo(Gota g, DoubleBinaryOperator ruido, Ruido3D.Campo r3, int variante, double[] pig, Opciones op) {
        final var cortes = op.tira().cortes(g);
        final double a1 = cortes.c1(), a3 = cortes.c3();
        final double R1 = PruebaRuidoCosturas.R1, R2 = PruebaRuidoCosturas.R2, L = PruebaRuidoCosturas.L;
        return new AporteE.GeometriaE() {
            @Override public Rectangle2D bounds() { return g.bounds(); }
            @Override public void aporta(double x, double y, Consumer<AporteE> out) {
                op.solape().capas(g, Coordenadas.de(g, op), x, y, capa -> {
                    var uv = capa.punto().uv();
                    var m = capa.punto().muestra();
                    double[] d = Coordenadas.discoTapa(uv, a1, a3);
                    double rm = R1 + (R2 - R1) * m.t();
                    double alongM = m.t() * L + m.axial() * rm, latM = m.lateral() * rm;
                    double alongU, latU;
                    if (d != null) { boolean p = d[2] == 0; double r = p ? R1 : R2; alongU = p ? -r * d[1] : L + r * d[1]; latU = r * d[0]; }
                    else {
                        double v = Math.max(0, Math.min(1, (uv.v() - a1) / (a3 - a1))), u = Math.max(0, Math.min(1, uv.u()));
                        alongU = v * L; latU = (2 * u - 1) * (R1 + (R2 - R1) * v);
                    }
                    if (latM * latU < 0) latU = -latU;
                    double nu = ruido.applyAsDouble(alongU, latU);
                    double e = switch (variante) {
                        case 0 -> Math.min(1, Math.abs(nu - ruido.applyAsDouble(alongM, latM)) / 0.2);
                        case 1 -> Math.min(1, Math.abs(nu - 0.5) / 0.05);
                        case 2 -> Math.min(1, Math.abs(Math.sin(2 * Math.PI * alongU / 48 + 14 * (2 * nu - 1))) / 0.25);
                        case 3 -> Math.min(1, Math.abs(r3.en(alongU, latU, 0) - r3.en(alongU, latU, 200)) / 0.2);
                        case 4 -> Math.min(1, Math.abs(r3.en(alongU, latU, 0) - r3.en(alongU, latU, 3)) / 0.02);
                        default -> Math.min(1, Math.min(Math.abs(nu - 0.5) / 0.05, Math.abs(nu - 0.38) / 0.05));
                    };
                    out.accept(new AporteE(pig, 1, 0.02 + 0.38 * e, capa.cobertura(), 1));
                });
            }
        };
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "."); dir.mkdirs();
        int PW = PruebaRuidoCosturas.PW, PH = PruebaRuidoCosturas.PH;
        double[] azul = TresPigmentosE_by_Claude.espectro(TresPigmentosE_by_Claude.AZUL);
        DoubleBinaryOperator ruido = Ruido2D.crear(Ruido2D.Config.por(Ruido2D.Tipo.SIMPLEX, 30));
        Ruido3D.GRANO = 1.411; Ruido3D.AMPLITUD = 1.039;   // calibración de PruebaRuido3D
        Ruido3D.Campo r3 = Ruido3D.crear(Ruido3D.Config.por(30));
        BufferedImage out = new BufferedImage(3 * PW, 2 * PH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        for (int i = 0; i < 6; i++) {
            Gota gota = Gota.lineal(new Point2D.Double(PruebaRuidoCosturas.X1, PruebaRuidoCosturas.Y0), PruebaRuidoCosturas.R1, new Point2D.Double(PruebaRuidoCosturas.X2, PruebaRuidoCosturas.Y0), PruebaRuidoCosturas.R2, Perfil.recto());
            RejillaE rj = new RejillaE(3, 32, Rejilla.Cobertura.ESTRECHADA);
            rj.aporta(geo(gota, ruido, r3, i, azul, Opciones.POR_DEFECTO));
            BufferedImage im = new BufferedImage(PW, PH, BufferedImage.TYPE_INT_ARGB);
            Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), PruebaRuidoCosturas.FONDO);
            rj.prensa(im);
            g.drawImage(im, (i % 3) * PW, (i / 3) * PH, null);
            g.setColor(Color.DARK_GRAY); g.drawString(ET[i], (i % 3) * PW + 8, (i / 3) * PH + 16);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(dir, "venas.png"));
    }
}
