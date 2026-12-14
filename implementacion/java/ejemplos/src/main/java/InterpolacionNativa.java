import color.Mezcla;
import color.Modelo;
import geometria.Geometria;
import geometria.Grupo;
import geometria.composicion.Grafo;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import pintado.Exporta;
import pintado.Rejilla;
import pintado.RejillaF;

/**
 * #86 D4/D5: la interpolación del color de un {@link Grafo} en el modelo de la escena (opt-in, {@code interpolacionNativa(true)}).
 * Filas: SRGB, OKLAB y KM. Columnas: por defecto (mezcla LCH en ARGB, convertida al modelo) y nativa (interpolada en el modelo, sin
 * cuantizar). Azul y amarillo: en luz el medio es gris; en KM (pigmentos) verde.
 */
public class InterpolacionNativa {
    static final int W = 720, H = 540, AZUL = 0xFF1F3FBF, AMARILLO = 0xFFF5D000;

    static Grafo cinta(double x0, double y0, boolean nativa) {
        Grafo g = new Grafo().mezcla(Mezcla.LCH).interpolacionNativa(nativa);
        var a = g.nodo(x0, y0, 26).color(AZUL);
        var b = g.nodo(x0 + 140, y0 + 6, 26).lados(AZUL, AZUL).centro(0xFF8F9F60);
        var c = g.nodo(x0 + 280, y0, 26).color(AMARILLO);
        g.arista(a, b);
        g.arista(b, c);
        return g;
    }

    public static void main(String[] args) throws Exception {
        Modelo[] modelos = { Modelo.SRGB, Modelo.OKLAB, Modelo.KM };
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = im.createGraphics();
        g2.setColor(new Color(0xF5F1E8)); g2.fillRect(0, 0, W, H);
        for (int f = 0; f < 3; f++) {
            BufferedImage fila = new BufferedImage(W, 180, BufferedImage.TYPE_INT_ARGB);
            Grupo grupo = new Grupo(cinta(30, 90, false), cinta(390, 90, true));
            RejillaF r = new RejillaF(2, 32, Rejilla.Cobertura.ESTRECHADA, modelos[f]);
            r.aporta(grupo);
            r.prensa(fila);
            g2.drawImage(fila, 0, f * 180, null);
        }
        g2.dispose();
        Exporta.imagen(InterpolacionNativa.class, im, args);
    }
}
