package geometria.coordenadas;


import geometria.forma.Camino;

/**
 * Cómo se reparte el eje v de la tira entre las dos tapas y el cuerpo: es la malla interna de la gota sobre la que
 * se calculan colores y texturas. No cambia la forma de la gota, solo qué fracción de v (y por tanto de la textura)
 * ocupa cada zona. Forma parte de las {@link Opciones} de pintado.
 */
public interface Tira {

    /** Los cortes de v para esta geometría. */
    Cortes cortes(Camino g);

    /**
     * Tapa trasera, cuerpo y tapa delantera en proporción 1 : 2 : 1 (v1 = 1/4, v3 = 3/4), con v lineal en la longitud de arco
     * del camino: la textura y el degradado no se estiran donde la curva acelera (la t de una Bézier depende de la longitud de
     * los tiradores, no de la forma).
     */
    Tira POR_DEFECTO = new PorLongitud(new Pesos(1, 2, 1));

    /**
     * La misma tira 1 : 2 : 1 con v lineal en el parámetro t del camino. Es lo que hacía {@link #POR_DEFECTO} antes; sirve para
     * los estudios (pliegues, solapes) donde no se quiere suavizar con la longitud de arco las irregularidades de t.
     */
    Tira EN_T = new Pesos(1, 2, 1);

    /**
     * Reparto por pesos: la parte de v que ocupan la tapa trasera, el cuerpo y la tapa delantera. Dentro del cuerpo v
     * es lineal en t.
     */
    static Tira pesos(double wTapa1, double wCuerpo, double wTapa2) { return new Pesos(wTapa1, wCuerpo, wTapa2); }

    /** Reparto según la longitud real: tapas de longitud r1 y r2, cuerpo del largo del camino. La textura no se estira más en un tramo que en otro. */
    static Tira proporcional() { return Proporcional.INSTANCIA; }

    /**
     * La misma tira con v lineal en la longitud de arco del camino, no en t: la textura no se estira donde la curva
     * acelera (t avanza más deprisa).
     */
    static Tira porLongitud(Tira base) { return new PorLongitud(base); }

    /**
     * Cortes dados, independientes de la geometría, con v lineal en la longitud de arco dentro del cuerpo. Los usa
     * {@code Grafo} para que v corra por toda la composición y no se reinicie en cada gota.
     */
    static Tira fija(double c1, double c3) { return new Fija(new Cortes(c1, c3, true)); }

    record Fija(Cortes cortes) implements Tira {
        @Override public Cortes cortes(Camino g) { return cortes; }
    }

    record PorLongitud(Tira base) implements Tira {
        @Override public Cortes cortes(Camino g) {
            Cortes c = base.cortes(g);
            return new Cortes(c.c1(), c.c3(), true);
        }
    }

    record Pesos(double wTapa1, double wCuerpo, double wTapa2) implements Tira {
        public Pesos {
            if (!(wTapa1 > 0) || !(wCuerpo > 0) || !(wTapa2 > 0) || !Double.isFinite(wTapa1 + wCuerpo + wTapa2))
                throw new IllegalArgumentException("los pesos de la tira deben ser finitos y > 0");
        }

        @Override public Cortes cortes(Camino g) {
            double s = wTapa1 + wCuerpo + wTapa2, c1 = wTapa1 / s, c3 = (wTapa1 + wCuerpo) / s;
            return new Cortes(c1, c3);
        }
    }

    record Proporcional() implements Tira {
        private static final Proporcional INSTANCIA = new Proporcional();

        @Override public Cortes cortes(Camino g) {
            double largo = 0, px = g.cx(0), py = g.cy(0);
            for (int i = 1; i <= 400; i++) {
                double x = g.cx(i / 400.0), y = g.cy(i / 400.0), dx = px - x, dy = py - y;
                largo += Math.sqrt(dx * dx + dy * dy);
                px = x; py = y;
            }
            double r1 = g.rad(0), r2 = g.rad(1);
            double mini = 1e-3 * (r1 + r2 + largo + 1e-9);
            return new Pesos(Math.max(r1, mini), Math.max(largo, mini), Math.max(r2, mini)).cortes(g);
        }
    }
}
