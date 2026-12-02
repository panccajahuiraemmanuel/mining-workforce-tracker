package tareofaseo.motor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Decisiones de una corrida: faseo, razón y puntaje por fila de Excel, más la traza por trabajador
 * (los diccionarios decisiones/razones/scores/trazas del Python).
 */
public class EstadoDecisiones {

    private final Map<Integer, String> decisiones = new LinkedHashMap<>();
    private final Map<Integer, String> razones = new LinkedHashMap<>();
    private final Map<Integer, Double> scores = new LinkedHashMap<>();
    private final Map<String, Traza> trazas = new LinkedHashMap<>();

    public void decidir(int fila, String faseo, String razon, double score) {
        decisiones.put(fila, faseo);
        razones.put(fila, razon);
        scores.put(fila, score);
    }

    /** Cambia el faseo (y opcionalmente la razón) sin tocar el puntaje. */
    public void cambiar(int fila, String faseo, String razon) {
        decisiones.put(fila, faseo);
        if (razon != null) {
            razones.put(fila, razon);
        }
    }

    public void setScore(int fila, double score) {
        scores.put(fila, score);
    }

    public void registrarTraza(String dniKey, Traza t) {
        trazas.put(dniKey, t);
    }

    public boolean tieneDecision(int fila) {
        return decisiones.containsKey(fila);
    }

    public String decision(int fila) {
        return decisiones.get(fila);
    }

    public String razon(int fila) {
        return razones.getOrDefault(fila, "");
    }

    public double score(int fila, double porDefecto) {
        return scores.getOrDefault(fila, porDefecto);
    }

    public Traza traza(String dniKey) {
        return trazas.get(dniKey);
    }

    public Map<Integer, String> getDecisiones() {
        return Collections.unmodifiableMap(decisiones);
    }

    public Map<String, Traza> getTrazas() {
        return Collections.unmodifiableMap(trazas);
    }
}
