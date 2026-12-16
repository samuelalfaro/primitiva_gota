import java.io.File;

/** Las cuatro estampas de la lámina de trama acumulativa, como TIFF CMYK. Args: carpeta, perfil CMYK .icc */
public class PruebaTiff {
    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]), perfil = new File(args[1]);
        dir.mkdirs();
        final int N = PruebaTrama.N, W = PruebaN.W, H = PruebaN.H;
        Estampa.Ajuste cero = Estampa.Ajuste.NINGUNO;
        Estampa.Ajuste[] perfecto = { cero, cero, cero, cero };
        Estampa.Ajuste[] taller = { new Estampa.Ajuste(-4, -2, 0), new Estampa.Ajuste(4, 2, 0), new Estampa.Ajuste(1, -3, 0.4), cero };
        float[][] placas = PruebaTrama.escena(true).entinta(W, H);
        String[] nombre = { "tono_continuo", "trama7", "trama7_desajustada", "trama12_desajustada" };
        Estampa.Trama[][] tr = { null, Estampa.Trama.clasica(7), Estampa.Trama.clasica(7), Estampa.Trama.clasica(12) };
        Estampa.Ajuste[][] aj = { perfecto, perfecto, taller, taller };
        for (int i = 0; i < 4; i++) {
            File f = new File(dir, "trama_acumula_" + nombre[i] + "_cmyk.tif");
            TiffCmyk.escribe(Estampa.tintas(placas, N, W, H, tr[i], aj[i]), W, H, perfil, f);
            System.out.println(f.getName() + " " + f.length() / 1024 + " KB");
        }
    }
}
