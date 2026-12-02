package tareofaseo.excel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.TreeMap;

/** Contenido de una hoja leída: valores por (fila, columna) 1-based y estilo de cada celda. */
public class HojaExcel {

    private final String nombre;
    private final TreeMap<Integer, TreeMap<Integer, Object>> filas = new TreeMap<>();
    private final Map<Long, Integer> estilos = new HashMap<>();
    private final Set<Long> formulas = new HashSet<>();
    private final EstilosLibro estilosLibro;
    private int maxColumna;

    public HojaExcel(String nombre, EstilosLibro estilosLibro) {
        this.nombre = nombre;
        this.estilosLibro = estilosLibro;
    }

    void poner(int fila, int col, Object valor, int estilo) {
        if (valor != null) {
            filas.computeIfAbsent(fila, k -> new TreeMap<>()).put(col, valor);
            maxColumna = Math.max(maxColumna, col);
        }
        if (estilo > 0) {
            estilos.put(clave(fila, col), estilo);
        }
    }

    void marcarFormula(int fila, int col) {
        formulas.add(clave(fila, col));
    }

    /** true si la celda contiene una fórmula (openpyxl la vería como texto que empieza por «=»). */
    public boolean tieneFormula(int fila, int col) {
        return formulas.contains(clave(fila, col));
    }

    private static long clave(int fila, int col) {
        return ((long) fila << 20) | col;
    }

    public String getNombre() {
        return nombre;
    }

    public Object valor(int fila, int col) {
        TreeMap<Integer, Object> f = filas.get(fila);
        return f == null ? null : f.get(col);
    }

    public RellenoCelda relleno(int fila, int col) {
        Integer xf = estilos.get(clave(fila, col));
        return xf == null ? null : estilosLibro.relleno(xf);
    }

    public int getMaxFila() {
        return filas.isEmpty() ? 0 : filas.lastKey();
    }

    public int getMaxColumna() {
        return maxColumna;
    }

    public boolean filaVacia(int fila) {
        return !filas.containsKey(fila);
    }

    /** Grilla densa desde la fila 1 (como pd.read_excel(header=None)). Índices 0-based. */
    public Object[][] comoGrilla() {
        int nf = getMaxFila();
        int nc = maxColumna;
        Object[][] g = new Object[nf][nc];
        for (Map.Entry<Integer, TreeMap<Integer, Object>> f : filas.entrySet()) {
            for (Map.Entry<Integer, Object> c : f.getValue().entrySet()) {
                g[f.getKey() - 1][c.getKey() - 1] = c.getValue();
            }
        }
        return g;
    }
}
