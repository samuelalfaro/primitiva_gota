package espectral;

import coordenadas.Opciones;
import forma.Gota;
import forma.Perfil;
import java.awt.geom.Point2D;

/**
 * Estudio #86: la carga del pincel ({@link Carga}). Escribe {@code carga_pincel.png}:
 * A. porcentajes de rojo (0–20 %) sobre una mezcla 50/50 de ultramar y amarillo, por volumen (izquierda) y percibida (derecha);
 * B. carga distinta en cada extremo de la pincelada, y carga que cambia a lo ancho (centro amarillo, borde azul);
 * C. pincel de dos colores (lado normal azul, lado contra amarillo, el centro comparte la mezcla);
 * D. tallos de azul a amarillo con 0, 5 y 10 % de rojo (volumen a la izquierda, percibida a la derecha).
 */
public class PruebaCarga {
    static final int W = 1000, H = 740, FONDO = 0xFFF5F1E8;
    static final Carga.Pigmento AZ = Carga.Pigmento.de(TresPigmentosE_by_Claude.AZUL, 0.4, 1.6), AM = Carga.Pigmento.de(TresPigmentosE_by_Claude.AMARILLO, 3, 0.8), RO = Carga.Pigmento.de(TresPigmentosE_by_Claude.ROJO, 1.5, 1);
    public static final Carga.Pigmento[] P = { AZ, AM, RO };
    public static final double ESP = 2;

    public static Gota recta(double x1, double y1, double r1, double x2, double y2, double r2) {
        return Gota.lineal(new Point2D.Double(x1, y1), r1, new Point2D.Double(x2, y2), r2, Perfil.recto());
    }

    public static AporteE.Degradado k(double a, double m, double r, Carga.Concentracion c) {
        return Carga.carga(P, new double[] { a, m, r }, c, x -> ESP);
    }

    static void trazo(RejillaE rj, Gota g, AporteE.Degradado a, AporteE.Degradado b, double altura) {
        rj.aporta(AporteE.gota(g, a, a, b, b, altura, Opciones.POR_DEFECTO));
    }

}
