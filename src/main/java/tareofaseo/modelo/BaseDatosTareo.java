package tareofaseo.modelo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Predicate;

/** Colección de registros de la hoja BD (equivale al DataFrame df_bd completo). */
public class BaseDatosTareo {

    private final List<RegistroTareo> registros;
    private final Map<Integer, RegistroTareo> porFila = new HashMap<>();
    private final boolean tieneEtiqueta;
    private final String hoja;
    private final List<String> columnasOriginales;

    public BaseDatosTareo(List<RegistroTareo> registros, boolean tieneEtiqueta, String hoja, List<String> columnasOriginales) {
        this.registros = new ArrayList<>(registros);
        this.tieneEtiqueta = tieneEtiqueta;
        this.hoja = hoja;
        this.columnasOriginales = new ArrayList<>(columnasOriginales);
        for (RegistroTareo r : this.registros) {
            porFila.put(r.getFilaExcel(), r);
        }
    }

    /** Copia profunda: los cambios sobre la copia no afectan al original (df.copy()). */
    public BaseDatosTareo copia() {
        List<RegistroTareo> l = new ArrayList<>(registros.size());
        for (RegistroTareo r : registros) {
            l.add(r.copia());
        }
        return new BaseDatosTareo(l, tieneEtiqueta, hoja, columnasOriginales);
    }

    public List<RegistroTareo> getRegistros() {
        return Collections.unmodifiableList(registros);
    }

    public RegistroTareo porFila(int fila) {
        return porFila.get(fila);
    }

    public List<RegistroTareo> filtrar(Predicate<RegistroTareo> condicion) {
        List<RegistroTareo> out = new ArrayList<>();
        for (RegistroTareo r : registros) {
            if (condicion.test(r)) {
                out.add(r);
            }
        }
        return out;
    }

    public List<RegistroTareo> delCorte(LocalDate corte) {
        return filtrar(r -> corte != null && corte.equals(r.getCorte()));
    }

    /** Cortes distintos ordenados de menor a mayor. */
    public List<LocalDate> cortes() {
        TreeSet<LocalDate> s = new TreeSet<>();
        for (RegistroTareo r : registros) {
            if (r.getCorte() != null) {
                s.add(r.getCorte());
            }
        }
        return new ArrayList<>(s);
    }

    public int maxFila() {
        int m = 0;
        for (RegistroTareo r : registros) {
            m = Math.max(m, r.getFilaExcel());
        }
        return m;
    }

    public int tamanio() {
        return registros.size();
    }

    public boolean isTieneEtiqueta() {
        return tieneEtiqueta;
    }

    public String getHoja() {
        return hoja;
    }

    public List<String> getColumnasOriginales() {
        return Collections.unmodifiableList(columnasOriginales);
    }
}
