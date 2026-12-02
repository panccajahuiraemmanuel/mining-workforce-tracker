package tareofaseo.cortes;

import tareofaseo.analisis.ResumenApu;
import tareofaseo.analisis.ResumenOficial;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.Mensaje;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Sección 7-D: integridad del periodo de un corte, conciliación BD ↔ hoja Resumen y
 * composición de cuadrilla real frente al APU.
 */
public class AnalizadorCortes {

    /** Resultado de analizar_integridad_corte. */
    public record Integridad(List<Mensaje> hallazgos, Tabla problemas, Map<Integer, LocalDate> correccionesCorte) {
    }

    /** Clave de duplicado: misma persona, fecha, HH, faseo y recurso. */
    private record ClaveDuplicado(String dni, LocalDate fecha, double hh, String faseo, String recurso) {
        static ClaveDuplicado de(RegistroTareo r) {
            return new ClaveDuplicado(r.getDniKey(), r.getFecha(), r.getHh(), r.getFaseo(), r.getRecursoPpto());
        }
    }

    /** Clave persona-día. */
    private record PersonaDia(String dni, LocalDate fecha) {
    }

    public Integridad analizarIntegridad(BaseDatosTareo bd, LocalDate corte, double jornada) {
        PeriodoCorte p = PeriodoCorte.de(corte);
        List<LocalDate> cortesAll = bd.cortes();
        List<RegistroTareo> d = bd.delCorte(corte);
        List<Mensaje> hall = new ArrayList<>();
        Tabla probs = new Tabla();
        Map<Integer, LocalDate> fix = new LinkedHashMap<>();
        String ct = Fechas.corta(corte);

        // 1) Fechas fuera del periodo
        List<RegistroTareo> fuera = d.stream().filter(r -> r.getFecha() != null && !p.contiene(r.getFecha())).toList();
        for (RegistroTareo r : fuera) {
            LocalDate sug = PeriodoCorte.cortePara(r.getFecha(), cortesAll);
            fix.put(r.getFilaExcel(), sug);
            agregar(probs, r, bd, "Fecha fuera del periodo", "El corte " + ct + " cubre " + p.texto(), sug);
        }
        if (!fuera.isEmpty()) {
            hall.add(Mensaje.critico("<b>" + fuera.size() + "</b> filas con fecha fuera del periodo " + p.texto() + " ("
                    + Texto.miles(sumaHh(fuera)) + " HH).", "Les propongo el corte correcto según su fecha."));
        }
        // 2) Filas de este periodo cargadas en otro corte
        List<RegistroTareo> ajenas = bd.filtrar(r -> p.contiene(r.getFecha()) && !corte.equals(r.getCorte()));
        for (RegistroTareo r : ajenas) {
            fix.put(r.getFilaExcel(), corte);
            agregar(probs, r, bd, "Fecha de este periodo en otro corte",
                    r.getCorte() != null ? "Está en el corte " + Fechas.corta(r.getCorte()) : "Sin FECHA CORTE", corte);
        }
        if (!ajenas.isEmpty()) {
            hall.add(Mensaje.critico("<b>" + ajenas.size() + "</b> filas con fecha dentro de " + p.texto()
                    + " cargadas en otro corte o sin corte.", ""));
        }
        // 3) Días sin registros
        Set<LocalDate> conDatos = new HashSet<>();
        d.forEach(r -> conDatos.add(r.getFecha()));
        List<String> faltan = p.dias().stream().filter(x -> !conDatos.contains(x)).map(Fechas::diaMes).toList();
        if (!faltan.isEmpty()) {
            hall.add(Mensaje.alerta("Días del periodo sin ningún registro: " + String.join(", ", faltan) + ".", "Puede ser feriado o tareo pendiente."));
        }
        // 4) Duplicados y exceso de HH por persona-día
        if (!d.isEmpty()) {
            Set<ClaveDuplicado> vistos = new HashSet<>();
            List<RegistroTareo> dups = new ArrayList<>();
            for (RegistroTareo r : d) {
                if (!vistos.add(ClaveDuplicado.de(r))) {
                    dups.add(r);
                    agregar(probs, r, bd, "Fila duplicada", "Misma persona, fecha, HH, faseo y recurso que otra fila", null);
                }
            }
            if (!dups.isEmpty()) {
                hall.add(Mensaje.critico("<b>" + dups.size() + "</b> filas duplicadas (" + Texto.miles(sumaHh(dups))
                        + " HH que podrían estar contándose dos veces).", ""));
            }
            Map<PersonaDia, Double> hhDia = hhPorPersonaDia(d);
            Set<PersonaDia> reportados = new HashSet<>();
            for (RegistroTareo r : d) {
                PersonaDia k = new PersonaDia(r.getDniKey(), r.getFecha());
                if (r.getFecha() != null && hhDia.get(k) > 1.3 * jornada + 0.01 && reportados.add(k)) {
                    agregar(probs, r, bd, "HH excesivas en el día", "Suma " + Texto.miles(hhDia.get(k), 1)
                            + " HH ese día (jornada " + Texto.fijo(jornada, 0) + ")", null);
                }
            }
            if (!reportados.isEmpty()) {
                hall.add(Mensaje.alerta("<b>" + reportados.size() + "</b> persona-días con más de " + Texto.fijo(1.3 * jornada, 0) + " HH.",
                        "Revisa doble tareo o horas extra mal cargadas."));
            }
        }
        // 5) Tarifa atípica
        List<RegistroTareo> ok = d.stream().filter(r -> r.getHh() > 0 && r.getCosto() > 0).toList();
        if (!ok.isEmpty()) {
            Map<String, List<Double>> tarifas = new HashMap<>();
            for (RegistroTareo r : bd.getRegistros()) {
                if (r.getHh() > 0 && r.getCosto() > 0) {
                    tarifas.computeIfAbsent(Texto.normalizar(r.getRecursoPpto()), k -> new ArrayList<>()).add(r.getCosto() / r.getHh());
                }
            }
            int nRaro = 0;
            for (RegistroTareo r : ok) {
                double ref = Numeros.mediana(tarifas.getOrDefault(Texto.normalizar(r.getRecursoPpto()), List.of()));
                double tar = r.getCosto() / r.getHh();
                if (ref > 0 && Math.abs(tar / ref - 1) > 0.15) {
                    nRaro++;
                    agregar(probs, r, bd, "Tarifa atípica", Texto.miles(tar, 2) + "/HH vs. " + Texto.miles(ref, 2) + "/HH habitual del recurso", null);
                }
            }
            if (nRaro > 0) {
                hall.add(Mensaje.alerta("<b>" + nRaro + "</b> filas con costo por HH ±15% fuera de lo habitual de su recurso.", ""));
            }
        }
        // 6) ID FASEO inconsistente
        int nMal = 0;
        for (RegistroTareo r : d) {
            Integer esperado = r.getFaseo() == null ? null : Catalogo.ID_FASEO.get(r.getFaseo());
            if (esperado != null && r.getIdFaseo() > 0 && r.getIdFaseo() != esperado) {
                nMal++;
                agregar(probs, r, bd, "ID FASEO inconsistente", "ID " + r.getIdFaseo() + " pero el faseo «" + r.getFaseo() + "» es " + esperado, null);
            }
        }
        if (nMal > 0) {
            hall.add(Mensaje.critico("<b>" + nMal + "</b> filas con ID FASEO que no coincide con el nombre del faseo.", "Distorsiona la tabla dinámica."));
        }
        if (hall.isEmpty()) {
            hall.add(Mensaje.ok("Periodo " + p.texto() + " limpio: fechas, duplicados, tarifas e IDs en orden.", ""));
        }
        return new Integridad(hall, probs, fix);
    }

    private static double sumaHh(List<RegistroTareo> l) {
        return l.stream().mapToDouble(RegistroTareo::getHh).sum();
    }

    private static Map<PersonaDia, Double> hhPorPersonaDia(List<RegistroTareo> d) {
        Map<PersonaDia, Double> m = new HashMap<>();
        for (RegistroTareo r : d) {
            m.merge(new PersonaDia(r.getDniKey(), r.getFecha()), r.getHh(), Double::sum);
        }
        return m;
    }

    private static void agregar(Tabla t, RegistroTareo r, BaseDatosTareo bd, String problema, String detalle, LocalDate sug) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("FILA_EXCEL", r.getFilaExcel());
        f.put("FECHA", r.getFecha() != null ? Fechas.corta(r.getFecha()) : "—");
        f.put("DNI", r.getDni());
        f.put("APELLIDOS Y NOMBRES", r.getNombre());
        f.put("PUESTO", r.getPuesto());
        f.put("ETIQUETA", bd.isTieneEtiqueta() ? r.getEtiqueta() : "—");
        f.put("RECURSO PPTO", r.getRecursoPpto());
        f.put("FASEO MO", r.getFaseo());
        f.put("HH", r.getHh());
        f.put("COSTO", r.getCosto());
        f.put("PROBLEMA", problema);
        f.put("DETALLE", detalle);
        f.put("CORTE SUGERIDO", sug != null ? Fechas.corta(sug) : "");
        t.agregar(f);
    }

    /** Persona-días con más HH de las razonables (útil también para la verificación semanal). */
    static Set<Integer> filasConHhExcesivas(List<RegistroTareo> d, double jornada) {
        Map<PersonaDia, Double> hhDia = hhPorPersonaDia(d);
        Set<Integer> s = new TreeSet<>();
        for (RegistroTareo r : d) {
            if (hhDia.get(new PersonaDia(r.getDniKey(), r.getFecha())) > 1.3 * jornada + 0.01) {
                s.add(r.getFilaExcel());
            }
        }
        return s;
    }

    /** Filas duplicadas (keep="first"). */
    static Set<Integer> filasDuplicadas(List<RegistroTareo> d) {
        Set<ClaveDuplicado> vistos = new HashSet<>();
        Set<Integer> s = new TreeSet<>();
        for (RegistroTareo r : d) {
            if (!vistos.add(ClaveDuplicado.de(r))) {
                s.add(r.getFilaExcel());
            }
        }
        return s;
    }

    /** conciliar_con_resumen: BD recalculada contra la hoja Resumen del Excel para un corte. */
    public Tabla conciliarConResumen(BaseDatosTareo bd, List<FilaResumen> resumenExcel, LocalDate corte) {
        if (resumenExcel == null || resumenExcel.isEmpty()) {
            return Tabla.vacia();
        }
        record Clave(int idFaseo, int idRecurso) implements Comparable<Clave> {
            public int compareTo(Clave o) {
                int c = Integer.compare(idFaseo, o.idFaseo);
                return c != 0 ? c : Integer.compare(idRecurso, o.idRecurso);
            }
        }
        class Acum {
            String faseo;
            String recurso;
            double hhBd;
            double coBd;
            double hhRes;
            double coRes;
        }
        TreeMap<Clave, Acum> m = new TreeMap<>();
        for (FilaResumen f : ResumenOficial.delCorte(ResumenOficial.generar(bd), corte)) {
            Acum a = m.computeIfAbsent(new Clave(f.idFaseo(), f.idRecurso()), k -> new Acum());
            if (a.faseo == null) {
                a.faseo = f.faseo();
                a.recurso = f.recurso();
            }
            a.hhBd += f.hh();
            a.coBd += f.costo();
        }
        for (FilaResumen f : resumenExcel) {
            if (!corte.equals(f.corte())) {
                continue;
            }
            Acum a = m.computeIfAbsent(new Clave(f.idFaseo(), f.idRecurso()), k -> new Acum());
            if (a.faseo == null) {
                a.faseo = f.faseo();
                a.recurso = f.recurso();
            }
            a.hhRes += f.hh();
            a.coRes += f.costo();
        }
        Tabla t = new Tabla();
        m.forEach((k, a) -> {
            double dHh = a.hhBd - a.hhRes;
            double dCo = a.coBd - a.coRes;
            String estado = a.hhRes == 0 && a.hhBd > 0 ? "Solo en BD"
                    : a.hhBd == 0 && a.hhRes > 0 ? "Solo en Resumen"
                    : Math.abs(dHh) > 0.5 || Math.abs(dCo) > 1.0 ? "Diferencia" : "OK";
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("ID FASEO MO", k.idFaseo());
            f.put("ID RECURSO", k.idRecurso());
            f.put("FASEO MO", a.faseo);
            f.put("RECURSO PPTO", a.recurso);
            f.put("HH BD", a.hhBd);
            f.put("COSTO BD", a.coBd);
            f.put("HH Resumen", a.hhRes);
            f.put("COSTO Resumen", a.coRes);
            f.put("Δ HH", dHh);
            f.put("Δ COSTO", dCo);
            f.put("Estado", estado);
            t.agregar(f);
        });
        return t;
    }

    /** comparar_composicion_apu: % de HH por categoría en cada faseo de la semana vs. la cuadrilla del APU. */
    public Tabla compararComposicionApu(BaseDatosTareo bd, LocalDate corte, ResumenApu apu) {
        Tabla t = new Tabla();
        if (apu == null || apu.getFaseos().isEmpty()) {
            return t;
        }
        List<RegistroTareo> d = bd.filtrar(r -> corte.equals(r.getCorte()) && !r.esFaseoVacio() && r.getFaseo() != null);
        Agrupador.agrupar(d, RegistroTareo::getFaseo).forEach((f, g) -> {
            ResumenApu.FaseoApu fa = apu.faseo(f);
            if (fa == null || fa.categorias().isEmpty() || fa.nPartidas() == 0
                    || fa.categorias().values().stream().mapToDouble(ResumenApu.CategoriaApu::pctApu).sum() <= 0) {
                return;
            }
            double tot = sumaHh(g);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("FASEO MO", f);
            row.put("HH semana", tot);
            double desv = 0;
            for (String c : Catalogo.CATEGORIAS) {
                double real = tot > 0 ? g.stream().filter(r -> r.categoriaNormalizada().equals(c)).mapToDouble(RegistroTareo::getHh).sum() / tot * 100 : 0.0;
                double ap = fa.pctApu(c) * 100;
                row.put(c + " real %", Numeros.redondear(real, 1));
                row.put(c + " APU %", Numeros.redondear(ap, 1));
                desv = Math.max(desv, Math.abs(real - ap));
            }
            row.put("Desvío máx. (pts)", Numeros.redondear(desv, 1));
            row.put("Lectura", desv <= 10 ? "En línea con APU" : desv <= 20 ? "Desvío moderado" : "Cuadrilla muy distinta al APU");
            t.agregar(row);
        });
        return t;
    }
}
