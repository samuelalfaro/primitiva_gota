
package utils;

/**
 * Ruido de gradientes 2D con 4 octavas, cada una girada un ángulo distinto para
 * disimular la rejilla. Valores en [0, 1].
 * 
 * Generador de ruido en [0, 1] con longitud de onda base (para poder cambiar de
 * ruido en las pruebas).
 */
public interface Ruido {

    double fbm(double x, double y, double longitudOnda);
}
