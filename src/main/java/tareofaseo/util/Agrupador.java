package tareofaseo.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/** Operaciones de agrupación (groupby, value_counts, mode) sobre colecciones de objetos. */
public final class Agrupador {

    private Agrupador() {
    }

    /** groupby con claves ordenadas (como pandas), conservando el orden original dentro de cada grupo. */
    public static <T, K extends Comparable<? super K>> TreeMap<K, List<T>> agrupar(Collection<T> elementos, Function<T, K> clave) {
        TreeMap<K, List<T>> grupos = new TreeMap<>();
        for (T e : elementos) {
            K k = clave.apply(e);
            if (k != null) {
                grupos.computeIfAbsent(k, x -> new ArrayList<>()).add(e);
            }
        }
        return grupos;
    }

    /** groupby sin orden de claves (orden de primera aparición). */
    public static <T, K> LinkedHashMap<K, List<T>> agruparEnOrden(Collection<T> elementos, Function<T, K> clave) {
        LinkedHashMap<K, List<T>> grupos = new LinkedHashMap<>();
        for (T e : elementos) {
            K k = clave.apply(e);
            if (k != null) {
                grupos.computeIfAbsent(k, x -> new ArrayList<>()).add(e);
            }
        }
        return grupos;
    }

    /** value_counts(): conteo descendente; empates en orden de primera aparición. */
    public static <K> LinkedHashMap<K, Integer> contar(Collection<K> valores) {
        LinkedHashMap<K, Integer> conteo = new LinkedHashMap<>();
        for (K v : valores) {
            if (v != null) {
                conteo.merge(v, 1, Integer::sum);
            }
        }
        List<Map.Entry<K, Integer>> lista = new ArrayList<>(conteo.entrySet());
        lista.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        LinkedHashMap<K, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<K, Integer> e : lista) {
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** mode().iloc[0]: el valor más frecuente; en empate, el menor (pandas ordena la moda). */
    public static <K extends Comparable<? super K>> K moda(Collection<K> valores) {
        Map<K, Integer> conteo = new HashMap<>();
        for (K v : valores) {
            if (v != null) {
                conteo.merge(v, 1, Integer::sum);
            }
        }
        K mejor = null;
        int max = -1;
        for (Map.Entry<K, Integer> e : new TreeMap<>(conteo).entrySet()) {
            if (e.getValue() > max) {
                max = e.getValue();
                mejor = e.getKey();
            }
        }
        return mejor;
    }

    /** Comparador por un atributo de texto (nulos al final). */
    public static <T> Comparator<T> porTexto(Function<T, String> atributo) {
        return Comparator.comparing(atributo, Comparator.nullsLast(Comparator.naturalOrder()));
    }

    /** Ordena un mapa por valor descendente (estable respecto al orden de entrada). */
    public static <K> LinkedHashMap<K, Double> ordenarPorValorDesc(Map<K, Double> mapa) {
        List<Map.Entry<K, Double>> lista = new ArrayList<>(mapa.entrySet());
        lista.sort(Comparator.comparing((Map.Entry<K, Double> e) -> e.getValue()).reversed());
        LinkedHashMap<K, Double> out = new LinkedHashMap<>();
        for (Map.Entry<K, Double> e : lista) {
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }
}
