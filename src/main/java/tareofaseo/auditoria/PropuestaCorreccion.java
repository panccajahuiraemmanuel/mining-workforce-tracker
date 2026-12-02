package tareofaseo.auditoria;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cambio de faseo propuesto por la auditoría semanal para una fila, con su validación cruzada
 * (puesto, etiqueta y red) y la marca «Aplicar» que el usuario puede cambiar.
 */
public class PropuestaCorreccion {

    private final Map<String, Object> datos;
    private boolean aplicar;
    private String clase = "";

    PropuestaCorreccion(Map<String, Object> datos) {
        this.datos = new LinkedHashMap<>(datos);
    }

    public int getFilaExcel() {
        return (Integer) datos.get("FILA_EXCEL");
    }

    public String getTipo() {
        return (String) datos.get("Tipo");
    }

    public double getConfianza() {
        return ((Number) datos.get("CONFIANZA")).doubleValue();
    }

    public String getFaseoPropuesto() {
        return (String) datos.get("FASEO PROPUESTO");
    }

    public String getDniKey() {
        return (String) datos.get("DNI_KEY");
    }

    public Object get(String columna) {
        return datos.get(columna);
    }

    public boolean isAplicar() {
        return aplicar;
    }

    public void setAplicar(boolean aplicar) {
        this.aplicar = aplicar;
    }

    public String getClase() {
        return clase;
    }

    void setClase(String clase) {
        this.clase = clase;
    }

    /** Fila para la tabla: Aplicar y Clase primero. */
    public Map<String, Object> comoFila() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("Aplicar", aplicar);
        m.put("Clase", clase);
        m.putAll(datos);
        return m;
    }
}
