package pintado;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Pruebas de {@link Exporta}: nombres, contador sin sobreescribir, modo sobreescribir, carpeta por args[0] y concurrencia. */
public class ExportaPruebas {
    static int pruebas = 0, fallos = 0;

    // Clases de ejemplo con el patrón de las láminas (y una que no lo sigue)
    static class L20261030_PaisajeVeraniego_by_Autor { }
    static class L20261130_Aurora2_by_Claude { }
    static class L20261108_BallenaV1_by_Grok { }
    static class L20261125_Abecedario_Mayusculas_by_Claude { }
    static class Flor { }

    static void comprueba(String n, boolean ok, String d) {
        pruebas++;
        if (!ok) fallos++;
        System.out.printf("%-78s %s%s%n", n, ok ? "ok   " : "FALLA", d.isEmpty() ? "" : "  " + d);
    }

    static BufferedImage lienzo(int argb) {
        BufferedImage im = new BufferedImage(8, 6, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 6; y++) for (int x = 0; x < 8; x++) im.setRGB(x, y, argb);
        return im;
    }

    static Set<String> nombres(Path d) {
        Set<String> s = new TreeSet<>();
        for (File f : d.toFile().listFiles()) s.add(f.getName());
        return s;
    }

    static void borra(File f) {
        File[] hijos = f.listFiles();
        if (hijos != null) for (File h : hijos) borra(h);
        f.delete();
    }

    public static void main(String[] args) throws Exception {
        comprueba("nombre: sin L, título en snake case, contador render01 y autor tal cual",
                  Exporta.nombre(L20261030_PaisajeVeraniego_by_Autor.class, 1).equals("20261030_Paisaje_veraniego_render01_by_Autor.png"),
                  Exporta.nombre(L20261030_PaisajeVeraniego_by_Autor.class, 1));
        comprueba("nombre: la versión 2 lleva render02 y la 1 render01, entre el título y el autor",
                  Exporta.nombre(L20261030_PaisajeVeraniego_by_Autor.class, 2).equals("20261030_Paisaje_veraniego_render02_by_Autor.png"), "");
        comprueba("nombre: la versión 12 lleva render12",
                  Exporta.nombre(L20261130_Aurora2_by_Claude.class, 12).equals("20261130_Aurora2_render12_by_Claude.png"),
                  Exporta.nombre(L20261130_Aurora2_by_Claude.class, 12));
        comprueba("nombre: V1 tras minúscula se separa (Ballena_v1) y el dígito pegado no",
                  Exporta.nombre(L20261108_BallenaV1_by_Grok.class, 1).equals("20261108_Ballena_v1_render01_by_Grok.png"),
                  Exporta.nombre(L20261108_BallenaV1_by_Grok.class, 1));
        comprueba("nombre: respeta los guiones bajos del título (Abecedario_mayusculas)",
                  Exporta.nombre(L20261125_Abecedario_Mayusculas_by_Claude.class, 1).equals("20261125_Abecedario_mayusculas_render01_by_Claude.png"),
                  Exporta.nombre(L20261125_Abecedario_Mayusculas_by_Claude.class, 1));
        comprueba("snake: NocheDeViento → Noche_de_viento, SerpienteEnroscada → Serpiente_enroscada",
                  Exporta.snake("NocheDeViento").equals("Noche_de_viento") && Exporta.snake("SerpienteEnroscada").equals("Serpiente_enroscada"), "");
        comprueba("clase sin el patrón: nombre simple en snake case, contador al final",
                  Exporta.nombre(Flor.class, 1).equals("Flor_render01.png") && Exporta.nombre(Flor.class, 3).equals("Flor_render03.png"), "");

        comprueba("variante: en minúsculas detrás del título y antes del contador y del autor",
                  Exporta.nombre(L20261125_Abecedario_Mayusculas_by_Claude.class, "Detalle", 1).equals("20261125_Abecedario_mayusculas_detalle_render01_by_Claude.png")
                  && Exporta.nombre(L20261130_Aurora2_by_Claude.class, "A_plotter", 2).equals("20261130_Aurora2_a_plotter_render02_by_Claude.png")
                  && Exporta.nombre(Flor.class, "x", 2).equals("Flor_x_render02.png"), "");

        Path base = Files.createTempDirectory("exporta");
        Path d = base.resolve("sub/carpeta");                          // no existe: se crea
        Path p1 = Exporta.imagen(L20261030_PaisajeVeraniego_by_Autor.class, lienzo(0xFFFF0000), d, Exporta.Modo.VERSION);
        Path p2 = Exporta.imagen(L20261030_PaisajeVeraniego_by_Autor.class, lienzo(0xFF00FF00), d, Exporta.Modo.VERSION);
        Path p3 = Exporta.imagen(L20261030_PaisajeVeraniego_by_Autor.class, lienzo(0xFF0000FF), d, Exporta.Modo.VERSION);
        comprueba("crea la carpeta y guarda tres versiones con contador, sin tocar las anteriores",
                  nombres(d).equals(Set.of("20261030_Paisaje_veraniego_render01_by_Autor.png", "20261030_Paisaje_veraniego_render02_by_Autor.png",
                                           "20261030_Paisaje_veraniego_render03_by_Autor.png")), nombres(d).toString());
        comprueba("el modo por defecto no sobreescribe: la primera versión conserva su imagen",
                  javax.imageio.ImageIO.read(p1.toFile()).getRGB(0, 0) == 0xFFFF0000
                  && javax.imageio.ImageIO.read(p2.toFile()).getRGB(0, 0) == 0xFF00FF00
                  && javax.imageio.ImageIO.read(p3.toFile()).getRGB(0, 0) == 0xFF0000FF, "");

        Path q = Exporta.imagen(L20261030_PaisajeVeraniego_by_Autor.class, lienzo(0xFFFFFF00), d, Exporta.Modo.SOBREESCRIBIR);
        comprueba("SOBREESCRIBIR sustituye solo la primera versión y no crea archivos nuevos",
                  q.equals(p1) && javax.imageio.ImageIO.read(p1.toFile()).getRGB(0, 0) == 0xFFFFFF00
                  && javax.imageio.ImageIO.read(p2.toFile()).getRGB(0, 0) == 0xFF00FF00 && nombres(d).size() == 3, "");

        Path pv = Exporta.imagen(Flor.class, lienzo(0xFF123456), new String[] { base.resolve("porArgs").toString(), "otro" });
        Path pv2 = Exporta.imagen(Flor.class, lienzo(0xFF123456), new String[] { base.resolve("porArgs").toString() });
        comprueba("la carpeta es args[0] (ignora el resto) y el contador también funciona con la clase sin patrón",
                  pv.getParent().equals(base.resolve("porArgs")) && pv.getFileName().toString().equals("Flor_render01.png")
                  && pv2.getFileName().toString().equals("Flor_render02.png"), pv + " " + pv2);
        comprueba("sin argumentos (o vacío): carpeta actual",
                  Exporta.carpeta(new String[0]).equals(Path.of(".")) && Exporta.carpeta(new String[] { "  " }).equals(Path.of("."))
                  && Exporta.carpeta(null).equals(Path.of(".")), "");

        Path v1 = Exporta.imagen(Flor.class, lienzo(0xFF111111), base.resolve("var"), "plano");
        Path v2 = Exporta.imagen(Flor.class, lienzo(0xFF222222), base.resolve("var"), "plano");
        Path v3 = Exporta.imagen(Flor.class, lienzo(0xFF333333), base.resolve("var"), "trazo");
        comprueba("cada variante lleva su propio contador",
                  nombres(base.resolve("var")).equals(Set.of("Flor_plano_render01.png", "Flor_plano_render02.png", "Flor_trazo_render01.png")), nombres(base.resolve("var")).toString());

        // Concurrencia: ocho hilos a la vez deben obtener ocho archivos distintos
        Path dc = base.resolve("concurrente");
        ExecutorService ex = Executors.newFixedThreadPool(8);
        List<Future<Path>> fs = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Callable<Path> t = () -> Exporta.imagen(L20261130_Aurora2_by_Claude.class, lienzo(0xFF808080), dc, Exporta.Modo.VERSION);
            fs.add(ex.submit(t));
        }
        Set<Path> rutas = new TreeSet<>();
        for (Future<Path> f : fs) rutas.add(f.get());
        ex.shutdown();
        comprueba("ocho exportaciones simultáneas producen ocho archivos distintos (CREATE_NEW)", rutas.size() == 8 && nombres(dc).size() == 8, "" + nombres(dc).size());

        borra(base.toFile());
        System.out.println(pruebas + " pruebas, " + fallos + " fallos");
        if (fallos > 0) System.exit(1);
    }
}
