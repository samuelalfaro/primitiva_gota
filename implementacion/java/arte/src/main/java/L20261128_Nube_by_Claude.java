import color.Colores;
import color.Mezcla;
import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import geometria.Geometria;
import geometria.Grupo;
import geometria.composicion.Grafo;
import geometria.composicion.Pintada;
import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import pintado.Rejilla;

/**
 * L20261128_Nube_by_Claude — lámina surgida del estudio #86 (sin retoques).
 * <p>
 * Es la nube de la {@link PruebaNube} (Gotas, Grafos y Grupos semitransparentes a distintas alturas, semilla 86) prensada con la
 * Rejilla N=3. Nadie buscó el aspecto de acuarela: sale de sumar el alfa de cada aporte, el orden por altura en cada muestra y los
 * bordes suavizados por el sobremuestreo.
 * <p>
 * Vive junto a la Rejilla (prototipo, solo en la rama de la #86); el PNG está también en {@code arte/}.
 * Escribe nube_by_claude.png.
 */
public class L20261128_Nube_by_Claude {

    static final int W = 640, H = 640, FONDO = 0xFFF4F1EA;

    record Hoja(Geometria g, double altura, String tipo) {}

    static BufferedImage lienzo() {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), FONDO);
        return im;
    }

    static int color(Random r) {
        int rgb = Color.HSBtoRGB((float) r.nextDouble(), (float) (0.55 + 0.4 * r.nextDouble()), (float) (0.7 + 0.3 * r.nextDouble())) & 0xFFFFFF;
        int a = (int) Math.round(255 * (0.45 + 0.30 * r.nextDouble()));
        return a << 24 | rgb;
    }

    static Pintada gota(Random r, double alt) {
        double x = 90 + r.nextDouble() * (W - 180), y = 90 + r.nextDouble() * (H - 180), ang = r.nextDouble() * Math.PI, d = 30 + r.nextDouble() * 120;
        double r1 = 20 + r.nextDouble() * 40, r2 = 15 + r.nextDouble() * 40;
        int c = color(r);
        return Pintada.de(Gota.lineal(new Point2D.Double(x, y), r1, new Point2D.Double(x + d * Math.cos(ang), y + d * Math.sin(ang)), r2, Perfil.recto()),
                Colores.cuatroColores(c, c, c, c, Mezcla.RGB)).conAltura(alt);
    }

    static Grafo grafo(Random r, double alt) {
        Grafo g = new Grafo().mezcla(Mezcla.RGB);
        double x = 90 + r.nextDouble() * (W - 180), y = 90 + r.nextDouble() * (H - 180);
        Grafo.Nodo prev = null;
        for (int i = 0; i < 3; i++) {
            Grafo.Nodo nd = g.nodo(Math.max(40, Math.min(W - 40, x + (r.nextDouble() - 0.5) * 220)), Math.max(40, Math.min(H - 40, y + (r.nextDouble() - 0.5) * 220)), 12 + r.nextDouble() * 22).centro(color(r));
            if (prev != null) g.arista(prev, nd);
            prev = nd;
        }
        return g.altura(alt);
    }

    /** Un Grupo con 2-3 hijos (Gotas y Grafos, a veces otro Grupo) con alturas propias y un desplazamiento del grupo. Registra las hojas con su altura efectiva. */
    static Grupo grupo(Random r, double desplaza, double base, List<Hoja> hojas, boolean anidado) {
        Grupo gr = new Grupo();
        int n = 2 + r.nextInt(2);
        for (int i = 0; i < n; i++) {
            double h = base + (i + r.nextDouble() * 0.5) * 0.7;                // alturas propias del hijo, dentro del grupo
            if (anidado && i == 0) {
                double d2 = 3 + r.nextDouble() * 2;
                gr.anade(grupo(r, d2, h, hojas, false));
                // las hojas del anidado ya se han registrado con su desplazamiento propio; falta sumar el de este grupo (abajo)
            } else if (r.nextBoolean()) { Pintada p = gota(r, h); gr.anade(p); hojas.add(new Hoja(p, h, "gota en Grupo")); }
            else { Grafo g = grafo(r, h); gr.anade(g); hojas.add(new Hoja(g, h, "grafo en Grupo")); }
        }
        gr.altura(desplaza);
        for (int k = hojas.size() - 1, c = 0; c < n && k >= 0; k--) { /* se ajustan abajo con el recorrido */ c++; }
        return gr;
    }

    /** Altura efectiva de cada hoja: se recorre el árbol sumando los desplazamientos de los Grupos. */
    static void efectivas(Geometria g, double acum, java.util.Map<Geometria, Double> out) {
        if (g instanceof Grupo gr) { final double a = acum + gr.altura(); gr.acepta(new geometria.Visitante() {
            @Override public void hoja(Geometria h) { if (h != gr) out.put(h, a + h.altura()); }
        }); }
        else out.put(g, acum + g.altura());
    }
    
    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        Random r = new Random(86);
        List<Geometria> raices = new ArrayList<>();
        for (int i = 0; i < 7; i++) raices.add(gota(r, i * 1.9 + r.nextDouble()));
        for (int i = 0; i < 7; i++) raices.add(grafo(r, i * 1.9 + 0.95 + r.nextDouble() * 0.5));
        for (int i = 0; i < 4; i++) raices.add(grupo(r, 2 + i * 3.1 + r.nextDouble(), 0, new ArrayList<>(), i == 3));

        BufferedImage im = lienzo();
        new Rejilla(3, 32, Rejilla.Cobertura.ESTRECHADA, Rejilla.Filtro.SRGB)
                .aporta(new Grupo(raices.toArray(new Geometria[0])), Opciones.POR_DEFECTO).prensa(im);
        File png = new File(dir, "nube_by_claude.png");
        ImageIO.write(im, "png", png);
        System.out.println("L20261128_Nube_by_Claude -> " + png.getAbsolutePath());
    }
}
