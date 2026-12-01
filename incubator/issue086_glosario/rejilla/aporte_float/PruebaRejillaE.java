import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Estudio #86: la escena de {@link TresPigmentosE_by_Claude} con la reflectancia de cada fragmento guardada en 13 floats, en 13 bytes
 * lineales (0..255 → 0..1) y en 13 bytes con raíz (0..255 → √R, más fino en los oscuros). Compara las imágenes finales (diferencia
 * en niveles de sRGB frente a los floats) y calcula la memoria por fragmento y por subfila. Escribe
 * {@code rejilla_espectral_*.png} y {@code tres_pigmentos_espectral_comparacion.png} (híbrida | espectral completa).
 */
public class PruebaRejillaE {
    static int[][] pix(File f) throws Exception {
        BufferedImage im = ImageIO.read(f);
        int[][] p = new int[im.getHeight()][im.getWidth()];
        for (int y = 0; y < p.length; y++) for (int x = 0; x < p[0].length; x++) p[y][x] = im.getRGB(x, y);
        return p;
    }

    static void compara(String nombre, int[][] a, int[][] b) {
        long suma = 0, dif1 = 0, dif2 = 0, dif4 = 0, n = 0; int max = 0;
        for (int y = 0; y < a.length; y++) for (int x = 0; x < a[0].length; x++) {
            int m = 0;
            for (int sh = 16; sh >= 0; sh -= 8) m = Math.max(m, Math.abs(((a[y][x] >> sh) & 255) - ((b[y][x] >> sh) & 255)));
            suma += m; n++; max = Math.max(max, m);
            if (m > 1) dif1++; if (m > 2) dif2++; if (m > 4) dif4++;
        }
        System.out.printf("%-12s frente a float: máx %3d niveles, media %.3f, píxeles con >1: %.2f %%, >2: %.2f %%, >4: %.2f %%%n", nombre, max, suma / (double) n, 100.0 * dif1 / n, 100.0 * dif2 / n, 100.0 * dif4 / n);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        RejillaE.Almacen[] alm = RejillaE.Almacen.values();
        File[] png = new File[alm.length];
        for (int i = 0; i < alm.length; i++) {
            png[i] = new File(dir, "rejilla_espectral_" + alm[i].name().toLowerCase() + ".png");
            TresPigmentosE_by_Claude.pinta(png[i], alm[i]);
        }
        int[][] ref = pix(png[0]);
        System.out.println();
        for (int i = 1; i < alm.length; i++) compara(alm[i].name(), pix(png[i]), ref);
        int B = AporteE.ESP.n;
        long cap = 256; while (cap < RejillaE.MAXC) cap *= 2;
        long fijo = 4 + 4 + 4 + 8;
        System.out.printf("%nBandas %d, fijo por fragmento %d B (índice, opacidad, cobertura, altura double)%n", B, fijo);
        System.out.printf("FLOAT: %d B por fragmento; BYTES: %d B; subfila peor: %d fragmentos, capacidad %d → %.2f MB (float), %.2f MB (bytes)%n", fijo + 4 * B, fijo + B, RejillaE.MAXC, cap, cap * (fijo + 4 * B) / 1e6, cap * (fijo + B) / 1e6);
    }
}
