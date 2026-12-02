package tareofaseo.reglas;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Datos normalizados con los que se clasifica un oficio: puesto (p), área (a), categoría (c)
 * y la distribución histórica de faseos de ese puesto+categoría.
 */
public record ContextoOficio(String puesto, String area, String categoria, Map<String, Double> distribucion,
                             List<String> ordenHistorico) {

    /** Construye el contexto y el orden histórico (faseos con ≥3% ordenados por frecuencia). */
    public static ContextoOficio de(String p, String a, String c, Map<String, Double> dist) {
        List<Map.Entry<String, Double>> l = new ArrayList<>(dist.entrySet());
        l.sort((x, y) -> Double.compare(y.getValue(), x.getValue()));
        List<String> orden = new ArrayList<>();
        for (Map.Entry<String, Double> e : l) {
            if (e.getValue() >= 0.03) {
                orden.add(e.getKey());
            }
        }
        return new ContextoOficio(p, a, c, dist, orden);
    }

    public boolean puestoContieneAlguna(String... palabras) {
        for (String k : palabras) {
            if (puesto.contains(k)) {
                return true;
            }
        }
        return false;
    }

    public double historico(String faseo, double porDefecto) {
        return distribucion.getOrDefault(faseo, porDefecto);
    }

    /** dict.fromkeys(a + b): une listas sin duplicados conservando el orden. */
    @SafeVarargs
    public static List<String> unirSinDuplicados(Collection<String>... listas) {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (Collection<String> l : listas) {
            s.addAll(l);
        }
        return new ArrayList<>(s);
    }
}
