package tareofaseo.analisis;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Tabla dinámica oficial corte × faseo × recurso calculada desde la BD (generar_resumen_oficial). */
public final class ResumenOficial {

    private record Clave(LocalDate corte, int idFaseo, String faseo, int idRecurso, String recurso) {
    }

    private static final Comparator<Clave> ORDEN = Comparator.comparing(Clave::corte).thenComparingInt(Clave::idFaseo)
            .thenComparing(Clave::faseo).thenComparingInt(Clave::idRecurso).thenComparing(Clave::recurso);

    private ResumenOficial() {
    }

    public static List<FilaResumen> generar(BaseDatosTareo bd) {
        return generar(bd.getRegistros());
    }

    /** Agrupa ignorando filas sin corte, sin faseo o sin recurso (como groupby de pandas con NaN). */
    public static List<FilaResumen> generar(Collection<RegistroTareo> registros) {
        TreeMap<Clave, double[]> g = new TreeMap<>(ORDEN);
        for (RegistroTareo r : registros) {
            if (r.getCorte() == null || r.getFaseo() == null || r.getRecursoPpto() == null) {
                continue;
            }
            double[] acc = g.computeIfAbsent(new Clave(r.getCorte(), r.getIdFaseo(), r.getFaseo(), r.getIdRecurso(), r.getRecursoPpto()),
                    k -> new double[3]);
            acc[0] += r.getHh();
            acc[1] += r.getCosto();
            acc[2] += r.isCeldaCompletada() ? 1 : 0;
        }
        List<FilaResumen> out = new ArrayList<>();
        for (Map.Entry<Clave, double[]> e : g.entrySet()) {
            Clave k = e.getKey();
            out.add(new FilaResumen(k.corte(), k.idFaseo(), k.faseo(), k.idRecurso(), k.recurso(), e.getValue()[0], e.getValue()[1],
                    (int) e.getValue()[2]));
        }
        return out;
    }

    /** Tabla con las columnas de la hoja Resumen (sin la columna interna de corte). */
    public static Tabla comoTabla(List<FilaResumen> filas, boolean conCompletados) {
        List<String> cols = new ArrayList<>(List.of("FECHA CORTE", "ID FASEO MO", "FASEO MO", "ID RECURSO", "RECURSO PPTO", "Suma de HH", "Suma de COSTO"));
        if (conCompletados) {
            cols.add("Completados (Amarillos)");
        }
        Tabla t = new Tabla(cols);
        for (FilaResumen f : filas) {
            if (conCompletados) {
                t.agregarValores(Fechas.corta(f.corte()), f.idFaseo(), f.faseo(), f.idRecurso(), f.recurso(), f.hh(), f.costo(), f.completados());
            } else {
                t.agregarValores(Fechas.corta(f.corte()), f.idFaseo(), f.faseo(), f.idRecurso(), f.recurso(), f.hh(), f.costo());
            }
        }
        return t;
    }

    public static List<FilaResumen> delCorte(List<FilaResumen> filas, LocalDate corte) {
        return filas.stream().filter(f -> f.corte().equals(corte)).toList();
    }
}
