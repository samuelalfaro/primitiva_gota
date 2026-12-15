package espectral;

import geometria.coordenadas.Opciones;
import geometria.GeomGota;
import geometria.Perfil;
import java.awt.geom.Point2D;

/**
 * Los tres pigmentos base de las láminas espectrales ({@link #P}: ultramar, amarillo cadmio y rojo, con su dispersión y fuerza de
 * tinte) y dos ayudas: {@link #recta} para una gota de espina recta y {@link #k} para la carga del pincel ({@link Carga}) con un
 * porcentaje de cada pigmento. Antes era el estudio #86 «carga del pincel», del que solo queda este material.
 */
public final class Paleta {
    private Paleta() {}


    static final Carga.Pigmento AZ = Carga.Pigmento.de(Pigmentos.AZUL, 0.4, 1.6), AM = Carga.Pigmento.de(Pigmentos.AMARILLO, 3, 0.8), RO = Carga.Pigmento.de(Pigmentos.ROJO, 1.5, 1);
    public static final Carga.Pigmento[] P = { AZ, AM, RO };
    public static final double ESP = 2;

    public static GeomGota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return GeomGota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    public static AporteE.Degradado k(double a, double m, double r, Carga.Concentracion c) {
        return Carga.carga(P, new double[] { a, m, r }, c, x -> ESP);
    }
}
