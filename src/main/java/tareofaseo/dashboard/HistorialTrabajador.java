package tareofaseo.dashboard;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Historial de una persona para el dashboard «Personal 360°» y la hoja Historial_Personal:
 * datos del puesto, el faseo de cada día de las últimas semanas y lo que opina la red.
 */
public final class HistorialTrabajador {

    private final String dni;
    private final String nombre;
    private final String puesto;
    private final String categoria;
    private final String area;
    private final Map<LocalDate, String> faseoPorDia;
    private final int diasTotales;
    private final String faseoPrincipal;
    private final double pctPrincipal;
    private final double hhCorte;
    private final double confianza;
    private final String faseoDecidido;
    private final String razonamiento;
    private final Map<String, Double> probabilidadesRed;
    private final Set<String> prohibidos;
    private final double costoCorte;

    HistorialTrabajador(String dni, String nombre, String puesto, String categoria, String area, Map<LocalDate, String> faseoPorDia,
                        int diasTotales, String faseoPrincipal, double pctPrincipal, double hhCorte, double confianza,
                        String faseoDecidido, String razonamiento, Map<String, Double> probabilidadesRed, Set<String> prohibidos,
                        double costoCorte) {
        this.dni = dni;
        this.nombre = nombre;
        this.puesto = puesto;
        this.categoria = categoria;
        this.area = area;
        this.faseoPorDia = Collections.unmodifiableMap(new LinkedHashMap<>(faseoPorDia));
        this.diasTotales = diasTotales;
        this.faseoPrincipal = faseoPrincipal;
        this.pctPrincipal = pctPrincipal;
        this.hhCorte = hhCorte;
        this.confianza = confianza;
        this.faseoDecidido = faseoDecidido;
        this.razonamiento = razonamiento;
        this.probabilidadesRed = Collections.unmodifiableMap(new LinkedHashMap<>(probabilidadesRed));
        this.prohibidos = Set.copyOf(prohibidos);
        this.costoCorte = costoCorte;
    }

    /** Costo de mano de obra del trabajador en el corte. */
    public double getCostoCorte() {
        return costoCorte;
    }

    /** Días trabajados dentro de la ventana del historial. */
    public int diasEnVentana() {
        return (int) faseoPorDia.values().stream().filter(java.util.Objects::nonNull).count();
    }

    /** Saltos: cuántas veces cambió de faseo de un día trabajado al siguiente (más saltos = revisar). */
    public int saltos() {
        int n = 0;
        String anterior = null;
        for (String f : faseoPorDia.values()) {
            if (f == null || "(sin faseo)".equals(f)) {
                continue;
            }
            if (anterior != null && !anterior.equals(f)) {
                n++;
            }
            anterior = f;
        }
        return n;
    }

    public String getDni() {
        return dni;
    }

    public String getNombre() {
        return nombre;
    }

    public String getPuesto() {
        return puesto;
    }

    public String getCategoria() {
        return categoria;
    }

    public String getArea() {
        return area;
    }

    /** Faseo de cada día (null = no trabajó), en orden de fecha. */
    public Map<LocalDate, String> getFaseoPorDia() {
        return faseoPorDia;
    }

    public int getDiasTotales() {
        return diasTotales;
    }

    public String getFaseoPrincipal() {
        return faseoPrincipal;
    }

    public double getPctPrincipal() {
        return pctPrincipal;
    }

    public double getHhCorte() {
        return hhCorte;
    }

    /** Confianza de la decisión del faseo en el corte (NaN si aún no se faseó). */
    public double getConfianza() {
        return confianza;
    }

    public String getFaseoDecidido() {
        return faseoDecidido;
    }

    public String getRazonamiento() {
        return razonamiento;
    }

    /** Probabilidad media que la red da a cada faseo permitido para esta persona en el corte. */
    public Map<String, Double> getProbabilidadesRed() {
        return probabilidadesRed;
    }

    /** Faseos que su oficio no permite. */
    public Set<String> getProhibidos() {
        return prohibidos;
    }

    /** Iniciales para el avatar (p. ej. «QV»). */
    public String iniciales() {
        String[] p = nombre.trim().split("\\s+");
        if (p.length == 0 || p[0].isEmpty()) {
            return "?";
        }
        return (p[0].substring(0, 1) + (p.length > 1 ? p[1].substring(0, 1) : "")).toUpperCase();
    }

    /** Coincide con un texto de búsqueda (DNI o parte del nombre). */
    public boolean coincide(String q) {
        String t = q == null ? "" : q.trim().toUpperCase();
        return t.isEmpty() || dni.contains(t) || nombre.toUpperCase().contains(t);
    }
}
