package color;

/**
 * El modelo de color en el que se expresan los tres componentes de un aporte y en el que se compone. Los componentes
 * son siempre tres {@code float}, y su significado lo da el modelo:
 * <ul>
 *   <li>{@link #SRGB}: R, G, B codificados (gamma sRGB) en [0, 1];</li>
 *   <li>{@link #LINEAL}: R, G, B lineales en [0, 1];</li>
 *   <li>{@link #OKLAB}: L, a, b de Oklab;</li>
 *   <li>{@link #KM}: Kubelka-Munk de dos flujos por canal en RGB lineal: el componente es la reflectancia a espesor
 *       infinito y la opacidad del aporte, el espesor.</li>
 * </ul>
 * Los valores no se recortan: fuera de gamut viajan hasta el volcado final ({@link #aSrgb}). La opacidad y la cobertura
 * no dependen del modelo.
 * <p>
 * Quien compone pide el modelo ({@code Geometria.aporta(x, y, op, modelo, out)}) y quien emite convierte una sola vez.
 */
public enum Modelo {
    SRGB, LINEAL, OKLAB, KM;

    /** Los modelos que guardan RGB lineal (la composición se hace sobre la misma representación). */
    private boolean lineal() { return this == LINEAL || this == KM; }

    /** RGB lineal (sin recortar) de tres componentes de este modelo. */
    public void aLineal(double c0, double c1, double c2, double[] out) {
        switch (this) {
            case OKLAB -> Oklab.aLineal(c0, c1, c2, out);
            case SRGB -> { out[0] = lin(c0); out[1] = lin(c1); out[2] = lin(c2); }
            default -> { out[0] = c0; out[1] = c1; out[2] = c2; }
        }
    }

    /** Tres componentes de este modelo a partir de un RGB lineal (sin recortar). */
    public void desdeLineal(double r, double g, double b, double[] out) {
        switch (this) {
            case OKLAB -> Oklab.desdeLineal(r, g, b, out);
            case SRGB -> { out[0] = Oklab.gam(r); out[1] = Oklab.gam(g); out[2] = Oklab.gam(b); }
            default -> { out[0] = r; out[1] = g; out[2] = b; }
        }
    }

    /** Pasa tres componentes de otro modelo a este (sin recortar). */
    public void desde(Modelo otro, double c0, double c1, double c2, double[] out) {
        if (otro == this || (otro.lineal() && lineal())) { out[0] = c0; out[1] = c1; out[2] = c2; return; }
        otro.aLineal(c0, c1, c2, out);
        desdeLineal(out[0], out[1], out[2], out);
    }

    /** Los tres componentes de un color sRGB de 8 bits (se ignora el alfa). */
    public void desdeArgb(int argb, double[] out) {
        if (this == OKLAB) { double[] o = Oklab.desdeSrgb(argb); out[0] = o[0]; out[1] = o[1]; out[2] = o[2]; return; }
        double r = ((argb >> 16) & 255) / 255.0, g = ((argb >> 8) & 255) / 255.0, b = (argb & 255) / 255.0;
        if (this == SRGB) { out[0] = r; out[1] = g; out[2] = b; return; }
        out[0] = Oklab.lin(r); out[1] = Oklab.lin(g); out[2] = Oklab.lin(b);
    }

    /** Los tres componentes de un color sRGB de 8 bits y, en {@code out[3]}, su opacidad (alfa / 255). */
    public void componentes(int argb, double[] out) {
        desdeArgb(argb, out);
        out[3] = (argb >>> 24) / 255.0;
    }

    /**
     * Interpolación nativa: mezcla {@code a} y {@code b} (tres componentes de este modelo y la opacidad en el cuarto, sin
     * cuantizar ni recortar) con peso {@code u} de {@code b}. En SRGB, LINEAL y OKLAB es lineal en los componentes con la opacidad como
     * peso (alfa premultiplicado, como {@code Mezcla.RGB} y {@code RGB_LINEAL}), así que en colores opacos da lo mismo que
     * esa mezcla (y que {@code LCH} en OKLAB) salvo el redondeo a 8 bits. Con alfa menor que 1, {@code LCH} no premultiplica y la nativa sí. En KM mezcla la absorción/dispersión K/S de cada canal
     * (igual dispersión para los dos colores) y la opacidad en lineal. {@code out} puede ser {@code a} o {@code b}.
     */
    public void mezcla(double[] a, double[] b, double u, double[] out) {
        if (u <= 0) { System.arraycopy(a, 0, out, 0, 4); return; }
        if (u >= 1) { System.arraycopy(b, 0, out, 0, 4); return; }
        final double oa = a[3], ob = b[3], o = oa + (ob - oa) * u;
        if (this == KM) {
            for (int i = 0; i < 3; i++) out[i] = ksAReflectancia(ks(a[i]) + (ks(b[i]) - ks(a[i])) * u);
            out[3] = o;
            return;
        }
        if (o <= 0) { out[0] = out[1] = out[2] = out[3] = 0; return; }
        for (int i = 0; i < 3; i++) out[i] = (a[i] * oa + (b[i] * ob - a[i] * oa) * u) / o;
        out[3] = o;
    }

    /** Reflectancia mínima al mezclar en K/S: un canal de reflectancia 0 (un sRGB puro) tendría K/S infinito y se comería cualquier mezcla; un pigmento real nunca absorbe todo. */
    private static final double R_MIN = 0.02;

    /** K/S de Kubelka-Munk a espesor infinito: (1 - R)^2 / 2R. */
    private static double ks(double r) { double c = Math.max(r, R_MIN); return (1 - c) * (1 - c) / (2 * c); }

    private static double ksAReflectancia(double ks) { return 1 + ks - Math.sqrt(ks * ks + 2 * ks); }

    /** sRGB codificado y recortado a [0, 1] de tres componentes de este modelo. */
    public void aSrgb(double c0, double c1, double c2, double[] out) {
        if (this == SRGB) { out[0] = c0; out[1] = c1; out[2] = c2; }
        else {
            aLineal(c0, c1, c2, out);
            out[0] = Oklab.gam(out[0]); out[1] = Oklab.gam(out[1]); out[2] = Oklab.gam(out[2]);
        }
        for (int i = 0; i < 3; i++) out[i] = Math.max(0, Math.min(1, out[i]));
    }

    /** sRGB codificado → lineal, simétrico para negativos (inverso de {@link Oklab#gam}). */
    private static double lin(double c) { return c < 0 ? -Oklab.lin(-c) : Oklab.lin(c); }
}
