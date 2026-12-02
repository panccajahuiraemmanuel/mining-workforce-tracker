package tareofaseo.auditoria;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Propuesta de corrección por una regla de etiqueta (MINA en Inducción o ANTAUTA fuera de Inducción).
 * Equivale a una fila de la tabla COLS_FALSA_IND + REGLA.
 */
public record CorreccionInduccion(int filaExcel, String fecha, String fechaCorte, String dni, String nombre, String puesto,
                                  String area, String recurso, String etiqueta, double hh, double costo, String faseoActual,
                                  String faseoCorregido, int idCorregido, String criterio, double confianza,
                                  String justificacion, String regla) {

    /** Fila para mostrar o exportar. */
    public Map<String, Object> comoFila() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("FILA_EXCEL", filaExcel);
        m.put("FECHA", fecha);
        m.put("FECHA CORTE", fechaCorte);
        m.put("DNI", dni);
        m.put("APELLIDOS Y NOMBRES", nombre);
        m.put("PUESTO", puesto);
        m.put("AREA", area);
        m.put("RECURSO PPTO", recurso);
        m.put("ETIQUETA", etiqueta);
        m.put("HH", hh);
        m.put("COSTO", costo);
        m.put("FASEO ACTUAL", faseoActual);
        m.put("FASEO CORREGIDO", faseoCorregido);
        m.put("ID CORREGIDO", idCorregido);
        m.put("CRITERIO", criterio);
        m.put("CONFIANZA", confianza);
        m.put("JUSTIFICACIÓN", justificacion);
        m.put("REGLA", regla);
        return m;
    }
}
