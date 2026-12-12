package issue086_arquitectura;

import color.Modelo;
import color.Colores;
import color.Degradado;
import color.Relleno;
import color.Mezcla;
import color.Texturas;
import coordenadas.Coordenadas;
import coordenadas.Opciones;
import forma.Gota;
import geometria.Aporte;
import geometria.composicion.Grafo;
import pintado.Plotter;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

public final class PruebaPrototipoPintable {
    private PruebaPrototipoPintable() {}

    public static void main(String[] args) {
        Gota gota = Gota.lineal(new Point2D.Double(10, 20), 8,
                new Point2D.Double(42, 20), 8, forma.Perfil.recto());
        Relleno relleno = Relleno.solido(0xCC336699);
        var envuelta = PrototipoPintable.envuelve(gota, relleno, 2);
        var capaz = new PrototipoPintable.GotaConRelleno(gota, relleno, 2);

        if (!envuelta.forma().bounds().equals(capaz.bounds()))
            throw new AssertionError("Las dos opciones deben exponer los mismos bounds");
        if (envuelta.forma().contiene(26, 20) != capaz.contiene(26, 20))
            throw new AssertionError("Las dos opciones deben exponer la misma pertenencia");

        List<Aporte> a = aportes(Modelo.SRGB, envuelta);
        List<Aporte> b = aportes(Modelo.SRGB, capaz);
        if (!a.equals(b)) throw new AssertionError("Las dos opciones deben emitir los mismos aportes");

        List<Aporte> lineal = aportes(Modelo.LINEAL, envuelta);
        if (a.isEmpty() || lineal.isEmpty()) throw new AssertionError("La muestra central debe emitir aporte");
        if (a.get(0).c0() == lineal.get(0).c0())
            throw new AssertionError("El modelo de escena debe transformar el color en su frontera");

        pruebaGrafo();
        pruebaRadiales();
        pruebaTexturaPorNodo();
        System.out.printf("envoltura/capacidad: %d aporte(s) equivalentes; color SRGB=%s, LINEAL=%s%n",
                a.size(), a.get(0), lineal.get(0));
    }

    private static void pruebaGrafo() {
        int rojo = 0xFFCC3322, azul = 0xFF2255CC;
        Grafo grafo = new Grafo().mezcla(Mezcla.RGB);
        Grafo.Nodo a = grafo.nodo(10, 70, 8).color(rojo);
        Grafo.Nodo b = grafo.nodo(42, 70, 8).color(azul);
        Grafo.Arista arista = grafo.arista(a, b);
        Relleno relleno = Colores.cadenaLateral(Colores.Lateral.uniforme(rojo),
                Colores.Lateral.uniforme(azul), Mezcla.RGB);
        var separado = new PrototipoPintable.PintableGrafo(grafo).arista(arista, relleno);
        var op = Opciones.POR_DEFECTO;

        for (double x = 12; x < 42; x += 3) {
            List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
            grafo.aporta(x, 70, op, Modelo.SRGB, actual::add);
            new PrototipoPintable.Escena(Modelo.SRGB, List.of(separado))
                    .aporta(x, 70, op, externo::add);
            if (!actual.equals(externo))
                throw new AssertionError("El estilo externo debe conservar el resultado del Grafo en x=" + x
                        + ": " + actual + " != " + externo);
        }
        comparaPlotter(grafo, separado);

        var normal = Degradado.entre(0xFF202020, 0xFFFF2222, Mezcla.RGB);
        var contra = Degradado.entre(0xFF202020, 0xFF2222FF, Mezcla.RGB);
        Grafo asimetrico = new Grafo();
        Grafo.Nodo asimetricoA = asimetrico.nodo(10, 70, 8).centro(0xFF202020);
        Grafo.Nodo asimetricoB = asimetrico.nodo(42, 70, 8).centro(0xFF202020);
        asimetrico.arista(asimetricoA, asimetricoB);
        var radialAsimetrico = new PrototipoPintable.PintableGrafo(asimetrico);
        radialAsimetrico.nodo(asimetricoA).radios(normal, contra);
        radialAsimetrico.nodo(asimetricoB).radios(normal, contra);
        List<PrototipoPintable.Muestra> ladoNormal = new ArrayList<>(), ladoContra = new ArrayList<>();
        radialAsimetrico.aporta(10, 66, Opciones.POR_DEFECTO, ladoNormal::add);
        radialAsimetrico.aporta(10, 74, Opciones.POR_DEFECTO, ladoContra::add);
        if (ladoNormal.isEmpty() || ladoContra.isEmpty() || ladoNormal.get(0).argb() == ladoContra.get(0).argb())
            throw new AssertionError("Las funciones radiales normal y contra deben poder diferir");

        Texturas.Textura textura = (u, v) -> (u < 0.5 ? 0xFF33AA55 : 0xFFEEBB22);
        grafo.textura(textura);
        var conTextura = new PrototipoPintable.PintableGrafo(grafo)
                .arista(arista, relleno).textura(textura);
        for (double x = 12; x < 42; x += 3) {
            List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
            grafo.aporta(x, 70, op, Modelo.SRGB, actual::add);
            new PrototipoPintable.Escena(Modelo.SRGB, List.of(conTextura))
                    .aporta(x, 70, op, externo::add);
            if (!actual.equals(externo))
                throw new AssertionError("La textura externa debe conservar el resultado del Grafo en x=" + x
                        + ": " + actual + " != " + externo);
        }
        comparaPlotter(grafo, conTextura);
    }

    private static void pruebaRadiales() {
        int c0 = 0xFFCC3322, c1 = 0xFF2255CC;
        var f0 = Degradado.entre(c0, 0xFFFFDD44, Mezcla.RGB);
        var f1 = Degradado.entre(c1, 0xFF44DD88, Mezcla.RGB);
        Grafo grafo = new Grafo().mezcla(Mezcla.RGB);
        Grafo.Nodo a = grafo.nodo(10, 70, 8).radio(f0);
        Grafo.Nodo b = grafo.nodo(42, 70, 8).radio(f1);
        grafo.arista(a, b);
        var separado = new PrototipoPintable.PintableGrafo(grafo).mezcla(Mezcla.RGB);
        separado.nodo(a).radio(f0);
        separado.nodo(b).radio(f1);

        for (double x = 4; x <= 48; x += 2) {
            for (double y = 62; y <= 78; y += 2) {
                List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
                grafo.aporta(x, y, Opciones.POR_DEFECTO, Modelo.SRGB, actual::add);
                new PrototipoPintable.Escena(Modelo.SRGB, List.of(separado))
                        .aporta(x, y, Opciones.POR_DEFECTO, externo::add);
                if (!actual.equals(externo))
                    throw new AssertionError("Los degradados radiales externos deben conservar el resultado en ("
                            + x + ", " + y + "): " + actual + " != " + externo);
            }
        }
        comparaPlotter(grafo, separado);
    }

    private static void pruebaTexturaPorNodo() {
        Grafo grafo = new Grafo();
        Grafo.Nodo inicio = grafo.nodo(10, 70, 8);
        Grafo.Nodo fin = grafo.nodo(42, 70, 8);
        grafo.arista(inicio, fin);
        Texturas.Textura texturaGrafo = (u, v) -> 0xFF22AA44;
        Texturas.Textura texturaInicio = (u, v) -> 0xFFDD3344;
        Texturas.Textura texturaFin = (u, v) -> 0xFF3344DD;
        var pintable = new PrototipoPintable.PintableGrafo(grafo).textura(texturaGrafo);
        pintable.nodo(inicio).textura(texturaInicio);
        pintable.nodo(fin).textura(texturaFin);

        boolean vioTapaInicio = false, vioTapaFin = false;
        for (double x = 0; x <= 54 && (!vioTapaInicio || !vioTapaFin); x += 1) {
            for (double y = 60; y <= 80 && (!vioTapaInicio || !vioTapaFin); y += 1) {
                Grafo.Impacto impacto = grafo.impacto(x, y, Opciones.POR_DEFECTO);
                if (impacto == null) continue;
                var cortes = impacto.opciones().tira().cortes(impacto.gota());
                double[] tapa = Coordenadas.discoTapa(impacto.punto().uv(), cortes.c1(), cortes.c3());
                if (tapa == null) continue;
                boolean esInicio = tapa[2] == 0;
                if ((esInicio && vioTapaInicio) || (!esInicio && vioTapaFin)) continue;
                List<PrototipoPintable.Muestra> muestras = new ArrayList<>();
                pintable.aporta(x, y, Opciones.POR_DEFECTO, muestras::add);
                int esperado = esInicio ? 0xFFDD3344 : 0xFF3344DD;
                if (muestras.size() != 1 || muestras.get(0).argb() != esperado)
                    throw new AssertionError("La tapa abierta debe usar la textura de su nodo: " + muestras);
                if (esInicio) vioTapaInicio = true;
                else vioTapaFin = true;
            }
        }
        if (!vioTapaInicio) throw new AssertionError("No se encontró la tapa del nodo abierto inicial");
        if (!vioTapaFin) throw new AssertionError("No se encontró la tapa del nodo abierto final");

        List<PrototipoPintable.Muestra> cuerpo = new ArrayList<>();
        pintable.aporta(26, 70, Opciones.POR_DEFECTO, cuerpo::add);
        if (cuerpo.size() != 1 || cuerpo.get(0).argb() != 0xFF22AA44)
            throw new AssertionError("La textura global debe cubrir el cuerpo: " + cuerpo);
    }

    private static void comparaPlotter(Grafo grafo, PrototipoPintable.Pintable pintable) {
        BufferedImage actual = lienzo(), separado = lienzo();
        Plotter.raster(actual).plot(grafo, Opciones.POR_DEFECTO);
        Plotter.raster(separado).plot(PrototipoPintable.paraPlotter(pintable), Opciones.POR_DEFECTO);
        int[] a = ((DataBufferInt) actual.getRaster().getDataBuffer()).getData();
        int[] b = ((DataBufferInt) separado.getRaster().getDataBuffer()).getData();
        if (!java.util.Arrays.equals(a, b))
            throw new AssertionError("El Pintable externo debe conservar la imagen del Plotter");
    }

    private static BufferedImage lienzo() {
        BufferedImage im = new BufferedImage(80, 100, BufferedImage.TYPE_INT_ARGB);
        java.util.Arrays.fill(((DataBufferInt) im.getRaster().getDataBuffer()).getData(), 0xFFF4F1EA);
        return im;
    }

    private static List<Aporte> aportes(Modelo modelo, PrototipoPintable.Pintable pintable) {
        List<Aporte> resultado = new ArrayList<>();
        new PrototipoPintable.Escena(modelo, List.of(pintable))
                .aporta(26, 20, Opciones.POR_DEFECTO, resultado::add);
        return resultado;
    }
}
