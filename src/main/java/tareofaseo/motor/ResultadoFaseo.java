package tareofaseo.motor;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.util.Tabla;
import java.util.List;
import java.util.Map;

/** Todo lo que produce un modo de faseo (el diccionario "res" del Python). */
public class ResultadoFaseo {

    private final String modo;
    private final BaseDatosTareo completado;
    private final List<FilaResumen> resumenTodos;
    private final Tabla resumenUltimo;
    private final Tabla auditoria;
    private final Tabla anomaliasPost;
    private final Tabla comparativaCortes;
    private final Tabla razonamiento;
    private final Tabla cobertura;
    private final Map<Integer, String> decisiones;
    private final Map<String, MetaFaseo> metas;
    private final Map<String, Traza> trazas;
    private final int violacionesQa;
    private Tabla balance = Tabla.vacia();
    private int nBalance;

    public ResultadoFaseo(String modo, BaseDatosTareo completado, List<FilaResumen> resumenTodos, Tabla resumenUltimo,
                          Tabla auditoria, Tabla anomaliasPost, Tabla comparativaCortes, Tabla razonamiento, Tabla cobertura,
                          Map<Integer, String> decisiones, Map<String, MetaFaseo> metas, Map<String, Traza> trazas, int violacionesQa) {
        this.modo = modo;
        this.completado = completado;
        this.resumenTodos = resumenTodos;
        this.resumenUltimo = resumenUltimo;
        this.auditoria = auditoria;
        this.anomaliasPost = anomaliasPost;
        this.comparativaCortes = comparativaCortes;
        this.razonamiento = razonamiento;
        this.cobertura = cobertura;
        this.decisiones = decisiones;
        this.metas = metas;
        this.trazas = trazas;
        this.violacionesQa = violacionesQa;
    }

    void setBalance(Tabla balance, int nBalance) {
        this.balance = balance;
        this.nBalance = nBalance;
    }

    public String getModo() {
        return modo;
    }

    public BaseDatosTareo getCompletado() {
        return completado;
    }

    public List<FilaResumen> getResumenTodos() {
        return resumenTodos;
    }

    public Tabla getResumenUltimo() {
        return resumenUltimo;
    }

    public Tabla getAuditoria() {
        return auditoria;
    }

    public Tabla getAnomaliasPost() {
        return anomaliasPost;
    }

    public Tabla getComparativaCortes() {
        return comparativaCortes;
    }

    public Tabla getRazonamiento() {
        return razonamiento;
    }

    public Tabla getCobertura() {
        return cobertura;
    }

    public Map<Integer, String> getDecisiones() {
        return decisiones;
    }

    public Map<String, MetaFaseo> getMetas() {
        return metas;
    }

    public Map<String, Traza> getTrazas() {
        return trazas;
    }

    public int getViolacionesQa() {
        return violacionesQa;
    }

    public Tabla getBalance() {
        return balance;
    }

    public int getNBalance() {
        return nBalance;
    }
}
