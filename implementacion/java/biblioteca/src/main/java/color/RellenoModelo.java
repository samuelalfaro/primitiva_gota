package color;

import geometria.coordenadas.Punto;

/**
 * Un {@link Relleno} que sabe dar su color en el modelo de la escena sin pasar por un ARGB de 8 bits: interpola en ese modelo
 * (ver {@link Modelo#mezcla}) y entrega tres componentes sin recortar y la opacidad. Es opt-in: quien componga puede preferir
 * {@link #aporte} a {@link #argb(Punto)}; el relleno sigue pintando igual en ARGB para todo lo demás. Los rellenos que no lo
 * implementan (por ejemplo, una textura) se usan por su ARGB convertido al modelo.
 */
public interface RellenoModelo extends Relleno {
    /** Color en {@code p} en el modelo dado: {@code out[0..2]} sus componentes y {@code out[3]} la opacidad. */
    void aporte(Punto p, Modelo modelo, double[] out);
}
