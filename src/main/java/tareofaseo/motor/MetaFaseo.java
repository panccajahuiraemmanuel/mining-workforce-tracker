package tareofaseo.motor;

/**
 * Meta de ingeniería de un frente civil (Concreto, Encofrado, Acero): metrado, ratio APU y HH objetivo.
 * Tras ejecutar un modo se completa con lo realmente asignado en la BD.
 */
public class MetaFaseo {

    private final double metrado;
    private final String unidad;
    private final double ratioApu;
    private final double hhApuReal;
    private final double hhObjetivoBd;
    private final double hhHistRef;
    private double hhAsignadasBd;
    private int personasAsignadas;
    private double pfApu;
    private double ratioReal;

    public MetaFaseo(double metrado, String unidad, double ratioApu, double hhApuReal, double hhObjetivoBd, double hhHistRef) {
        this.metrado = metrado;
        this.unidad = unidad;
        this.ratioApu = ratioApu;
        this.hhApuReal = hhApuReal;
        this.hhObjetivoBd = hhObjetivoBd;
        this.hhHistRef = hhHistRef;
    }

    /** Registra el resultado real (empaquetar_y_auditar). */
    public void registrarAsignacion(double hhBd, int personas) {
        this.hhAsignadasBd = hhBd;
        this.personasAsignadas = personas;
        this.pfApu = (hhBd > 0 && hhApuReal > 0) ? tareofaseo.util.Numeros.redondear(hhApuReal / hhBd, 2) : 0.0;
        this.ratioReal = metrado > 0 ? tareofaseo.util.Numeros.redondear(hhBd / metrado, 4) : 0.0;
    }

    public double getMetrado() {
        return metrado;
    }

    public String getUnidad() {
        return unidad;
    }

    public double getRatioApu() {
        return ratioApu;
    }

    public double getHhApuReal() {
        return hhApuReal;
    }

    public double getHhObjetivoBd() {
        return hhObjetivoBd;
    }

    public double getHhHistRef() {
        return hhHistRef;
    }

    public double getHhAsignadasBd() {
        return hhAsignadasBd;
    }

    public int getPersonasAsignadas() {
        return personasAsignadas;
    }

    public double getPfApu() {
        return pfApu;
    }

    public double getRatioReal() {
        return ratioReal;
    }
}
