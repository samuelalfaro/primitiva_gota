/** Aporte unificado: N canales (su significado lo da la Tinta), una cantidad (opacidad, o s·espesor en KM), cobertura y altura. */
public record AporteN(float[] c, float cantidad, double cobertura, double altura) {
    @FunctionalInterface public interface Geo {
        void aporta(double x, double y, java.util.function.Consumer<AporteN> out);
    }
}
