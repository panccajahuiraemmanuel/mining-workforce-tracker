package tareofaseo.motor;

import java.util.List;
import java.util.Map;

/**
 * Traza de razonamiento de la decisión semanal de un trabajador: nivel, faseo, confianza, motivo y
 * las mejores alternativas evaluadas. Es mutable porque el balanceo y la compuerta QA la corrigen.
 */
public class Traza {

    private String nivel;
    private String faseo;
    private final double confianza;
    private String motivo;
    private final List<Candidato> candidatos;
    private final Map<String, Double> pesos;
    private final int diasHist;

    public Traza(String nivel, String faseo, double confianza, String motivo, List<Candidato> candidatos,
                 Map<String, Double> pesos, int diasHist) {
        this.nivel = nivel;
        this.faseo = faseo;
        this.confianza = confianza;
        this.motivo = motivo;
        this.candidatos = candidatos == null ? List.of() : List.copyOf(candidatos);
        this.pesos = pesos == null ? Map.of() : pesos;
        this.diasHist = diasHist;
    }

    public void corregir(String nuevoFaseo, String nuevoMotivo) {
        this.faseo = nuevoFaseo;
        this.motivo = nuevoMotivo;
    }

    public void setNivel(String nivel) {
        this.nivel = nivel;
    }

    public String getNivel() {
        return nivel;
    }

    public String getFaseo() {
        return faseo;
    }

    public double getConfianza() {
        return confianza;
    }

    public String getMotivo() {
        return motivo;
    }

    public List<Candidato> getCandidatos() {
        return candidatos;
    }

    public Map<String, Double> getPesos() {
        return pesos;
    }

    public int getDiasHist() {
        return diasHist;
    }
}
