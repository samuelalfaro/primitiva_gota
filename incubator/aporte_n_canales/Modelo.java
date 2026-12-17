import color.Oklab;
import espectral.EspectralG;

/**
 * Lo que la rejilla pide a un modelo de N canales. «Muestra» es el estado de una submuestra mientras se apilan capas;
 * «píxel» acumula N×N muestras en lineal o premultiplicado. (En la prueba convive con el enum color.Modelo, al que sustituiría.)
 */
public interface Modelo {
    int canales();
    void inicia(int papel, double[] muestra);
    void apila(double[] muestra, float[] c, int desde, double cantidad, double cobertura);
    void acumula(double[] muestra, double[] pixel, int i);
    /** El argb final; {@code papel} es lo que había en la imagen. */
    int resuelve(double[] pixel, int i, int muestras, int papel);

    /** Los tamaños son comunes: hasta 4 valores por píxel. */
    int PIXEL = 4;

    static double c01(double v) { return Math.max(0, Math.min(1, v)); }
    static double[] lineal(int d) {
        return new double[] { Oklab.lin(((d >> 16) & 255) / 255.0), Oklab.lin(((d >> 8) & 255) / 255.0), Oklab.lin((d & 255) / 255.0) };
    }

    /** sRGB de 3 canales, src-over con alfa: lo que hace hoy RejillaF con Modelo.SRGB. */
    class Srgb implements Modelo {
        public int canales() { return 3; }
        public void inicia(int papel, double[] m) { java.util.Arrays.fill(m, 0); }
        public void apila(double[] m, float[] c, int o, double q, double cob) {
            double sa = q * cob;
            for (int i = 0; i < 3; i++) m[i] = c[o + i] * sa + m[i] * (1 - sa);
            m[3] = sa + m[3] * (1 - sa);
        }
        public void acumula(double[] m, double[] p, int i) { p[i] += m[3]; p[i + 1] += m[0]; p[i + 2] += m[1]; p[i + 3] += m[2]; }
        public int resuelve(double[] p, int i, int k2, int dst) {
            double a = p[i] / k2;
            if (a <= 0) return dst;
            double da = (dst >>> 24) / 255.0, kd = da * (1 - a), oa = a + kd;
            int argb = (int) Math.round(oa * 255) << 24;
            for (int ch = 0; ch < 3; ch++) {
                double v = c01(p[i + 1 + ch] / k2 / a) * 255;
                argb |= (int) Math.round((v * a + ((dst >> (16 - 8 * ch)) & 255) * kd) / oa) << (16 - 8 * ch);
            }
            return argb;
        }
    }

    /** Base de las tintas que filtran el papel: la muestra parte de él y se promedia en RGB lineal (como RejillaE). */
    abstract class SobrePapel implements Modelo {
        abstract void lineal(double[] muestra, double[] rgb);
        private final double[] rgb = new double[3];                 // una instancia por hilo
        public void acumula(double[] m, double[] p, int i) { lineal(m, rgb); p[i]++; p[i + 1] += rgb[0]; p[i + 2] += rgb[1]; p[i + 3] += rgb[2]; }
        public int resuelve(double[] p, int i, int k2, int dst) {
            if (p[i] <= 0) return dst;
            double[] sus = Modelo.lineal(dst);
            int argb = 0xFF000000;
            for (int ch = 0; ch < 3; ch++)
                argb |= (int) Math.round(c01(Oklab.gam(c01((p[i + 1 + ch] + (k2 - p[i]) * sus[ch]) / k2))) * 255) << (16 - 8 * ch);
            return argb;
        }
    }

    /** Kubelka-Munk espectral: canales = reflectancias; cantidad = espesor óptico s·espesor. */
    class Km extends SobrePapel {
        private final EspectralG esp;
        public Km(EspectralG esp) { this.esp = esp; }
        public int canales() { return esp.n; }
        public void inicia(int papel, double[] m) { System.arraycopy(esp.reflectancia(Modelo.lineal(papel)), 0, m, 0, esp.n); }
        public void apila(double[] m, float[] c, int o, double X, double cob) {
            if (X <= 1e-9) return;
            for (int i = 0; i < esp.n; i++) {
                double ri = Math.max(0.003, Math.min(0.997, c[o + i]));
                double aa = 1 + (1 - ri) * (1 - ri) / (2 * ri), bb = Math.sqrt(aa * aa - 1);
                double ex = Math.exp(-2 * Math.max(1e-9, bb * X)), cth = (1 + ex) / (1 - ex);
                double rn = (1 - m[i] * (aa - bb * cth)) / (aa - m[i] + bb * cth);
                m[i] = cob * rn + (1 - cob) * m[i];
            }
        }
        void lineal(double[] m, double[] rgb) { System.arraycopy(esp.aLineal(m), 0, rgb, 0, 3); }
    }

    /** CMYK ingenuo (sin perfil ICC): canales = cobertura de cada tinta; una capa tapa a la anterior (src-over). */
    class Cmyk extends SobrePapel {
        private final boolean sobreimprime, acumula;
        public Cmyk() { this(false); }
        /** Con {@code sobreimprime}, una capa de solo K no borra el CMY que tiene debajo (no lo «cala»). */
        public Cmyk(boolean sobreimprime) { this(sobreimprime, false); }
        private Cmyk(boolean sobreimprime, boolean acumula) { this.sobreimprime = sobreimprime; this.acumula = acumula; }
        /** Tintas transparentes: cada capa suma sobre lo que queda libre, 1 − (1 − abajo)(1 − arriba). El negro siempre sobreimprime. */
        public static Cmyk acumulativa() { return new Cmyk(true, true); }
        public int canales() { return 4; }
        public void inicia(int papel, double[] m) {
            double r = ((papel >> 16) & 255) / 255.0, g = ((papel >> 8) & 255) / 255.0, b = (papel & 255) / 255.0;
            m[0] = 1 - r; m[1] = 1 - g; m[2] = 1 - b; m[3] = 0;
        }
        public void apila(double[] m, float[] c, int o, double q, double cob) {
            double sa = q * cob;
            boolean soloK = sobreimprime && c[o] == 0 && c[o + 1] == 0 && c[o + 2] == 0;
            if (acumula) for (int i = 0; i < 4; i++) m[i] += c[o + i] * sa * (1 - m[i]);
            else for (int i = soloK ? 3 : 0; i < 4; i++) m[i] += (c[o + i] - m[i]) * sa;
        }
        void lineal(double[] m, double[] rgb) { for (int i = 0; i < 3; i++) rgb[i] = Oklab.lin(c01((1 - m[i]) * (1 - m[3]))); }
    }

    /** Duotono: 2 canales = cantidad de cada tinta. Las tintas filtran (Beer-Lambert simplificado): nunca tapan. */
    class Duotono extends SobrePapel {
        private final double[] a, b;                                   // transmitancia lineal de cada tinta a plena carga
        public Duotono(int rgbA, int rgbB) { a = Modelo.lineal(rgbA); b = Modelo.lineal(rgbB); }
        public int canales() { return 2; }
        public void inicia(int papel, double[] m) { System.arraycopy(Modelo.lineal(papel), 0, m, 0, 3); }
        public void apila(double[] m, float[] c, int o, double q, double cob) {
            for (int i = 0; i < 3; i++) {
                double t = Math.pow(Math.max(0.003, a[i]), c[o] * q) * Math.pow(Math.max(0.003, b[i]), c[o + 1] * q);
                m[i] *= 1 - cob + cob * t;
            }
        }
        void lineal(double[] m, double[] rgb) { System.arraycopy(m, 0, rgb, 0, 3); }
    }

    /**
     * Luz: canales = emisión en RGB lineal; las capas suman y el orden no importa. Con {@code ocluye}, cada capa además tapa
     * lo que tiene detrás según su cantidad, y entonces el orden sí importa.
     */
    class Luz extends SobrePapel {
        private final boolean ocluye;
        public Luz(boolean ocluye) { this.ocluye = ocluye; }
        public int canales() { return 3; }
        public void inicia(int papel, double[] m) { System.arraycopy(Modelo.lineal(papel), 0, m, 0, 3); }
        public void apila(double[] m, float[] c, int o, double q, double cob) {
            double sa = q * cob;
            for (int i = 0; i < 3; i++) m[i] = m[i] * (ocluye ? 1 - sa : 1) + c[o + i] * sa;
        }
        void lineal(double[] m, double[] rgb) { System.arraycopy(m, 0, rgb, 0, 3); }
    }

    /**
     * N placas de tinta, sin papel: solo para {@code RejillaN.entinta}. Con {@code cantidad >= 0} la capa sobreimprime (las tintas se
     * acumulan, 1 − (1 − abajo)(1 − arriba)); con {@code cantidad < 0} la capa «cala»: sustituye lo que hay debajo, con |cantidad|.
     */
    class Placas implements Modelo {
        private final int n;
        public Placas(int n) { this.n = n; }
        public int canales() { return n; }
        public void inicia(int papel, double[] m) { java.util.Arrays.fill(m, 0); }
        public void apila(double[] m, float[] c, int o, double q, double cob) {
            double sa = Math.abs(q) * cob;
            // NaN = "este aporte no toca ese canal" (cada plancha puede sumar o calar por separado)
            if (q >= 0) for (int i = 0; i < n; i++) { if (!Float.isNaN(c[o + i])) m[i] += c[o + i] * sa * (1 - m[i]); }
            else for (int i = 0; i < n; i++) { if (!Float.isNaN(c[o + i])) m[i] += (c[o + i] - m[i]) * sa; }
        }
        public void acumula(double[] m, double[] p, int i) { throw new UnsupportedOperationException("solo para entinta"); }
        public int resuelve(double[] p, int i, int k2, int papel) { throw new UnsupportedOperationException("solo para entinta"); }
    }
}
