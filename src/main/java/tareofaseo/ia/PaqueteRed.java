package tareofaseo.ia;

import tareofaseo.modelo.Catalogo;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.util.Tabla;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Red entrenada para un corte: clases, métricas, curva de aprendizaje y probabilidades por fila del corte
 * (con y sin el contexto de la semana).
 */
public class PaqueteRed {

    private final LocalDate corte;
    private final List<String> clases;
    private final MetricasRed metricas;
    private final Tabla curva;
    private final Map<Integer, double[]> probs;
    private final Map<Integer, double[]> probsSinContexto;

    public PaqueteRed(LocalDate corte, List<String> clases, MetricasRed metricas, Tabla curva, Map<Integer, double[]> probs,
                      Map<Integer, double[]> probsSinContexto) {
        this.corte = corte;
        this.clases = List.copyOf(clases);
        this.metricas = metricas;
        this.curva = curva;
        this.probs = probs;
        this.probsSinContexto = probsSinContexto;
    }

    /**
     * probs_permitidas: probabilidades de una fila enmascaradas por las reglas de oficio (sin Inducción)
     * y renormalizadas. Vacío si la fila no está o el oficio no permite ninguna clase aprendida.
     */
    public Map<String, Double> probabilidadesPermitidas(int fila, ReglaOficio regla, boolean sinContexto) {
        double[] p = (sinContexto ? probsSinContexto : probs).get(fila);
        Map<String, Double> out = new LinkedHashMap<>();
        if (p == null) {
            return out;
        }
        double s = 0;
        for (int i = 0; i < clases.size(); i++) {
            String c = clases.get(i);
            if (regla.getPermitidos().contains(c) && !Catalogo.INDUCCION.equals(c)) {
                out.put(c, p[i]);
                s += p[i];
            }
        }
        if (s > 0) {
            for (Map.Entry<String, Double> e : out.entrySet()) {
                e.setValue(e.getValue() / s);
            }
        }
        return out;
    }

    public boolean tienePrediccion(int fila) {
        return probs.containsKey(fila);
    }

    public LocalDate getCorte() {
        return corte;
    }

    public List<String> getClases() {
        return clases;
    }

    public MetricasRed getMetricas() {
        return metricas;
    }

    public Tabla getCurva() {
        return curva;
    }

    /**
     * Probabilidad media que la red asigna a cada faseo sobre todas las filas del corte
     * (en el mismo orden que {@link #getClases()}). Sirve para visualizar la capa de salida.
     */
    public double[] probabilidadMedia() {
        double[] media = new double[clases.size()];
        if (probs.isEmpty()) {
            return media;
        }
        for (double[] p : probs.values()) {
            for (int i = 0; i < media.length && i < p.length; i++) {
                media[i] += p[i];
            }
        }
        for (int i = 0; i < media.length; i++) {
            media[i] /= probs.size();
        }
        return media;
    }
}
