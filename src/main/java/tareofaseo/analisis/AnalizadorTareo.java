package tareofaseo.analisis;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Analiza el corte elegido (por defecto el último) usando como historial SOLO los cortes anteriores
 * (analizar_tareo_completo + extraer_perfiles_historicos_dni).
 */
public class AnalizadorTareo {

    public static final Comparator<RegistroTareo> POR_FECHA =
            Comparator.comparing(RegistroTareo::getFecha, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    public ResultadoTareo analizar(BaseDatosTareo bd, LocalDate corteObjetivo) {
        ResultadoTareo t = new ResultadoTareo();
        List<RegistroTareo> todos = bd.getRegistros();
        List<LocalDate> cortes = bd.cortes();
        int pos = corteObjetivo != null && cortes.contains(corteObjetivo) ? cortes.indexOf(corteObjetivo) : cortes.size() - 1;
        LocalDate ult = pos >= 0 ? cortes.get(pos) : null;
        LocalDate ant = pos >= 1 ? cortes.get(pos - 1) : null;

        List<RegistroTareo> dfUlt = new ArrayList<>();
        List<RegistroTareo> bloqueAm = new ArrayList<>();
        List<RegistroTareo> blancasUlt = new ArrayList<>();
        List<RegistroTareo> histPrev = new ArrayList<>();
        int nVacias = 0;
        int nAmColor = 0;
        for (RegistroTareo r : todos) {
            boolean esUlt = ult != null && ult.equals(r.getCorte());
            if (esUlt) {
                dfUlt.add(r);
                boolean vac = r.esFaseoVacio();
                if (vac) {
                    nVacias++;
                }
                if (r.tieneColorAmarillo()) {
                    nAmColor++;
                }
                if (vac || r.tieneColorAmarillo()) {
                    bloqueAm.add(r);
                } else {
                    blancasUlt.add(r);
                }
            }
            if (ult != null && r.getCorte() != null && r.getCorte().isBefore(ult) && !r.esFaseoVacio()) {
                histPrev.add(r);
            }
        }

        MapaHistorico hist = construirMapaHistorico(histPrev);
        Map<String, PerfilHistorico> perfiles = extraerPerfiles(histPrev, hist, ant);

        t.totalFilas = todos.size();
        t.totalCortes = pos + 1;
        t.ultimoCorte = ult;
        t.corteAnterior = ant;
        t.historico = hist;
        t.perfiles = perfiles;
        t.historialPersonas = historialPersonas(bloqueAm, blancasUlt, hist, perfiles, ant);
        construirAnomalias(t, dfUlt, hist);
        t.matrizCargos = matrizCargos(todos, hist);
        t.cortesVista = cortesVista(todos);
        calcularMedianas(t, histPrev, ant);
        t.rangoFechasUltimo = rango(dfUlt);
        t.rangoFechasAmarillas = rango(bloqueAm);
        t.nVacias = nVacias;
        t.nAmarillasColor = nAmColor;
        t.nBloqueAmarillo = bloqueAm.size();
        t.hhBloqueAmarillo = Numeros.redondear(bloqueAm.stream().mapToDouble(RegistroTareo::getHh).sum(), 2);
        List<RegistroTareo> refFilas = bloqueAm.isEmpty() ? dfUlt : bloqueAm;
        t.filaMinAmarilla = refFilas.stream().mapToInt(RegistroTareo::getFilaExcel).min().orElse(2);
        t.filaMaxAmarilla = refFilas.stream().mapToInt(RegistroTareo::getFilaExcel).max().orElse(bd.maxFila());
        t.filaMinUltimo = dfUlt.stream().mapToInt(RegistroTareo::getFilaExcel).min().orElse(2);
        t.filaMaxUltimo = dfUlt.stream().mapToInt(RegistroTareo::getFilaExcel).max().orElse(bd.maxFila());
        t.hhTotalUltimoCorte = Numeros.redondear(dfUlt.stream().mapToDouble(RegistroTareo::getHh).sum(), 2);
        t.costoTotalUltimoCorte = Numeros.redondear(dfUlt.stream().mapToDouble(RegistroTareo::getCosto).sum(), 2);
        return t;
    }

    private static String rango(List<RegistroTareo> filas) {
        LocalDate min = null;
        LocalDate max = null;
        for (RegistroTareo r : filas) {
            if (r.getFecha() != null) {
                min = min == null || r.getFecha().isBefore(min) ? r.getFecha() : min;
                max = max == null || r.getFecha().isAfter(max) ? r.getFecha() : max;
            }
        }
        return min == null ? "—" : Fechas.larga(min) + " al " + Fechas.larga(max);
    }

    /** hist_map: (puesto, categoría) normalizados → total y distribución de faseos. */
    public static MapaHistorico construirMapaHistorico(List<RegistroTareo> histPrev) {
        TreeMap<String, TreeMap<String, TreeMap<String, Integer>>> cnt = new TreeMap<>();
        for (RegistroTareo r : histPrev) {
            cnt.computeIfAbsent(Texto.normalizar(r.getPuesto()), k -> new TreeMap<>())
               .computeIfAbsent(Texto.normalizar(r.getRecursoPpto()), k -> new TreeMap<>())
               .merge(r.faseoTexto(), 1, Integer::sum);
        }
        MapaHistorico hist = new MapaHistorico();
        cnt.forEach((p, porCat) -> porCat.forEach((c, porFaseo) -> {
            int total = porFaseo.values().stream().mapToInt(Integer::intValue).sum();
            List<Map.Entry<String, Integer>> l = new ArrayList<>(porFaseo.entrySet());
            l.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
            Map<String, Double> dist = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : l) {
                dist.put(e.getKey(), Numeros.redondear(e.getValue() / (double) total, 4));
            }
            hist.poner(p, c, new MapaHistorico.Entrada(total, dist));
        }));
        return hist;
    }

    /** extraer_perfiles_historicos_dni: los últimos 4 cortes cerrados pesan 2.5x. */
    private Map<String, PerfilHistorico> extraerPerfiles(List<RegistroTareo> histPrev, MapaHistorico hist, LocalDate ant) {
        Map<String, PerfilHistorico> perfiles = new HashMap<>();
        if (histPrev.isEmpty()) {
            return perfiles;
        }
        TreeSet<LocalDate> cortesPrev = new TreeSet<>();
        histPrev.forEach(r -> cortesPrev.add(r.getCorte()));
        Set<LocalDate> ult4 = new HashSet<>();
        List<LocalDate> lc = new ArrayList<>(cortesPrev);
        for (int i = Math.max(0, lc.size() - 4); i < lc.size(); i++) {
            ult4.add(lc.get(i));
        }
        for (Map.Entry<String, List<RegistroTareo>> e : Agrupador.agrupar(histPrev, RegistroTareo::getDniKey).entrySet()) {
            List<RegistroTareo> grp = new ArrayList<>(e.getValue());
            grp.sort(POR_FECHA);
            RegistroTareo ultimo = grp.get(grp.size() - 1);
            ReglaOficio reg = clasificador.clasificar(ultimo.getPuesto(), ultimo.getArea(), ultimo.categoria(), hist);
            Set<String> perm = new HashSet<>(reg.getPermitidos());
            List<RegistroTareo> val = grp.stream().filter(r -> perm.contains(r.faseoTexto())).toList();
            if (val.isEmpty()) {
                perfiles.put(e.getKey(), PerfilHistorico.SIN_HISTORIAL_VALIDO);
                continue;
            }
            perfiles.put(e.getKey(), perfil(val, ult4, ant));
        }
        return perfiles;
    }

    private static PerfilHistorico perfil(List<RegistroTareo> val, Set<LocalDate> ult4, LocalDate ant) {
        double wTot = 0;
        TreeMap<String, Double> pesos = new TreeMap<>();
        for (RegistroTareo r : val) {
            double w = ult4.contains(r.getCorte()) ? 2.5 : 1.0;
            wTot += w;
            pesos.merge(r.faseoTexto(), w, Double::sum);
        }
        double wt = wTot == 0 ? 1.0 : wTot;
        Map<String, Double> dist = new LinkedHashMap<>();
        Agrupador.ordenarPorValorDesc(pesos).forEach((k, v) -> dist.put(k, Numeros.redondear(v / wt, 4)));

        String ultF = val.get(val.size() - 1).faseoTexto();
        int racha = 0;
        for (int i = val.size() - 1; i >= 0 && val.get(i).faseoTexto().equals(ultF); i--) {
            racha++;
        }
        String corteAntF = null;
        if (ant != null) {
            List<String> sub = val.stream().filter(r -> ant.equals(r.getCorte())).map(RegistroTareo::faseoTexto).toList();
            if (!sub.isEmpty()) {
                corteAntF = Agrupador.moda(sub);
            }
        }
        LinkedHashMap<String, Integer> vc = Agrupador.contar(val.stream().map(RegistroTareo::faseoTexto).toList());
        int tot = val.size();
        List<String> partes = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, Integer> e : vc.entrySet()) {
            if (i++ >= 3) {
                break;
            }
            partes.add(e.getKey().replace("MO. ", "") + " (" + Texto.fijo(e.getValue() * 100.0 / tot, 0) + "%)");
        }
        String resumen = tot + "d: " + String.join(", ", partes);
        List<String> dias = new ArrayList<>();
        for (RegistroTareo r : val.subList(Math.max(0, val.size() - 5), val.size())) {
            dias.add(Fechas.diaMes(r.getFecha()) + " " + r.faseoTexto().replace("MO. ", ""));
        }
        return new PerfilHistorico(tot, ultF, corteAntF, racha, dist, resumen, String.join(" · ", dias));
    }

    private Tabla historialPersonas(List<RegistroTareo> bloqueAm, List<RegistroTareo> blancasUlt, MapaHistorico hist,
                                    Map<String, PerfilHistorico> perfiles, LocalDate ant) {
        Map<String, String> blancosPorDni = new HashMap<>();
        List<RegistroTareo> bl = new ArrayList<>(blancasUlt);
        bl.sort(POR_FECHA);
        Agrupador.agrupar(bl, RegistroTareo::getDniKey).forEach((dk, g) ->
                blancosPorDni.put(dk, String.join(", ", new TreeSet<>(g.stream().map(RegistroTareo::faseoTexto).toList()))));
        List<Map<String, Object>> filas = new ArrayList<>();
        List<RegistroTareo> am = new ArrayList<>(bloqueAm);
        am.sort(POR_FECHA);
        String colAnt = "Corte Ant. (" + (ant == null ? "—" : Fechas.diaMes(ant)) + ")";
        Agrupador.agrupar(am, RegistroTareo::getDniKey).forEach((dk, g) -> {
            RegistroTareo r0 = g.get(0);
            ReglaOficio reg = clasificador.clasificar(r0.getPuesto(), r0.getArea(), r0.categoria(), hist);
            PerfilHistorico perf = perfiles.getOrDefault(dk, PerfilHistorico.VACIO);
            TreeSet<String> act = new TreeSet<>();
            for (RegistroTareo r : g) {
                if (r.getFaseo() != null && !List.of("", "0", "nan").contains(r.getFaseo().trim())) {
                    act.add(r.getFaseo());
                }
            }
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("DNI", r0.getDni());
            f.put("APELLIDOS Y NOMBRES", r0.getNombre());
            f.put("PUESTO", r0.getPuesto());
            f.put("AREA", r0.getArea());
            f.put("RECURSO PPTO", r0.categoria());
            f.put("Familia Oficio", reg.getFamilia());
            f.put("¿Mov. Tierras?", reg.isBloqueaMovTierras() ? "NO (Bloqueado)" : "Permitido");
            f.put("Días Amarillos", g.size());
            f.put("HH", g.stream().mapToDouble(RegistroTareo::getHh).sum());
            f.put("Valor Actual", act.isEmpty() ? "(Vacío)" : String.join(", ", act));
            f.put("Días Blancos (este corte)", blancosPorDni.getOrDefault(dk, "—"));
            f.put(colAnt, perf.corteAntFaseo() == null ? "—" : perf.corteAntFaseo());
            f.put("Historial Real en BD", perf.resumenTxt());
            f.put("Últimos 5 Días Previos", perf.ultimosDiasTxt());
            filas.add(f);
        });
        return Tabla.desdeFilas(filas).ordenar(Tabla.por("Familia Oficio").thenComparing(Tabla.por("APELLIDOS Y NOMBRES")));
    }

    private void construirAnomalias(ResultadoTareo t, List<RegistroTareo> dfUlt, MapaHistorico hist) {
        List<Map<String, Object>> blancas = new ArrayList<>();
        List<Map<String, Object>> amarillas = new ArrayList<>();
        Set<Integer> fb = new LinkedHashSet<>();
        Set<Integer> fa = new LinkedHashSet<>();
        for (RegistroTareo r : dfUlt) {
            if (r.esFaseoVacio()) {
                continue;
            }
            ClasificadorOficios.Validacion v = clasificador.validar(r.getPuesto(), r.getArea(), r.categoria(), r.faseoTexto(), hist);
            if (v.valida()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("FILA_EXCEL", r.getFilaExcel());
            item.put("DNI", r.getDni());
            item.put("APELLIDOS Y NOMBRES", r.getNombre());
            item.put("PUESTO", r.getPuesto());
            item.put("AREA", r.getArea());
            item.put("RECURSO PPTO", r.categoria());
            item.put("FECHA", Fechas.corta(r.getFecha()));
            item.put("HH", r.getHh());
            item.put("FASEO ERRÓNEO", r.faseoTexto());
            item.put("FAMILIA OFICIO", v.regla().getFamilia());
            item.put("SUGERIDO", v.regla().getDefecto());
            if (r.tieneColorAmarillo()) {
                amarillas.add(item);
                fa.add(r.getFilaExcel());
            } else {
                blancas.add(item);
                fb.add(r.getFilaExcel());
            }
        }
        t.anomaliasBlancas = Tabla.desdeFilas(blancas);
        t.anomaliasAmarillas = Tabla.desdeFilas(amarillas);
        t.filasAnomaliasBlancas = fb;
        t.filasAnomaliasAmarillas = fa;
    }

    private Tabla matrizCargos(List<RegistroTareo> todos, MapaHistorico hist) {
        Map<MapaHistorico.Clave, TreeSet<String>> areas = new HashMap<>();
        for (RegistroTareo r : todos) {
            String a = r.getArea() == null ? "" : r.getArea().trim();
            TreeSet<String> s = areas.computeIfAbsent(new MapaHistorico.Clave(Texto.normalizar(r.getPuesto()),
                    Texto.normalizar(r.getRecursoPpto())), k -> new TreeSet<>());
            if (!a.isEmpty() && !a.equals("nan")) {
                s.add(a);
            }
        }
        List<Map.Entry<MapaHistorico.Clave, MapaHistorico.Entrada>> items = new ArrayList<>(hist.comoMapa().entrySet());
        items.sort((a, b) -> Integer.compare(b.getValue().total(), a.getValue().total()));
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Map.Entry<MapaHistorico.Clave, MapaHistorico.Entrada> e : items) {
            String p = e.getKey().puesto();
            String c = e.getKey().categoria();
            String areaRef = String.join(", ", areas.getOrDefault(e.getKey(), new TreeSet<>()));
            ReglaOficio reg = clasificador.clasificar(p, areaRef, c, hist);
            List<String> top = new ArrayList<>();
            int i = 0;
            for (Map.Entry<String, Double> d : e.getValue().distribucion().entrySet()) {
                if (i++ >= 3) {
                    break;
                }
                top.add(d.getKey() + " (" + Texto.fijo(d.getValue() * 100, 0) + "%)");
            }
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("PUESTO", p);
            f.put("AREA", areaRef);
            f.put("RECURSO PPTO", c);
            f.put("Familia Oficio", reg.getFamilia());
            f.put("Registros Hist.", e.getValue().total());
            f.put("Faseos Históricos BD", String.join(", ", top));
            f.put("¿Mov. Tierras?", reg.isBloqueaMovTierras() ? "NO (Bloqueado)" : "Permitido");
            f.put("Faseo Base", reg.getDefecto());
            filas.add(f);
        }
        return Tabla.desdeFilas(filas);
    }

    private static Tabla cortesVista(List<RegistroTareo> todos) {
        TreeMap<LocalDate, List<RegistroTareo>> g = Agrupador.agrupar(todos, RegistroTareo::getCorte);
        Tabla t = new Tabla(List.of("FECHA CORTE", "Filas", "Trabajadores", "Suma de HH", "Suma de COSTO"));
        for (LocalDate c : g.descendingKeySet()) {
            List<RegistroTareo> l = g.get(c);
            t.agregarValores(Fechas.corta(c), l.size(), (int) l.stream().map(RegistroTareo::getDniKey).distinct().count(),
                    l.stream().mapToDouble(RegistroTareo::getHh).sum(), l.stream().mapToDouble(RegistroTareo::getCosto).sum());
        }
        return t;
    }

    private static void calcularMedianas(ResultadoTareo t, List<RegistroTareo> histPrev, LocalDate ant) {
        TreeSet<LocalDate> cs = new TreeSet<>();
        histPrev.forEach(r -> cs.add(r.getCorte()));
        List<LocalDate> lc = new ArrayList<>(cs);
        Set<LocalDate> ult4 = new HashSet<>(lc.subList(Math.max(0, lc.size() - 4), lc.size()));
        List<RegistroTareo> rec = histPrev.stream().filter(r -> ult4.contains(r.getCorte())).toList();

        Map<ResultadoTareo.ClaveFaseoCategoria, Map<LocalDate, Double>> porCat = new LinkedHashMap<>();
        Map<String, Map<LocalDate, Double>> porFaseo = new LinkedHashMap<>();
        Map<String, Double> totF = new LinkedHashMap<>();
        Map<ResultadoTareo.ClaveFaseoCategoria, Double> totFc = new LinkedHashMap<>();
        for (RegistroTareo r : rec) {
            ResultadoTareo.ClaveFaseoCategoria k = new ResultadoTareo.ClaveFaseoCategoria(r.faseoTexto(), r.categoria());
            porCat.computeIfAbsent(k, x -> new HashMap<>()).merge(r.getCorte(), r.getHh(), Double::sum);
            porFaseo.computeIfAbsent(r.faseoTexto(), x -> new HashMap<>()).merge(r.getCorte(), r.getHh(), Double::sum);
            totF.merge(r.faseoTexto(), r.getHh(), Double::sum);
            totFc.merge(k, r.getHh(), Double::sum);
        }
        Map<ResultadoTareo.ClaveFaseoCategoria, Double> medCat = new HashMap<>();
        porCat.forEach((k, v) -> medCat.put(k, Numeros.mediana(v.values())));
        Map<String, Double> medF = new HashMap<>();
        porFaseo.forEach((k, v) -> medF.put(k, Numeros.mediana(v.values())));
        Map<String, Double> hhAnt = new HashMap<>();
        if (ant != null) {
            for (RegistroTareo r : histPrev) {
                if (ant.equals(r.getCorte())) {
                    hhAnt.merge(r.faseoTexto(), r.getHh(), Double::sum);
                }
            }
        }
        Map<String, Map<String, Double>> pct = new HashMap<>();
        totFc.forEach((k, v) -> {
            double tf = totF.getOrDefault(k.faseo(), 0.0);
            pct.computeIfAbsent(k.faseo(), x -> new HashMap<>()).put(k.categoria(), tf > 0 ? Numeros.redondear(v / tf, 4) : 0.0);
        });
        t.medianaHistCat = medCat;
        t.medianaHistFaseo = medF;
        t.hhAntFaseo = hhAnt;
        t.pctHistCat = pct;
    }
}
