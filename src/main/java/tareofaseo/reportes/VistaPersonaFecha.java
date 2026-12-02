package tareofaseo.reportes;

import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Tabla;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Plantilla común de las matrices «persona × fecha» (historial día a día y calendario semanal).
 * Las subclases definen el texto de cada celda y las columnas de resumen.
 */
public abstract class VistaPersonaFecha {

    /** Resultado: la tabla y la lista de columnas de fecha. */
    public record Resultado(Tabla tabla, List<String> fechas) {
        public static Resultado vacio() {
            return new Resultado(Tabla.vacia(), List.of());
        }
    }

    protected abstract String formatoFecha(LocalDate f);

    protected abstract String celda(RegistroTareo r);

    /** Cómo se juntan varias celdas del mismo día (Python usa " / ".join con o sin orden). */
    protected abstract String unir(List<String> celdas);

    protected abstract void completarInicio(Map<String, Object> fila, String dniKey, List<RegistroTareo> g);

    protected abstract void completarFinal(Map<String, Object> fila, List<RegistroTareo> g);

    protected Resultado construir(List<RegistroTareo> d) {
        if (d.isEmpty()) {
            return Resultado.vacio();
        }
        List<RegistroTareo> orden = new ArrayList<>(d);
        orden.sort(Comparator.comparing(RegistroTareo::getFecha));
        List<String> fechas = orden.stream().map(r -> formatoFecha(r.getFecha())).distinct().toList();
        Tabla t = new Tabla();
        Agrupador.agrupar(orden, RegistroTareo::getDniKey).forEach((dk, g) -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            completarInicio(fila, dk, g);
            Map<String, List<String>> porDia = new LinkedHashMap<>();
            for (RegistroTareo r : g) {
                String c = celda(r);
                if (c != null) {
                    porDia.computeIfAbsent(formatoFecha(r.getFecha()), k -> new ArrayList<>()).add(c);
                }
            }
            for (String f : fechas) {
                List<String> cs = porDia.get(f);
                fila.put(f, cs == null || cs.isEmpty() ? "—" : unir(cs));
            }
            completarFinal(fila, g);
            t.agregar(fila);
        });
        return new Resultado(t.ordenar(Tabla.por("PUESTO").thenComparing(Tabla.por("APELLIDOS Y NOMBRES"))), fechas);
    }

    /** groupby(...).agg("first"): primer valor no nulo del grupo. */
    protected static <T> T primero(List<RegistroTareo> g, Function<RegistroTareo, T> campo) {
        return g.stream().map(campo).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** nunique (sin nulos). */
    protected static long distintos(List<RegistroTareo> g, Function<RegistroTareo, ?> campo) {
        Set<Object> s = new LinkedHashSet<>();
        g.stream().map(campo).filter(Objects::nonNull).forEach(s::add);
        return s.size();
    }

    protected static String unirSinRepetir(List<String> celdas) {
        return String.join(" / ", new LinkedHashSet<>(celdas));
    }
}
