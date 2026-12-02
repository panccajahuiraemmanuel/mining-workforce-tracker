package tareofaseo.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Tabla genérica de resultados (reemplazo ligero del DataFrame de pandas para mostrar y exportar).
 * Cada fila es un mapa columna -> valor; el orden de columnas se conserva.
 */
public class Tabla {

    private final List<String> columnas;
    private final List<Map<String, Object>> filas;

    public Tabla() {
        this(new ArrayList<>());
    }

    public Tabla(List<String> columnas) {
        this.columnas = new ArrayList<>(columnas);
        this.filas = new ArrayList<>();
    }

    /** Construye la tabla a partir de filas tipo diccionario; las columnas salen del orden de aparición. */
    public static Tabla desdeFilas(List<? extends Map<String, Object>> filas) {
        Set<String> cols = new LinkedHashSet<>();
        for (Map<String, Object> f : filas) {
            cols.addAll(f.keySet());
        }
        Tabla t = new Tabla(new ArrayList<>(cols));
        for (Map<String, Object> f : filas) {
            t.agregar(f);
        }
        return t;
    }

    public static Tabla vacia() {
        return new Tabla();
    }

    public void agregar(Map<String, Object> fila) {
        for (String k : fila.keySet()) {
            if (!columnas.contains(k)) {
                columnas.add(k);
            }
        }
        filas.add(new LinkedHashMap<>(fila));
    }

    /** Agrega una fila con valores en el orden de las columnas. */
    public void agregarValores(Object... valores) {
        Map<String, Object> f = new LinkedHashMap<>();
        for (int i = 0; i < columnas.size() && i < valores.length; i++) {
            f.put(columnas.get(i), valores[i]);
        }
        filas.add(f);
    }

    public List<String> getColumnas() {
        return Collections.unmodifiableList(columnas);
    }

    public List<Map<String, Object>> getFilas() {
        return filas;
    }

    public int tamanio() {
        return filas.size();
    }

    public boolean estaVacia() {
        return filas.isEmpty();
    }

    public Object valor(int fila, String columna) {
        return filas.get(fila).get(columna);
    }

    public double numero(int fila, String columna) {
        Object v = valor(fila, columna);
        return v instanceof Number n ? n.doubleValue() : Numeros.aNumero(v);
    }

    public double sumar(String columna) {
        double s = 0;
        for (Map<String, Object> f : filas) {
            Object v = f.get(columna);
            if (v instanceof Number n && !Double.isNaN(n.doubleValue())) {
                s += n.doubleValue();
            }
        }
        return s;
    }

    public Tabla filtrar(Predicate<Map<String, Object>> condicion) {
        Tabla t = new Tabla(columnas);
        for (Map<String, Object> f : filas) {
            if (condicion.test(f)) {
                t.filas.add(new LinkedHashMap<>(f));
            }
        }
        return t;
    }

    public Tabla ordenar(Comparator<Map<String, Object>> comparador) {
        Tabla t = new Tabla(columnas);
        List<Map<String, Object>> copia = new ArrayList<>(filas);
        copia.sort(comparador);
        t.filas.addAll(copia);
        return t;
    }

    public Tabla seleccionar(List<String> cols) {
        Tabla t = new Tabla(cols);
        for (Map<String, Object> f : filas) {
            Map<String, Object> n = new LinkedHashMap<>();
            for (String c : cols) {
                n.put(c, f.get(c));
            }
            t.filas.add(n);
        }
        return t;
    }

    public Tabla sinColumnas(String... quitar) {
        List<String> cols = new ArrayList<>(columnas);
        cols.removeAll(List.of(quitar));
        return seleccionar(cols);
    }

    public Tabla concatenar(Tabla otra) {
        Tabla t = new Tabla(columnas);
        for (Map<String, Object> f : filas) {
            t.agregar(f);
        }
        if (otra != null) {
            for (Map<String, Object> f : otra.filas) {
                t.agregar(f);
            }
        }
        return t;
    }

    /** Comparador por columna (números, textos y nulos al final). */
    public static Comparator<Map<String, Object>> por(String columna) {
        return (a, b) -> comparar(a.get(columna), b.get(columna));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static int comparar(Object a, Object b) {
        if (a == null && b == null) {
            return 0;
        }
        if (a == null) {
            return 1;
        }
        if (b == null) {
            return -1;
        }
        if (a instanceof Number x && b instanceof Number y) {
            return Double.compare(x.doubleValue(), y.doubleValue());
        }
        if (a instanceof Comparable ca && a.getClass().equals(b.getClass())) {
            return ca.compareTo(b);
        }
        return a.toString().compareTo(b.toString());
    }
}
