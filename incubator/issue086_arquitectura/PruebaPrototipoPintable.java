package issue086_arquitectura;

import color.Modelo;
import color.Colores;
import color.Degradado;
import color.Relleno;
import color.Mezcla;
import color.Texturas;
import geometria.coordenadas.Coordenadas;
import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import pintable.Aporte;
import geometria.composicion.GeomGrafo;
import pintable.composicion.Grafo;
import pintado.Plotter;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

public final class PruebaPrototipoPintable {
    private PruebaPrototipoPintable() {}

    public static void main(String[] args) {
        GeomGota gota = GeomGota.lineal(new Point2D.Double(10, 20), 8,
                new Point2D.Double(42, 20), 8, geometria.Perfil.recto());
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
        pruebaSectores();
        pruebaTexturaPorReparto();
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
        var separado = new PrototipoPintable.PintableGrafo(grafo.geom()).arista(arista.geom(), relleno);
        var op = Opciones.POR_DEFECTO;

        for (double x = 12; x < 42; x += 3) {
            List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
            grafo.prepara(Modelo.SRGB).aporta(x, 70, op, actual::add);
            new PrototipoPintable.Escena(Modelo.SRGB, List.of(separado))
                    .aporta(x, 70, op, externo::add);
            if (!actual.equals(externo))
                throw new AssertionError("El estilo externo debe conservar el resultado del Grafo en x=" + x
                        + ": " + actual + " != " + externo);
        }
        comparaPlotter(grafo, separado);

        Texturas.Textura textura = (u, v) -> (u < 0.5 ? 0xFF33AA55 : 0xFFEEBB22);
        grafo.textura(textura);
        var conTextura = new PrototipoPintable.PintableGrafo(grafo.geom())
                .arista(arista.geom(), relleno).textura(textura);
        for (double x = 12; x < 42; x += 3) {
            List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
            grafo.prepara(Modelo.SRGB).aporta(x, 70, op, actual::add);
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
        var separado = new PrototipoPintable.PintableGrafo(grafo.geom()).mezcla(Mezcla.RGB);
        separado.nodo(a.geom()).radio(f0);
        separado.nodo(b.geom()).radio(f1);

        for (double x = 4; x <= 48; x += 2) {
            for (double y = 62; y <= 78; y += 2) {
                List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
                grafo.prepara(Modelo.SRGB).aporta(x, y, Opciones.POR_DEFECTO, actual::add);
                new PrototipoPintable.Escena(Modelo.SRGB, List.of(separado))
                        .aporta(x, y, Opciones.POR_DEFECTO, externo::add);
                if (!actual.equals(externo))
                    throw new AssertionError("Los degradados radiales externos deben conservar el resultado en ("
                            + x + ", " + y + "): " + actual + " != " + externo);
            }
        }
        comparaPlotter(grafo, separado);
    }


    // ---------- Equivalencia del color lateral por nodos y sectores ----------

    /** La misma configuración de color aplicada a un {@link Grafo} (su API) o a un {@code PintableGrafo} (el estilo externo). */
    private interface Estilo {
        void color(Grafo.Nodo n, int c);
        void centro(Grafo.Nodo n, int c);
        void lados(Grafo.Nodo n, int contra, int normal);
        void sectores(Grafo.Nodo n, int... c);
        void radio(Grafo.Nodo n, Degradado f);
        void radios(Grafo.Nodo n, Degradado normal, Degradado contra);
        void ajusteLateral(Grafo.Nodo n, double ajuste);
        void ajusteArco(Grafo.Nodo n, double ajuste);
        void espina(Grafo.Arista e, Degradado f);
        void mezcla(Mezcla m);
    }

    private static Estilo enGrafo(Grafo g) {
        return new Estilo() {
            public void color(Grafo.Nodo n, int c) { n.color(c); }
            public void centro(Grafo.Nodo n, int c) { n.centro(c); }
            public void lados(Grafo.Nodo n, int contra, int normal) { n.lados(contra, normal); }
            public void sectores(Grafo.Nodo n, int... c) { n.sectores(c); }
            public void radio(Grafo.Nodo n, Degradado f) { n.radio(f); }
            public void radios(Grafo.Nodo n, Degradado normal, Degradado contra) { n.radios(normal, contra); }
            public void ajusteLateral(Grafo.Nodo n, double ajuste) { n.ajusteLateral(ajuste); }
            public void ajusteArco(Grafo.Nodo n, double ajuste) { n.ajusteArco(ajuste); }
            public void espina(Grafo.Arista e, Degradado f) { e.espina(f); }
            public void mezcla(Mezcla m) { g.mezcla(m); }
        };
    }

    private static Estilo enPintable(PrototipoPintable.PintableGrafo p) {
        return new Estilo() {
            public void color(Grafo.Nodo n, int c) { p.nodo(n.geom()).color(c); }
            public void centro(Grafo.Nodo n, int c) { p.nodo(n.geom()).centro(c); }
            public void lados(Grafo.Nodo n, int contra, int normal) { p.nodo(n.geom()).lados(contra, normal); }
            public void sectores(Grafo.Nodo n, int... c) { p.nodo(n.geom()).sectores(c); }
            public void radio(Grafo.Nodo n, Degradado f) { p.nodo(n.geom()).radio(f); }
            public void radios(Grafo.Nodo n, Degradado normal, Degradado contra) { p.nodo(n.geom()).radios(normal, contra); }
            public void ajusteLateral(Grafo.Nodo n, double ajuste) { p.nodo(n.geom()).ajusteLateral(ajuste); }
            public void ajusteArco(Grafo.Nodo n, double ajuste) { p.nodo(n.geom()).ajusteArco(ajuste); }
            public void espina(Grafo.Arista e, Degradado f) { p.espina(e.geom(), f); }
            public void mezcla(Mezcla m) { p.mezcla(m); }
        };
    }

    /** Una configuración: dibuja la geometría en el Grafo y colorea con el estilo dado (se llama dos veces, una por cada lado). */
    private interface Config { void aplica(Grafo g, Estilo e); }

    private static void pruebaSectores() {
        int rojo = 0xFFCC3322, azul = 0xFF2255CC, verde = 0xFF33AA55, oro = 0xFFEEBB22, gris = 0xFF404040;
        Degradado f1 = Degradado.entre(rojo, 0xFFFFDD44, Mezcla.RGB), f2 = Degradado.entre(rojo, 0xFF22DDFF, Mezcla.RGB);
        Degradado g1 = Degradado.entre(rojo, 0xFF44DD88, Mezcla.RGB), g2 = Degradado.entre(azul, 0xFF44DD88, Mezcla.RGB);
        java.util.LinkedHashMap<String, Config> casos = new java.util.LinkedHashMap<>();
        casos.put("cadena de 3 nodos con lados en el del medio", (g, e) -> {
            Grafo.Nodo a = g.nodo(10, 40, 6), m = g.nodo(50, 70, 9), b = g.nodo(90, 40, 6);
            g.arista(a, m); g.arista(m, b);
            e.color(a, rojo); e.lados(m, verde, oro); e.color(b, azul);
        });
        casos.put("nodo en Y con sectores", (g, e) -> {
            Grafo.Nodo c = g.nodo(50, 50, 8), a = g.nodo(10, 20, 5), b = g.nodo(90, 20, 5), d = g.nodo(50, 95, 5);
            g.arista(c, a); g.arista(c, b); g.arista(c, d);
            e.sectores(c, rojo, verde, azul); e.color(a, oro); e.color(b, gris); e.color(d, rojo);
        });
        casos.put("radios (normal, contra) en un nodo de grado 2 y espina", (g, e) -> {
            Grafo.Nodo a = g.nodo(10, 40, 6), m = g.nodo(50, 70, 9), b = g.nodo(90, 40, 6);
            Grafo.Arista ab = g.arista(a, m); g.arista(m, b);
            e.color(a, rojo); e.radios(m, f2, g1); e.centro(m, rojo); e.color(b, azul);
            e.espina(ab, Degradado.entre(rojo, rojo, Mezcla.RGB));
        });
        casos.put("ajustes heredados del lateral y del arco", (g, e) -> {
            Grafo.Nodo a = g.nodo(10, 40, 6), m = g.nodo(50, 70, 9), b = g.nodo(90, 40, 6);
            g.arista(a, m); g.arista(m, b);
            e.color(a, rojo);
            e.lados(m, verde, oro);
            e.ajusteLateral(m, 0.2); e.ajusteArco(m, 0.8);
            e.color(b, azul);
        });
        casos.put("radio(f) en todos los nodos con otra mezcla", (g, e) -> {
            e.mezcla(Mezcla.RGB);
            Grafo.Nodo a = g.nodo(10, 60, 8), b = g.nodo(60, 60, 8);
            Grafo.Nodo c = g.nodo(110, 60, 8);
            g.arista(a, b); g.arista(b, c);
            e.radio(a, f1); e.radio(b, f1); e.radio(c, g2);
        });
        casos.put("un nodo sin aristas (disco)", (g, e) -> { Grafo.Nodo a = g.nodo(40, 40, 20); e.color(a, verde); });
        casos.put("lazo con cierre (círculo de 3 nodos)", (g, e) -> {
            Grafo.Nodo a = g.nodo(50, 20, 6), b = g.nodo(90, 80, 7), c = g.nodo(10, 80, 8);
            g.arista(a, b); g.arista(b, c); g.arista(c, a);
            e.color(a, rojo); e.lados(b, verde, oro); e.sectores(c, azul, gris); e.mezcla(Mezcla.RGB);
        });
        for (var caso : casos.entrySet())
            for (GeomGrafo.Reparto reparto : GeomGrafo.Reparto.values())
                for (var op : List.of(Opciones.POR_DEFECTO, Opciones.POR_DEFECTO.conSolape(geometria.coordenadas.Solape.TRAZO))) {
                    Grafo g = new Grafo().reparto(reparto);
                    caso.getValue().aplica(g, enGrafo(g));
                    Grafo h = new Grafo().reparto(reparto);
                    var p = new PrototipoPintable.PintableGrafo(h.geom()).reparto(reparto);
                    caso.getValue().aplica(h, enPintable(p));
                    String etiqueta = caso.getKey() + " [" + reparto + ", " + op.solape() + "]";
                    var r = g.bounds();
                    int muestras = 0;
                    // Preparado una vez por escena y modelo: la interpolación nativa y la de siempre coinciden con producción
                    record Caso(Modelo modelo, boolean nativa, PrototipoPintable.Preparado prep) {}
                    List<Caso> preparados = new ArrayList<>();
                    for (Modelo mo : List.of(Modelo.SRGB, Modelo.OKLAB, Modelo.KM))
                        for (boolean nat : new boolean[] { false, true })
                            preparados.add(new Caso(mo, nat, p.nativa(nat).prepara(mo)));
                    for (double x = r.getMinX() - 1; x <= r.getMaxX() + 1; x += 1.5)
                        for (double y = r.getMinY() - 1; y <= r.getMaxY() + 1; y += 1.5) {
                            List<Aporte> actual = new ArrayList<>(), externo = new ArrayList<>();
                            g.prepara(Modelo.SRGB).aporta(x, y, op, actual::add);
                            new PrototipoPintable.Escena(Modelo.SRGB, List.of(p)).aporta(x, y, op, externo::add);
                            if (!actual.equals(externo))
                                throw new AssertionError(etiqueta + " en (" + x + ", " + y + "): " + actual + " != " + externo);
                            for (Caso c : preparados) {
                                g.interpolacionNativa(c.nativa());
                                List<Aporte> prod = new ArrayList<>(), prep = new ArrayList<>();
                                g.prepara(c.modelo()).aporta(x, y, op, prod::add);
                                c.prep().aporta(x, y, op, prep::add);
                                if (!prod.equals(prep))
                                    throw new AssertionError(etiqueta + " " + c.modelo() + (c.nativa() ? " nativo" : "") + " en (" + x + ", " + y + "): " + prod + " != " + prep);
                            }
                            g.interpolacionNativa(false);
                            muestras++;
                        }
                    System.out.printf("  sectores OK: %-62s %d muestras%n", etiqueta, muestras);
                }
    }

    private static void pruebaTexturaPorReparto() {
        Texturas.Textura textura = (u, v) -> v < 0.2 ? 0xFF0000FF
                : v < 0.4 ? 0xFF00FF00
                : v < 0.6 ? 0xFFFFFF00
                : v < 0.8 ? 0xFFFF8800
                : 0xFFFF0000;
        Grafo global = cadenaTexturada(textura, GeomGrafo.Reparto.GLOBAL);
        Grafo porTramo = cadenaTexturada(textura, GeomGrafo.Reparto.POR_GOTA);
        var estiloGlobal = new PrototipoPintable.PintableGrafo(global.geom())
                .textura(textura).reparto(GeomGrafo.Reparto.GLOBAL);
        var estiloPorTramo = new PrototipoPintable.PintableGrafo(porTramo.geom())
                .textura(textura).reparto(GeomGrafo.Reparto.POR_GOTA);

        for (var caso : List.of(
                new Object[] { global, estiloGlobal },
                new Object[] { porTramo, estiloPorTramo })) {
            Grafo referencia = (Grafo) caso[0];
            PrototipoPintable.Pintable externo = (PrototipoPintable.Pintable) caso[1];
            for (double x = 0; x <= 84; x += 1) {
                for (double y = 60; y <= 80; y += 1) {
                    List<Aporte> actual = new ArrayList<>(), separado = new ArrayList<>();
                    referencia.prepara(Modelo.SRGB).aporta(x, y, Opciones.POR_DEFECTO, actual::add);
                    new PrototipoPintable.Escena(Modelo.SRGB, List.of(externo))
                            .aporta(x, y, Opciones.POR_DEFECTO, separado::add);
                    if (!actual.equals(separado))
                        throw new AssertionError("El mapeo de textura debe conservarse en ("
                                + x + ", " + y + "): " + actual + " != " + separado);
                }
            }
            comparaPlotter(referencia, externo);
        }

        if (color(global, 26, 70) == color(porTramo, 26, 70)
                || color(global, 58, 70) == color(porTramo, 58, 70))
            throw new AssertionError("El reparto por tramo debe reiniciar la misma textura en cada arista");
        if (color(porTramo, 8, 70) != 0x0000FF || color(porTramo, 76, 70) != 0xFF0000)
            throw new AssertionError("Las tapas de los extremos abiertos deben conservar los extremos de la textura");

        for (double x = 34; x <= 50; x += 1) {
            for (double y = 62; y <= 78; y += 1) {
                if (color(porTramo, x, y) == 0x0000FF || color(porTramo, x, y) == 0xFF0000)
                    throw new AssertionError("Las tapas de textura no deben repetirse en el nodo interno");
            }
        }
    }

    private static Grafo cadenaTexturada(Texturas.Textura textura, GeomGrafo.Reparto reparto) {
        Grafo grafo = new Grafo().reparto(reparto);
        Grafo.Nodo n1 = grafo.nodo(10, 70, 8);
        Grafo.Nodo n2 = grafo.nodo(42, 70, 8);
        Grafo.Nodo n3 = grafo.nodo(74, 70, 8);
        grafo.arista(n1, n2);
        grafo.arista(n2, n3);
        return grafo.textura(textura);
    }

    private static int color(Grafo grafo, double x, double y) {
        List<Aporte> aportes = new ArrayList<>();
        grafo.prepara(Modelo.SRGB).aporta(x, y, Opciones.POR_DEFECTO, aportes::add);
        if (aportes.isEmpty()) return 0;
        Aporte aporte = aportes.get(0);
        return (int) Math.round(aporte.c0() * 255) << 16
                | (int) Math.round(aporte.c1() * 255) << 8
                | (int) Math.round(aporte.c2() * 255);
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
