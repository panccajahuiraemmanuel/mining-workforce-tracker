package tareofaseo.lectura;

/** Cuántos datos faltantes (fórmulas sin caché) se reconstruyeron desde la hoja «Datos». */
public class ReporteReparacion {

    private int cortesReparados;
    private int idFaseoReparados;
    private int idRecursoReparados;
    private int costosReparados;
    private boolean usoHojaDatos;

    void sumarCortes(int n) {
        cortesReparados += n;
    }

    void setIdFaseoReparados(int n) {
        idFaseoReparados = n;
    }

    void setIdRecursoReparados(int n) {
        idRecursoReparados = n;
    }

    void setCostosReparados(int n) {
        costosReparados = n;
    }

    void setUsoHojaDatos(boolean v) {
        usoHojaDatos = v;
    }

    public int getCortesReparados() {
        return cortesReparados;
    }

    public int getIdFaseoReparados() {
        return idFaseoReparados;
    }

    public int getIdRecursoReparados() {
        return idRecursoReparados;
    }

    public int getCostosReparados() {
        return costosReparados;
    }

    public boolean isUsoHojaDatos() {
        return usoHojaDatos;
    }

    public int total() {
        return cortesReparados + idFaseoReparados + idRecursoReparados + costosReparados;
    }
}
