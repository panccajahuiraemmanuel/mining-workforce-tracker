package tareofaseo.cortes;

import tareofaseo.analisis.ResumenOficial;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Comparaciones entre semanas que muestra la interfaz: HH por día, faseo × categoría y pivote entre cortes. */
public final class ComparadorSemanas {

    private ComparadorSemanas() {
    }

    private static double[] hhPorDia(BaseDatosTareo bd, LocalDate corte) {
        PeriodoCorte p = PeriodoCorte.de(corte);
        double[] hh = new double[Catalogo.DIAS_PERIODO];
        for (RegistroTareo r : bd.delCorte(corte)) {
            if (p.contiene(r.getFecha())) {
                hh[(int) Fechas.diasEntre(p.inicio(), r.getFecha())] += r.getHh();
            }
        }
        return hh;
    }

    /** «HH por día del periodo»: una semana y, opcionalmente, otra para comparar. */
    public static Tabla hhPorDia(BaseDatosTareo bd, LocalDate a, LocalDate b) {
        Tabla t = new Tabla();
        List<LocalDate> da = PeriodoCorte.de(a).dias();
        double[] ha = hhPorDia(bd, a);
        double[] hb = b == null ? null : hhPorDia(bd, b);
        List<LocalDate> db = b == null ? null : PeriodoCorte.de(b).dias();
        String ta = Fechas.corta(a);
        String tb = b == null ? null : Fechas.corta(b);
        for (int i = 0; i < da.size(); i++) {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("Día", Catalogo.DIAS_ES.get(da.get(i).getDayOfWeek().getValue() - 1));
            f.put("Fecha " + ta, Fechas.diaMes(da.get(i)));
            f.put("HH " + ta, ha[i]);
            if (hb != null) {
                f.put("Fecha " + tb, Fechas.diaMes(db.get(i)));
                f.put("HH " + tb, hb[i]);
                f.put("Δ HH", ha[i] - hb[i]);
            }
            t.agregar(f);
        }
        return t;
    }

    private record FaseoCat(String faseo, String categoria) {
    }

    private static Map<FaseoCat, Double> faseoCategoria(BaseDatosTareo bd, LocalDate c) {
        Map<FaseoCat, Double> m = new LinkedHashMap<>();
        for (RegistroTareo r : bd.delCorte(c)) {
            if (!r.esFaseoVacio() && r.getFaseo() != null) {
                m.merge(new FaseoCat(r.getFaseo(), r.categoriaNormalizada()), r.getHh(), Double::sum);
            }
        }
        return m;
    }

    /** «Faseo × categoría» de una semana contra otra. */
    public static Tabla faseoPorCategoria(BaseDatosTareo bd, LocalDate a, LocalDate b) {
        Map<FaseoCat, Double> ma = faseoCategoria(bd, a);
        Map<FaseoCat, Double> mb = b == null ? Map.of() : faseoCategoria(bd, b);
        List<FaseoCat> claves = new ArrayList<>(ma.keySet());
        if (b != null) {
            mb.keySet().stream().filter(k -> !ma.containsKey(k)).forEach(claves::add);
        }
        claves.sort(Comparator.comparing((FaseoCat k) -> Catalogo.ID_FASEO.getOrDefault(k.faseo(), 9999)).thenComparing(FaseoCat::categoria));
        String ta = Fechas.corta(a);
        Tabla t = new Tabla();
        for (FaseoCat k : claves) {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("ID", Catalogo.ID_FASEO.get(k.faseo()));
            f.put("FASEO MO", k.faseo());
            f.put("RECURSO", k.categoria());
            double va = ma.getOrDefault(k, 0.0);
            f.put("HH " + ta, va);
            if (b != null) {
                double vb = mb.getOrDefault(k, 0.0);
                f.put("HH " + Fechas.corta(b), vb);
                f.put("Δ HH", va - vb);
                f.put("% Var", vb > 0 ? (va - vb) / vb * 100 : Double.NaN);
            }
            t.agregar(f);
        }
        return t;
    }

    /** «Comparativa entre los cortes seleccionados» (por faseo, o por faseo y recurso). */
    public static Tabla comparativa(BaseDatosTareo bd, List<LocalDate> cortes, boolean porRecurso) {
        List<LocalDate> orden = new ArrayList<>(cortes);
        orden.sort(null);
        Tabla t = new Tabla();
        if (orden.isEmpty()) {
            return t;
        }
        record Clave(int id, String faseo, String recurso) implements Comparable<Clave> {
            public int compareTo(Clave o) {
                int c = Integer.compare(id, o.id);
                c = c != 0 ? c : Texto.aTexto(faseo).compareTo(Texto.aTexto(o.faseo));
                return c != 0 ? c : Texto.aTexto(recurso).compareTo(Texto.aTexto(o.recurso));
            }
        }
        TreeMap<Clave, Map<LocalDate, Double>> pv = new TreeMap<>();
        for (FilaResumen f : ResumenOficial.generar(bd)) {
            if (orden.contains(f.corte())) {
                pv.computeIfAbsent(new Clave(f.idFaseo(), f.faseo(), porRecurso ? f.recurso() : null), k -> new TreeMap<>())
                        .merge(f.corte(), f.hh(), Double::sum);
            }
        }
        LocalDate primero = orden.get(0);
        LocalDate ultimo = orden.get(orden.size() - 1);
        pv.forEach((k, v) -> {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("ID FASEO MO", k.id());
            f.put("FASEO MO", k.faseo());
            if (porRecurso) {
                f.put("RECURSO PPTO", k.recurso());
            }
            for (LocalDate c : orden) {
                f.put(Fechas.corta(c), v.getOrDefault(c, 0.0));
            }
            double p0 = v.getOrDefault(primero, 0.0);
            double d = v.getOrDefault(ultimo, 0.0) - p0;
            f.put("Δ HH (último − primero)", d);
            f.put("% Var", p0 > 0 ? d / p0 * 100 : Double.NaN);
            t.agregar(f);
        });
        return t;
    }
}
