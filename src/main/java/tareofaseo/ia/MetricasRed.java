package tareofaseo.ia;

import tareofaseo.util.Tabla;
import java.util.List;

/** Métricas de entrenamiento y validación de la red de faseo. */
public class MetricasRed {

    private final List<String> clases;
    private final List<String> cortesEntrenamiento;
    private String corteValidacion;
    private int nValidacion;
    private double accConContexto = Double.NaN;
    private double accSinContexto = Double.NaN;
    private double top2SinContexto = Double.NaN;
    private double accBaseline = Double.NaN;
    private Tabla porClase = Tabla.vacia();
    private int nEntrenamiento;
    private int nCaracteristicas;
    private int oculta;
    private int epocas;

    public MetricasRed(List<String> clases, List<String> cortesEntrenamiento) {
        this.clases = clases;
        this.cortesEntrenamiento = cortesEntrenamiento;
    }

    void registrarValidacion(String corte, int n, double conCtx, double sinCtx, double top2, double baseline, Tabla porClase) {
        this.corteValidacion = corte;
        this.nValidacion = n;
        this.accConContexto = conCtx;
        this.accSinContexto = sinCtx;
        this.top2SinContexto = top2;
        this.accBaseline = baseline;
        this.porClase = porClase;
    }

    void registrarEntrenamiento(int n, int caracteristicas, int oculta, int epocas) {
        this.nEntrenamiento = n;
        this.nCaracteristicas = caracteristicas;
        this.oculta = oculta;
        this.epocas = epocas;
    }

    public boolean tieneValidacion() {
        return corteValidacion != null;
    }

    public List<String> getClases() {
        return clases;
    }

    public List<String> getCortesEntrenamiento() {
        return cortesEntrenamiento;
    }

    public String getCorteValidacion() {
        return corteValidacion;
    }

    public int getNValidacion() {
        return nValidacion;
    }

    public double getAccConContexto() {
        return accConContexto;
    }

    public double getAccSinContexto() {
        return accSinContexto;
    }

    public double getTop2SinContexto() {
        return top2SinContexto;
    }

    public double getAccBaseline() {
        return accBaseline;
    }

    public Tabla getPorClase() {
        return porClase;
    }

    public int getNEntrenamiento() {
        return nEntrenamiento;
    }

    public int getNCaracteristicas() {
        return nCaracteristicas;
    }

    public int getOculta() {
        return oculta;
    }

    public int getEpocas() {
        return epocas;
    }
}
