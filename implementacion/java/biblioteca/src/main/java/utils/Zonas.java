package utils;

import java.awt.geom.Rectangle2D;

/**
 * Las zonas de una imagen que toca cada geometría (su caja ampliada con un margen), recortadas a la imagen, para que un
 * rasterizador recorra solo lo necesario: el coste pasa a depender del tamaño de las geometrías y no del de la imagen.
 * Las filas son de píxeles; las columnas, de muestras (n por píxel, {@code n} muestras horizontales).
 */
public final class Zonas {
    private final int n;
    private final int[] fy0, fy1, sx0, sx1;
    private final int yMin, yMax, xMin, xMax;

    /**
     * @param cajas  la caja de cada geometría
     * @param w      ancho de la imagen en píxeles
     * @param h      alto de la imagen en píxeles
     * @param n      muestras por píxel en cada eje
     * @param margen píxeles con los que se amplía cada caja (antialiasing de los bordes)
     */
    public Zonas(Rectangle2D[] cajas, int w, int h, int n, double margen) {
        this.n = n;
        final int ng = cajas.length;
        fy0 = new int[ng]; fy1 = new int[ng]; sx0 = new int[ng]; sx1 = new int[ng];
        int ya = h, yb = 0, xa = w, xb = 0;
        for (int k = 0; k < ng; k++) {
            final Rectangle2D b = cajas[k];
            fy0[k] = (int) Math.max(0, Math.floor(b.getMinY() - margen));
            fy1[k] = (int) Math.min(h, Math.ceil(b.getMaxY() + margen));
            sx0[k] = (int) Math.max(0, Math.floor((b.getMinX() - margen) * n));
            sx1[k] = (int) Math.min((long) w * n, Math.ceil((b.getMaxX() + margen) * n));
            if (fy0[k] >= fy1[k] || sx0[k] >= sx1[k]) { fy1[k] = fy0[k]; sx1[k] = sx0[k]; continue; }   // fuera de la imagen
            ya = Math.min(ya, fy0[k]); yb = Math.max(yb, fy1[k]);
            xa = Math.min(xa, sx0[k] / n); xb = Math.max(xb, (sx1[k] + n - 1) / n);
        }
        yMin = ya; yMax = yb; xMin = xa; xMax = xb;
    }

    /** Primera fila que alguna geometría toca ({@code >= yMax()} si ninguna). */
    public int yMin() { return yMin; }
    /** Una más que la última fila que alguna geometría toca. */
    public int yMax() { return yMax; }
    /** Primera columna de píxeles que alguna geometría toca. */
    public int xMin() { return xMin; }
    /** Una más que la última columna de píxeles que alguna geometría toca. */
    public int xMax() { return xMax; }

    /** Si la geometría {@code k} toca la fila {@code j}. */
    public boolean toca(int k, int j) { return j >= fy0[k] && j < fy1[k]; }
    /** Primera muestra horizontal (en muestras, no en píxeles) que toca la geometría {@code k}. */
    public int desde(int k) { return sx0[k]; }
    /** Una más que la última muestra horizontal que toca la geometría {@code k}. */
    public int hasta(int k) { return sx1[k]; }

    /** Primera muestra de las que tocan alguna geometría de la fila {@code j}; {@code >= hi(j)} si ninguna la toca. */
    public int lo(int j) {
        int lo = Integer.MAX_VALUE;
        for (int k = 0; k < fy0.length; k++) if (toca(k, j)) lo = Math.min(lo, sx0[k]);
        return lo;
    }
    /** Una más que la última muestra de las que tocan alguna geometría de la fila {@code j}. */
    public int hi(int j) {
        int hi = 0;
        for (int k = 0; k < fy0.length; k++) if (toca(k, j)) hi = Math.max(hi, sx1[k]);
        return hi;
    }
}
