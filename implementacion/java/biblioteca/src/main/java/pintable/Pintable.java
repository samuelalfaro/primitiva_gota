package pintable;

import color.Modelo;
import geometria.Geometria;

/**
 * Una {@link Geometria} que se puede pintar. La geometría no conoce el modelo de color: quien compone (una rejilla, un
 * plotter) elige el {@link Modelo} una vez y pide {@link #prepara(Modelo)}; el {@link Preparado} que recibe emite los
 * {@link Aporte}s ya en ese modelo. Es el momento de convertir los colores, o de interpolar directamente en el modelo si
 * el pintable lo permite.
 */
public interface Pintable extends Geometria {
    /** Lo prepara para componer en {@code modelo}. Barato si ya se preparó antes para ese modelo; no pinta nada. */
    Preparado prepara(Modelo modelo);
}
