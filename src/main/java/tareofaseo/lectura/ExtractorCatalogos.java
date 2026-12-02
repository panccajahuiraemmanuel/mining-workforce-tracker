package tareofaseo.lectura;

import tareofaseo.excel.LibroExcel;
import tareofaseo.modelo.Catalogo;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Texto;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Recupera catálogos (fecha→corte, faseo→ID, recurso→ID, recurso→tarifa) desde la propia BD y desde
 * hojas auxiliares como «Datos» (extraer_catalogos_desde_datos del Python).
 */
public class ExtractorCatalogos {

    /** Fila mínima de la BD que necesita el extractor. */
    public record FilaBase(String recurso, Object idRecurso, double costo, double hh) {
    }

    /** Resultado de la extracción. */
    public record Catalogos(Map<LocalDate, LocalDate> fechaCorte, Map<String, Integer> idFaseo,
                            Map<String, Integer> idRecurso, Map<String, Double> tarifa) {
    }

    public Catalogos extraer(LibroExcel libro, List<FilaBase> filas) {
        Map<LocalDate, LocalDate> mapaFechaCorte = new HashMap<>();
        Map<String, Integer> mapaIdFaseo = new HashMap<>();
        Catalogo.ID_FASEO.forEach((k, v) -> mapaIdFaseo.put(Texto.normalizar(k), v));
        Map<String, Integer> mapaIdRecurso = new HashMap<>();
        Map<String, Double> mapaTarifa = new HashMap<>();

        Set<String> recursosBd = new HashSet<>();
        Map<String, List<Integer>> idsPorRecurso = new LinkedHashMap<>();
        Map<String, List<Double>> tarifasPorRecurso = new LinkedHashMap<>();
        for (FilaBase f : filas) {
            if (f.recurso() == null) {
                continue;
            }
            String rec = Texto.normalizar(f.recurso());
            recursosBd.add(rec);
            double id = Numeros.aNumero(f.idRecurso());
            if (!Double.isNaN(id) && id > 0) {
                idsPorRecurso.computeIfAbsent(rec, k -> new ArrayList<>()).add((int) id);
            }
            if (f.costo() > 0 && f.hh() > 0) {
                tarifasPorRecurso.computeIfAbsent(rec, k -> new ArrayList<>()).add(f.costo() / f.hh());
            }
        }
        recursosBd.remove("");
        recursosBd.remove("NAN");
        idsPorRecurso.forEach((rec, ids) -> {
            if (!rec.isEmpty()) {
                mapaIdRecurso.put(rec, Agrupador.moda(ids));
            }
        });
        tarifasPorRecurso.forEach((rec, ts) -> {
            double tar = Numeros.mediana(ts);
            if (!rec.isEmpty() && tar >= 0.5 && tar <= 200.0) {
                mapaTarifa.put(rec, Numeros.redondear(tar, 4));
            }
        });

        List<String> hojasCat = new ArrayList<>();
        for (String h : libro.getNombresHojas()) {
            if (List.of("DATOS", "CATALOGO", "PARAMETROS", "MAESTRO", "TABLAS").contains(Texto.normalizar(h))) {
                hojasCat.add(h);
            }
        }
        if (hojasCat.isEmpty()) {
            for (String h : libro.getNombresHojas()) {
                String n = Texto.normalizar(h);
                if (!n.equals("BD") && !n.equals("RESUMEN") && !n.startsWith("RESUMEN_")) {
                    hojasCat.add(h);
                }
            }
        }
        Set<String> faseosConocidos = new HashSet<>(mapaIdFaseo.keySet());
        for (String h : hojasCat) {
            Object[][] g;
            try {
                g = libro.hoja(h).comoGrilla();
            } catch (IOException e) {
                continue;
            }
            if (g.length == 0) {
                continue;
            }
            analizarHoja(g, recursosBd, faseosConocidos, mapaFechaCorte, mapaIdFaseo, mapaIdRecurso, mapaTarifa);
        }
        return new Catalogos(mapaFechaCorte, mapaIdFaseo, mapaIdRecurso, mapaTarifa);
    }

    private void analizarHoja(Object[][] g, Set<String> recursosBd, Set<String> faseosConocidos,
                              Map<LocalDate, LocalDate> mapaFechaCorte, Map<String, Integer> mapaIdFaseo,
                              Map<String, Integer> mapaIdRecurso, Map<String, Double> mapaTarifa) {
        int nf = g.length;
        int nc = g[0].length;
        Map<Integer, LocalDate[]> colFechas = new HashMap<>();
        Map<Integer, double[]> colNums = new HashMap<>();
        String[][] txt = new String[nc][nf];
        for (int ci = 0; ci < nc; ci++) {
            LocalDate[] fechas = new LocalDate[nf];
            double[] nums = new double[nf];
            int nFechas = 0;
            int nNums = 0;
            for (int r = 0; r < nf; r++) {
                Object v = g[r][ci];
                txt[ci][r] = v == null ? null : Texto.normalizar(v);
                fechas[r] = Fechas.parsear(v);
                if (fechas[r] != null) {
                    nFechas++;
                }
                nums[r] = Numeros.parsearSeguro(v);
                if (!Double.isNaN(nums[r])) {
                    nNums++;
                }
            }
            if (nFechas >= 15) {
                colFechas.put(ci, fechas);
            }
            if (nNums >= 3) {
                colNums.put(ci, nums);
            }
        }
        // 1) Pares fecha -> fecha de corte
        for (Map.Entry<Integer, LocalDate[]> e : colFechas.entrySet()) {
            int ci = e.getKey();
            for (int cj : new int[]{ci + 1, ci + 2, ci - 1}) {
                LocalDate[] otra = colFechas.get(cj);
                if (otra == null) {
                    continue;
                }
                List<LocalDate[]> ambos = new ArrayList<>();
                for (int r = 0; r < nf; r++) {
                    if (e.getValue()[r] != null && otra[r] != null) {
                        ambos.add(new LocalDate[]{e.getValue()[r], otra[r]});
                    }
                }
                if (ambos.size() < 15) {
                    continue;
                }
                Set<LocalDate> uf = new HashSet<>();
                Set<LocalDate> uc = new HashSet<>();
                int dentro = 0;
                for (LocalDate[] p : ambos) {
                    uf.add(p[0]);
                    uc.add(p[1]);
                    long d = Fechas.diasEntre(p[0], p[1]);
                    if (d >= 0 && d <= 14) {
                        dentro++;
                    }
                }
                if (uf.size() > uc.size() && dentro / (double) ambos.size() >= 0.85) {
                    for (LocalDate[] p : ambos) {
                        mapaFechaCorte.put(p[0], p[1]);
                    }
                }
            }
        }
        // 2) Nombre de faseo -> ID
        for (int ci = 0; ci < nc; ci++) {
            int n = 0;
            for (String t : txt[ci]) {
                if (t != null && faseosConocidos.contains(t)) {
                    n++;
                }
            }
            if (n < 3) {
                continue;
            }
            for (int cj : new int[]{ci - 1, ci + 1}) {
                double[] ids = colNums.get(cj);
                if (ids == null) {
                    continue;
                }
                int validos = 0;
                for (double v : ids) {
                    if (v >= 100 && v <= 250) {
                        validos++;
                    }
                }
                if (validos < 3) {
                    continue;
                }
                for (int r = 0; r < nf; r++) {
                    if (ids[r] >= 100 && ids[r] <= 250) {
                        String fn = txt[ci][r];
                        if (fn != null && !fn.isEmpty() && !fn.equals("NAN")) {
                            mapaIdFaseo.put(fn, (int) Math.round(ids[r]));
                        }
                    }
                }
            }
        }
        // 3) Recurso -> ID / tarifa
        if (recursosBd.isEmpty()) {
            return;
        }
        for (int ci = 0; ci < nc; ci++) {
            List<Integer> idxRec = new ArrayList<>();
            for (int r = 0; r < nf; r++) {
                if (txt[ci][r] != null && recursosBd.contains(txt[ci][r])) {
                    idxRec.add(r);
                }
            }
            if (idxRec.size() < 3) {
                continue;
            }
            for (int cj = Math.max(0, ci - 3); cj < Math.min(nc, ci + 4); cj++) {
                double[] nums = colNums.get(cj);
                if (cj == ci || nums == null) {
                    continue;
                }
                List<Double> vals = new ArrayList<>();
                for (int r : idxRec) {
                    if (!Double.isNaN(nums[r])) {
                        vals.add(nums[r]);
                    }
                }
                if (vals.isEmpty()) {
                    continue;
                }
                double enRangoId = vals.stream().filter(v -> v >= 1000 && v <= 999999).count() / (double) vals.size();
                double enteros = vals.stream().filter(v -> v % 1 == 0).count() / (double) vals.size();
                double enRangoTar = vals.stream().filter(v -> v >= 1.0 && v <= 150.0).count() / (double) vals.size();
                if (enRangoId >= 0.80 && enteros >= 0.80) {
                    for (int r : idxRec) {
                        if (!Double.isNaN(nums[r]) && nums[r] > 0) {
                            mapaIdRecurso.put(txt[ci][r], (int) Math.round(nums[r]));
                        }
                    }
                } else if (enRangoTar >= 0.80 && new HashSet<>(vals).size() >= 2) {
                    for (int r : idxRec) {
                        if (!Double.isNaN(nums[r]) && nums[r] > 0) {
                            mapaTarifa.put(txt[ci][r], Numeros.redondear(nums[r], 4));
                        }
                    }
                }
            }
        }
    }
}
