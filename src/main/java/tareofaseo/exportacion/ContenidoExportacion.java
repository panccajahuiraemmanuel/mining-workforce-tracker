package tareofaseo.exportacion;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.util.Tabla;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Todo lo que va al Excel exportado (los muchos parámetros opcionales de exportar_excel_completo),
 * armado con métodos encadenables.
 */
public class ContenidoExportacion {

    private final Map<Integer, String> decisiones = new LinkedHashMap<>();
    private final Set<Integer> filasNaranja = new TreeSet<>();
    private final Map<Integer, String> pendientesNaranja = new LinkedHashMap<>();
    private final Map<Integer, LocalDate> cortesFix = new LinkedHashMap<>();
    private final LinkedHashMap<String, Tabla> hojas = new LinkedHashMap<>();
    private final Set<String> hojasConTotal = new TreeSet<>();
    private String corteTag = "";
    private DatosDashboard dashboard;
    private final LinkedHashMap<String, byte[]> imagenesDashboard = new LinkedHashMap<>();

    public ContenidoExportacion decisiones(Map<Integer, String> d) {
        if (d != null) {
            decisiones.putAll(d);
        }
        return this;
    }

    public ContenidoExportacion filasNaranja(Set<Integer> f) {
        if (f != null) {
            filasNaranja.addAll(f);
        }
        return this;
    }

    public ContenidoExportacion pendientesNaranja(Map<Integer, String> p) {
        if (p != null) {
            pendientesNaranja.putAll(p);
        }
        return this;
    }

    public ContenidoExportacion cortesFix(Map<Integer, LocalDate> c) {
        if (c != null) {
            cortesFix.putAll(c);
        }
        return this;
    }

    public ContenidoExportacion corteTag(String tag) {
        this.corteTag = tag == null ? "" : tag;
        return this;
    }

    /** Hoja adicional; el orden de llamada es el orden de las hojas. */
    public ContenidoExportacion hoja(String titulo, Tabla t, boolean conTotal) {
        if (t != null && !t.estaVacia()) {
            hojas.put(titulo, t);
            if (conTotal) {
                hojasConTotal.add(titulo);
            }
        }
        return this;
    }

    /** Agrega las hojas Dashboard, Dashboard_Visual (si hay imágenes) e Historial_Personal. */
    public ContenidoExportacion dashboard(DatosDashboard d, Map<String, byte[]> imagenes) {
        this.dashboard = d;
        if (imagenes != null) {
            imagenesDashboard.putAll(imagenes);
        }
        return this;
    }

    DatosDashboard getDashboard() {
        return dashboard;
    }

    Map<String, byte[]> getImagenesDashboard() {
        return imagenesDashboard;
    }

    Map<Integer, String> getDecisiones() {
        return decisiones;
    }

    Set<Integer> getFilasNaranja() {
        return filasNaranja;
    }

    Map<Integer, String> getPendientesNaranja() {
        return pendientesNaranja;
    }

    Map<Integer, LocalDate> getCortesFix() {
        return cortesFix;
    }

    LinkedHashMap<String, Tabla> getHojas() {
        return hojas;
    }

    boolean conTotal(String titulo) {
        return hojasConTotal.contains(titulo);
    }

    public String getCorteTag() {
        return corteTag;
    }
}
