package geometria;

import color.Modelo;

/**
 * Lo que una geometría aporta en un punto: tres componentes de color (agnósticos: su significado lo da el {@link Modelo}
 * que pidió quien compone), la opacidad del material, la cobertura de la forma y la altura. Sin premultiplicar y sin
 * recortar. Tres {@code float} por componente (y por la opacidad): 32 bits sobran frente a los 8 de un ARGB. La cobertura
 * y la altura son {@code double}: salen de cálculos geométricos y no gastan el redondeo del color.
 * <p>
 * Ojo, hay dos «alturas» con el mismo nombre que viven en planos distintos. La {@code altura} de una arista de un
 * {@code Grafo} ordena los aportes <i>por píxel</i> dentro de ese grafo (quién queda encima en cada cruce). La de este
 * {@code Aporte} es la que ordena entre geometrías: cada geometría la emite ya resuelta y {@link Grupo} la desplaza con
 * su propia {@link Geometria#altura()} antes de ordenar. Hojas en un mismo {@code Grafo}: orden por píxel; hojas en un
 * {@code Grupo}: orden por geometría entera.
 */
public record Aporte(float c0, float c1, float c2, float opacidad, double cobertura, double altura) {

    /**
     * Un color sRGB de 8 bits expresado en el modelo pedido: el alfa es la opacidad.
     * Es el puente de los {@code Relleno}, que siguen dando ARGB.
     */
    public static Aporte de(Modelo modelo, int argb, double cobertura, double altura) {
        final double[] c = new double[3];
        modelo.desdeArgb(argb, c);
        return new Aporte((float) c[0], (float) c[1], (float) c[2], (argb >>> 24) / 255f, cobertura, altura);
    }

    /** El mismo aporte, con la altura desplazada. */
    public Aporte sube(double delta) { return delta == 0 ? this : new Aporte(c0, c1, c2, opacidad, cobertura, altura + delta); }
}
