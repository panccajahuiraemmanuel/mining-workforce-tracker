package tareofaseo.analisis;

import java.util.Map;

/**
 * Historial individual ponderado de un trabajador (DNI): distribución de faseos, último faseo válido,
 * faseo del corte anterior y textos de resumen.
 */
public record PerfilHistorico(int totalDiasHist, String ultimoValido, String corteAntFaseo, int rachaLen,
                              Map<String, Double> distribucion, String resumenTxt, String ultimosDiasTxt) {

    /** Perfil de alguien sin historial válido. */
    public static final PerfilHistorico SIN_HISTORIAL_VALIDO =
            new PerfilHistorico(0, null, null, 0, Map.of(), "Sin historial previo válido", "—");

    /** Perfil vacío ({} en Python) para quien no aparece en el historial. */
    public static final PerfilHistorico VACIO = new PerfilHistorico(0, null, null, 0, Map.of(), "Sin historial previo", "—");

    public double pesoEn(String faseo) {
        return distribucion.getOrDefault(faseo, 0.0);
    }
}
