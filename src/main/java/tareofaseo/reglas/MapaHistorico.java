package tareofaseo.reglas;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * hist_map del Python: para cada (puesto normalizado, categoría normalizada) cuántos registros hay
 * y qué % de ellos fue a cada faseo.
 */
public class MapaHistorico {

    /** Clave puesto + categoría. */
    public record Clave(String puesto, String categoria) {
    }

    /** Valor: total de registros y distribución ordenada de mayor a menor. */
    public record Entrada(int total, Map<String, Double> distribucion) {
    }

    private final Map<Clave, Entrada> datos = new LinkedHashMap<>();

    public static MapaHistorico vacio() {
        return new MapaHistorico();
    }

    public void poner(String puesto, String categoria, Entrada e) {
        datos.put(new Clave(puesto, categoria), e);
    }

    public Entrada obtener(String puestoNorm, String categoriaNorm) {
        return datos.get(new Clave(puestoNorm, categoriaNorm));
    }

    /** Distribución histórica (vacía si no hay). */
    public Map<String, Double> distribucion(String puestoNorm, String categoriaNorm) {
        Entrada e = obtener(puestoNorm, categoriaNorm);
        return e == null ? Map.of() : e.distribucion();
    }

    public Map<Clave, Entrada> comoMapa() {
        return Collections.unmodifiableMap(datos);
    }
}
