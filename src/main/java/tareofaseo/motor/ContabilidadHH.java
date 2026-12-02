package tareofaseo.motor;

import java.util.HashMap;
import java.util.Map;

/**
 * Lleva la cuenta de HH asignadas por (faseo, categoría) y calcula la brecha contra la meta (_crear_contabilidad).
 */
public class ContabilidadHH implements FuenteDeficit {

    private final Map<String, Double> hhActual = new HashMap<>();
    private final Map<String, Map<String, Double>> metas;

    public ContabilidadHH(Map<String, Map<String, Double>> metas) {
        this.metas = metas;
    }

    private static String clave(String f, String c) {
        return f + "\u0001" + c;
    }

    public void sumar(String faseo, String categoria, double hh) {
        hhActual.merge(clave(faseo, categoria), hh, Double::sum);
    }

    @Override
    public Double deficit(String faseo, String categoria) {
        Map<String, Double> m = metas.get(faseo);
        if (m == null) {
            return null;
        }
        return m.getOrDefault(categoria, 0.0) - hhActual.getOrDefault(clave(faseo, categoria), 0.0);
    }
}
