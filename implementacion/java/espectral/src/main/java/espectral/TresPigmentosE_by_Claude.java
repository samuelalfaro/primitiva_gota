package espectral;

import color.Oklab;
import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * TresPigmentosE_by_Claude — la misma escena que {@code TresPigmentos_by_Claude} (mismas pinceladas y semilla), pero con el espectro de
 * 13 bandas de extremo a extremo: el degradado de cada pincelada mezcla reflectancias en K/S y la {@link RejillaE} compone las
 * veladuras por capas de Kubelka-Munk banda a banda. Escribe tres_pigmentos_espectral_by_claude.png.
 */
public class TresPigmentosE_by_Claude {

    public static final int AZUL = 0x1A33CC, AMARILLO = 0xE6D91A, ROJO = 0xD91A1A;

    /**
     * Espesor de la capa para opacidad 1 (la lámina anterior usaba «opacidad ×
     * XMAX» con XMAX = 0,6).
     */
    public static final double ESP1 = 0.6;
    /**
     * Parámetros de pigmento (solo con {@link #PARAM}): dispersión S y fuerza
     * de tinte por color.
     */
    static boolean PARAM = false;
    public static final Map<Integer, double[]> PIGMENTOS = Map.of(
            0x1A33CC, new double[]{0.4, 1.6}, // ultramar: transparente (S baja), tinte fuerte
            0xE6D91A, new double[]{3.0, 0.8}, // amarillo cadmio: opaco (S alta), tinte débil
            0xD91A1A, new double[]{1.5, 1.0});  // rojo: cubriente medio

    public static final Map<Integer, double[]> ESPECTROS = new HashMap<>();

    /**
     * Reflectancia de 13 bandas de un pigmento sRGB (siempre el mismo array por
     * color).
     */
    public static double[] espectro(int rgb) {
        return ESPECTROS.computeIfAbsent(rgb, k -> AporteE.ESP.reflectancia(new double[]{Oklab.lin(((k >> 16) & 255) / 255.0), Oklab.lin(((k >> 8) & 255) / 255.0), Oklab.lin((k & 255) / 255.0)}));
    }

    public static double s(int rgb) {
        return PARAM && PIGMENTOS.containsKey(rgb) ? PIGMENTOS.get(rgb)[0] : 1;
    }

    public static double tinte(int rgb) {
        return PARAM && PIGMENTOS.containsKey(rgb) ? PIGMENTOS.get(rgb)[1] : 1;
    }

}
