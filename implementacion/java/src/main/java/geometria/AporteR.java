package geometria;

/**
 * Lo que una geometría aporta en un punto: color, cobertura y altura.
 * <p>
 * Ojo, hay dos «alturas» con el mismo nombre que viven en planos distintos. La {@code altura} de una arista de un
 * {@code Grafo} ordena los aportes <i>por píxel</i> dentro de ese grafo (quién queda encima en cada cruce). La de este
 * {@code Aporte} es la que ordena entre geometrías: cada geometría la emite ya resuelta y {@link Grupo} la desplaza con
 * su propia {@link Geometria#altura()} antes de ordenar. Hojas en un mismo {@code Grafo}: orden por píxel; hojas en un
 * {@code Grupo}: orden por geometría entera.
 */
public record AporteR(int argb, double cobertura, double altura) {}