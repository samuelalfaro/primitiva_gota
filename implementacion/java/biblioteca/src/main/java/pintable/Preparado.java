package pintable;

import geometria.coordenadas.Opciones;
import java.util.function.Consumer;

/**
 * Un {@link Pintable} ya preparado para el modelo de color de quien compone (ver {@link Pintable#prepara}): emite sus
 * {@link Aporte}s directamente en ese modelo. Se obtiene una vez antes de pintar y se consulta por punto; debe poder
 * consultarse desde varios hilos a la vez.
 */
@FunctionalInterface
public interface Preparado {
    /** Lo que se aporta en el punto (x, y), ya en el modelo para el que se preparó. */
    void aporta(double x, double y, Opciones op, Consumer<Aporte> out);
}
