package espectral;

import color.Oklab;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * Los tres pigmentos de las láminas espectrales ({@link #AZUL}, {@link #AMARILLO}, {@link #ROJO}) y su reflectancia de 13 bandas
 * ({@link #espectro}), calculada una sola vez por color y compartida entre hilos. Los parámetros de pigmento (dispersión y fuerza
 * de tinte) viven en {@link Paleta} y {@link Carga}.
 */
public final class Pigmentos {
    private Pigmentos() {}


    public static final int AZUL = 0x1A33CC, AMARILLO = 0xE6D91A, ROJO = 0xD91A1A;

    private static final Map<Integer, double[]> ESPECTROS = new ConcurrentHashMap<>();

    /**
     * Reflectancia de 13 bandas de un pigmento sRGB (siempre el mismo array por
     * color).
     */
    public static double[] espectro(int rgb) {
        return ESPECTROS.computeIfAbsent(rgb, k -> AporteE.ESP.reflectancia(new double[]{Oklab.lin(((k >> 16) & 255) / 255.0), Oklab.lin(((k >> 8) & 255) / 255.0), Oklab.lin((k & 255) / 255.0)}));
    }

}
