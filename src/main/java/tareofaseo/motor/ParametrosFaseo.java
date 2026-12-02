package tareofaseo.motor;

/**
 * Parámetros comunes de los modos de faseo: metrados de la semana, jornada, colchón APU y balanceo.
 */
public record ParametrosFaseo(double m3Concreto, double kgAcero, double m2Encofrado, double jornadaH, double colchonPct,
                              boolean balancear) {

    public ParametrosFaseo {
        if (m3Concreto < 0 || kgAcero < 0 || m2Encofrado < 0) {
            throw new IllegalArgumentException("Los metrados no pueden ser negativos");
        }
        if (jornadaH <= 0) {
            throw new IllegalArgumentException("La jornada debe ser positiva");
        }
    }

    /** Valores por defecto de la interfaz original. */
    public static ParametrosFaseo porDefecto(double jornada) {
        return new ParametrosFaseo(96.50, 170.0, 0.0, jornada, 10.0, true);
    }
}
