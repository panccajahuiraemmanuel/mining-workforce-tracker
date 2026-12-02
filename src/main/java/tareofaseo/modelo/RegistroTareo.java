package tareofaseo.modelo;

import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Una fila de la hoja BD (un trabajador en un día). Reemplaza a cada fila del DataFrame df_bd.
 * Los campos de negocio están encapsulados; los valores originales del Excel se conservan para mostrarlos.
 */
public class RegistroTareo {

    private final int filaExcel;
    private final String dni;
    private final String dniKey;
    private final String nombre;
    private final String puesto;
    private final String area;
    private final String recursoPpto;
    private final String etiqueta;
    private final LocalDate fecha;
    private LocalDate corte;
    private final double hh;
    private double costo;
    private String faseo;
    private int idFaseo;
    private int idRecurso;
    private final boolean colorAmarillo;
    private boolean corregidoApp;
    private final Map<String, Object> valoresOriginales;

    // Resultado de un modo de faseo (columnas ES_CELDA_AMARILLA, EXPLICACION_NEURONA, SCORE_ANALITICO)
    private boolean celdaCompletada;
    private String explicacion = "Dato original intacto en Excel";
    private double scoreAnalitico = Double.NaN;

    public RegistroTareo(int filaExcel, String dni, String nombre, String puesto, String area, String recursoPpto,
                         String etiqueta, LocalDate fecha, LocalDate corte, double hh, double costo, String faseo,
                         int idFaseo, int idRecurso, boolean colorAmarillo, Map<String, Object> valoresOriginales) {
        this.filaExcel = filaExcel;
        this.dni = dni;
        this.dniKey = Texto.normalizarDni(dni);
        this.nombre = nombre;
        this.puesto = puesto;
        this.area = area == null ? "" : area;
        this.recursoPpto = recursoPpto;
        this.etiqueta = etiqueta;
        this.fecha = fecha;
        this.corte = corte;
        this.hh = hh;
        this.costo = costo;
        this.faseo = faseo;
        this.idFaseo = idFaseo;
        this.idRecurso = idRecurso;
        this.colorAmarillo = colorAmarillo;
        this.valoresOriginales = valoresOriginales == null ? new LinkedHashMap<>() : valoresOriginales;
    }

    /** Copia profunda (df.copy()). */
    public RegistroTareo copia() {
        RegistroTareo r = new RegistroTareo(filaExcel, dni, nombre, puesto, area, recursoPpto, etiqueta, fecha, corte,
                hh, costo, faseo, idFaseo, idRecurso, colorAmarillo, valoresOriginales);
        r.corregidoApp = corregidoApp;
        r.celdaCompletada = celdaCompletada;
        r.explicacion = explicacion;
        r.scoreAnalitico = scoreAnalitico;
        return r;
    }

    /** Cambia el faseo y su ID como lo hacen las correcciones de la app. */
    public void asignarFaseo(String nuevo, boolean marcarCorregido) {
        this.faseo = nuevo;
        this.idFaseo = Catalogo.idDe(nuevo, 107);
        if (marcarCorregido) {
            this.corregidoApp = true;
        }
    }

    /** Solo cambia el texto del faseo (borradores de auditoría). */
    public void setFaseo(String faseo) {
        this.faseo = faseo;
    }

    public void setIdFaseo(int idFaseo) {
        this.idFaseo = idFaseo;
    }

    public void setIdRecurso(int idRecurso) {
        this.idRecurso = idRecurso;
    }

    public void setCosto(double costo) {
        this.costo = costo;
    }

    public void setCorte(LocalDate corte) {
        this.corte = corte;
    }

    public void marcarCompletada(String explicacion, double score) {
        this.celdaCompletada = true;
        this.explicacion = explicacion;
        this.scoreAnalitico = score;
    }

    /** true si la celda FASEO MO está vacía (isna o "", "nan", "0", "(en blanco)"). */
    public boolean esFaseoVacio() {
        return Texto.esVacio(faseo);
    }

    /** Vacío en sentido estricto: nulo, "" o "nan" (no trata "0" como vacío). */
    public boolean esFaseoVacioEstricto() {
        return faseo == null || faseo.trim().isEmpty() || faseo.trim().equals("nan");
    }

    /** str(FASEO MO) de pandas: "nan" si no hay valor. */
    public String faseoTexto() {
        return faseo == null ? "nan" : faseo;
    }

    /** CAT_CLEAN = RECURSO PPTO en mayúsculas sin espacios externos. */
    public String categoria() {
        return recursoPpto == null ? "NAN" : recursoPpto.trim().toUpperCase(Locale.ROOT);
    }

    /** Categoría normalizada (sin tildes). */
    public String categoriaNormalizada() {
        return Texto.normalizar(recursoPpto);
    }

    public boolean esInduccion() {
        return Catalogo.INDUCCION.equals(faseoTexto().trim()) || idFaseo == 116;
    }

    // ---------------------------------------------------------------- getters

    public int getFilaExcel() {
        return filaExcel;
    }

    public String getDni() {
        return dni;
    }

    public String getDniKey() {
        return dniKey;
    }

    public String getNombre() {
        return nombre == null ? "" : nombre;
    }

    public String getPuesto() {
        return puesto == null ? "" : puesto;
    }

    public String getArea() {
        return area;
    }

    public String getRecursoPpto() {
        return recursoPpto;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalDate getCorte() {
        return corte;
    }

    public double getHh() {
        return hh;
    }

    public double getCosto() {
        return costo;
    }

    public String getFaseo() {
        return faseo;
    }

    public int getIdFaseo() {
        return idFaseo;
    }

    public int getIdRecurso() {
        return idRecurso;
    }

    public boolean tieneColorAmarillo() {
        return colorAmarillo;
    }

    public boolean isCorregidoApp() {
        return corregidoApp;
    }

    public boolean isCeldaCompletada() {
        return celdaCompletada;
    }

    public String getExplicacion() {
        return explicacion;
    }

    public double getScoreAnalitico() {
        return scoreAnalitico;
    }

    public Map<String, Object> getValoresOriginales() {
        return valoresOriginales;
    }
}
