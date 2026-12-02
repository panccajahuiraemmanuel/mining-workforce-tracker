package tareofaseo.auditoria;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Faseo × categoría del corte elegido contra la mediana de sus N semanas previas (matriz_composicion). */
public class MatrizComposicion {

    /** Una celda de la matriz. Los porcentajes y presencias pueden ser NaN cuando no hay base. */
    public record Fila(String faseo, String categoria, double hhActual, double hhFaseoActual, int semanasBase,
                       double presenciaFaseo, double presenciaCat, double hhMedianaCuandoHay, double hhFaseoMediana,
                       double pctCatHistorico, double pctCatActual) {
    }

    private final List<Fila> filas;

    private MatrizComposicion(List<Fila> filas) {
        this.filas = filas;
    }

    public static MatrizComposicion calcular(BaseDatosTareo df, LocalDate corte, int nBase) {
        List<RegistroTareo> d = df.filtrar(r -> r.getCorte() != null && !r.esFaseoVacio());
        TreeSet<LocalDate> cortes = new TreeSet<>();
        d.forEach(r -> cortes.add(r.getCorte()));
        List<LocalDate> prevTodos = new ArrayList<>(cortes.headSet(corte, false));
        List<LocalDate> prev = prevTodos.subList(Math.max(0, prevTodos.size() - nBase), prevTodos.size());

        Map<String, Map<String, Double>> actFc = new HashMap<>();
        Map<String, Double> actF = new HashMap<>();
        Map<String, TreeMap<LocalDate, Map<String, Double>>> hFc = new HashMap<>();
        Map<String, TreeMap<LocalDate, Double>> hTot = new HashMap<>();
        for (RegistroTareo r : d) {
            String f = r.faseoTexto();
            String c = Texto.normalizar(r.getRecursoPpto());
            if (r.getCorte().equals(corte)) {
                actFc.computeIfAbsent(f, k -> new HashMap<>()).merge(c, r.getHh(), Double::sum);
                actF.merge(f, r.getHh(), Double::sum);
            } else if (prev.contains(r.getCorte())) {
                hFc.computeIfAbsent(f, k -> new TreeMap<>()).computeIfAbsent(r.getCorte(), k -> new HashMap<>()).merge(c, r.getHh(), Double::sum);
                hTot.computeIfAbsent(f, k -> new TreeMap<>()).merge(r.getCorte(), r.getHh(), Double::sum);
            }
        }
        TreeSet<String> faseos = new TreeSet<>(actF.keySet());
        faseos.addAll(hTot.keySet());
        List<Fila> out = new ArrayList<>();
        for (String f : faseos) {
            double totAct = actF.getOrDefault(f, 0.0);
            List<LocalDate> cortesF = new ArrayList<>();
            List<Double> tots = new ArrayList<>();
            hTot.getOrDefault(f, new TreeMap<>()).forEach((c, v) -> {
                if (v > 0) {
                    cortesF.add(c);
                    tots.add(v);
                }
            });
            int nb = tots.size();
            double presF = prev.isEmpty() ? Double.NaN : nb / (double) prev.size();
            for (String c : Catalogo.CATEGORIAS) {
                List<Double> serie = new ArrayList<>();
                List<Double> share = new ArrayList<>();
                for (int i = 0; i < nb; i++) {
                    double v = hFc.get(f).get(cortesF.get(i)).getOrDefault(c, 0.0);
                    serie.add(v);
                    share.add(v / tots.get(i));
                }
                List<Double> pos = serie.stream().filter(v -> v > 0).toList();
                double hhAct = actFc.getOrDefault(f, Map.of()).getOrDefault(c, 0.0);
                out.add(new Fila(f, c, Numeros.redondear(hhAct, 1), Numeros.redondear(totAct, 1), nb, presF,
                        nb > 0 ? pos.size() / (double) nb : Double.NaN,
                        pos.isEmpty() ? 0.0 : Numeros.mediana(pos),
                        nb > 0 ? Numeros.mediana(tots) : 0.0,
                        nb > 0 ? Numeros.mediana(share) : Double.NaN,
                        totAct > 0 ? hhAct / totAct : Double.NaN));
            }
        }
        return new MatrizComposicion(out);
    }

    public List<Fila> getFilas() {
        return filas;
    }

    public boolean estaVacia() {
        return filas.isEmpty();
    }

    public Fila buscar(String faseo, String categoria) {
        for (Fila f : filas) {
            if (f.faseo().equals(faseo) && f.categoria().equals(categoria)) {
                return f;
            }
        }
        return null;
    }

    /** vista_composicion: una fila por faseo con «actual (normal · presencia)» por categoría. */
    public Tabla vista() {
        Map<String, Map<String, Object>> porFaseo = new LinkedHashMap<>();
        for (Fila m : filas) {
            if (m.hhFaseoActual() <= 0) {
                continue;
            }
            Map<String, Object> row = porFaseo.computeIfAbsent(m.faseo(), k -> {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("FASEO MO", m.faseo());
                r.put("HH semana", m.hhFaseoActual());
                r.put("HH normal", m.hhFaseoMediana());
                return r;
            });
            String normal = m.hhMedianaCuandoHay() > 0 ? Texto.miles(m.hhMedianaCuandoHay()) : "—";
            String pres = Double.isNaN(m.presenciaCat()) ? "" : " · " + Texto.fijo(m.presenciaCat() * 100, 0) + "%";
            row.put(m.categoria(), Texto.miles(m.hhActual()) + "  (normal " + normal + pres + ")");
        }
        Tabla t = Tabla.desdeFilas(new ArrayList<>(porFaseo.values()));
        return t.ordenar(Tabla.por("HH semana").reversed());
    }

    /** Tabla completa para mostrar o exportar. */
    public Tabla comoTabla() {
        Tabla t = new Tabla(List.of("FASEO MO", "CATEGORIA", "HH Actual", "HH Faseo Actual", "Semanas base", "Presencia faseo",
                "Presencia cat.", "HH Mediana (cuando hay)", "HH Faseo Mediana", "% Cat. Histórico", "% Cat. Actual"));
        for (Fila f : filas) {
            t.agregarValores(f.faseo(), f.categoria(), f.hhActual(), f.hhFaseoActual(), f.semanasBase(), f.presenciaFaseo(),
                    f.presenciaCat(), f.hhMedianaCuandoHay(), f.hhFaseoMediana(), f.pctCatHistorico(), f.pctCatActual());
        }
        return t;
    }
}
