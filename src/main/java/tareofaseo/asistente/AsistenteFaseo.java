package tareofaseo.asistente;

import tareofaseo.analisis.PerfilHistorico;
import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenApu;
import tareofaseo.auditoria.AuditorSemanal;
import tareofaseo.auditoria.CorreccionInduccion;
import tareofaseo.auditoria.DetectorInducciones;
import tareofaseo.ia.MetricasRed;
import tareofaseo.ia.PaqueteRed;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.Mensaje;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.motor.Candidato;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.motor.Traza;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Asistente el sistema: arma el briefing de conclusiones (generar_briefing) y responde consultas en lenguaje
 * simple (responder_consulta): palabras clave o búsqueda de un trabajador por DNI / nombre.
 */
public class AsistenteFaseo {

    /** Respuesta de la consola: mensajes, título y una tabla opcional para mostrar debajo. */
    public record Respuesta(String titulo, List<Mensaje> mensajes, Tabla tabla, String nota) {
        static Respuesta de(String titulo, List<Mensaje> m) {
            return new Respuesta(titulo, m, null, null);
        }
    }

    private final SesionTrabajo sesion;

    public AsistenteFaseo(SesionTrabajo sesion) {
        this.sesion = sesion;
    }

    public static String nivelConfianza(double c) {
        return c >= 80 ? "alta" : c >= Catalogo.UMBRAL_CONFIANZA_REVISION ? "media" : "baja";
    }

    /** Briefing completo de la sesión. */
    public List<Mensaje> briefing() {
        return briefing(sesion.getTareo(), sesion.getApu(), sesion.getResultado());
    }

    public List<Mensaje> briefing(ResultadoTareo tareo, ResumenApu apu, ResultadoFaseo res) {
        List<Mensaje> m = new ArrayList<>();
        if (tareo != null) {
            briefingTareo(m, tareo);
        }
        if (apu != null) {
            List<String> faltan = Catalogo.FASEOS_CIVILES.stream().filter(f -> !apu.tieneFaseo(f) || apu.faseo(f).nPartidas() == 0).toList();
            if (!faltan.isEmpty()) {
                m.add(Mensaje.alerta("El APU no trae partidas para " + faltan.stream().map(Texto::corto).collect(Collectors.joining(", ")) + ".",
                        "Uso ratios por defecto; los objetivos de HH de esos frentes son estimados."));
            } else {
                ResumenApu.Sinapsis s = apu.getSinapsis();
                m.add(Mensaje.ok("APU calibrado: " + s.totalPartidas() + " partidas · " + Texto.miles(s.totalHhPpto()) + " HH presupuestadas.",
                        "Concreto " + Texto.fijo(s.ratioConcretoEst(), 3) + " HH/m³ · Encofrado " + Texto.fijo(s.ratioEncofrado(), 3)
                                + " HH/m² · Acero " + Texto.fijo(s.ratioAcero(), 4) + " HH/kg"));
            }
        }
        if (res != null) {
            briefingResultado(m, res);
        }
        return m;
    }

    private void briefingTareo(List<Mensaje> m, ResultadoTareo t) {
        m.add(Mensaje.info("Leí <b>" + Texto.miles(t.getTotalFilas()) + "</b> filas en <b>" + t.getTotalCortes() + "</b> cortes. Trabajo sobre el corte <b>"
                + t.getUltimoCorteTexto() + "</b> (" + t.getRangoFechasUltimo() + ").", "Corte anterior de referencia: " + t.getCorteAnteriorTexto() + "."));
        int nAm = t.getNBloqueAmarillo();
        if (nAm > 0) {
            int nPers = t.getHistorialPersonas().tamanio();
            String txt = "Bloque amarillo/vacío: <b>" + Texto.miles(nAm) + "</b> filas (" + Texto.miles(t.getHhBloqueAmarillo()) + " HH) de <b>" + nPers
                    + "</b> trabajadores · <b>" + t.getNVacias() + "</b> aún sin faseo.";
            String det = t.getNVacias() + " vacías · " + t.getNAmarillasColor() + " pintadas de amarillo · " + t.getRangoFechasAmarillas();
            m.add(t.getNVacias() == 0 ? Mensaje.info(txt, det) : Mensaje.alerta(txt, det));
        } else {
            m.add(Mensaje.ok("No encontré celdas vacías ni amarillas en el último corte.", "Si quieres regenerar la semana, usa en «Red neuronal» el alcance «Re-fasear toda la semana»."));
        }
        long sinHist = t.getHistorialPersonas().getFilas().stream()
                .filter(f -> String.valueOf(f.get("Historial Real en BD")).startsWith("Sin")).count();
        if (sinHist > 0) {
            m.add(Mensaje.alerta("<b>" + sinHist + "</b> trabajadores no tienen historial previo válido.",
                    "Para ellos decido por oficio y brecha APU, y les bajo la confianza para que los revises."));
        }
        List<CorreccionInduccion> fi = sesion.getFalsasInduccion();
        int nIndOk = sesion.getCorrecciones().size();
        if (!fi.isEmpty()) {
            long nBaja = fi.stream().filter(x -> x.confianza() < Catalogo.UMBRAL_CONFIANZA_REVISION).count();
            m.add(Mensaje.critico("Hay <b>" + fi.size() + "</b> filas en turno de mina faseadas como Inducción (116): "
                            + Texto.miles(fi.stream().mapToDouble(CorreccionInduccion::hh).sum()) + " HH mal imputadas.",
                    "Ya tengo una propuesta para cada una en la pestaña «Inducción en mina»"
                            + (nBaja > 0 ? "; " + nBaja + " sin historial suficiente, revísalas." : ", todas respaldadas por su semana o su historial.")));
        } else if (nIndOk > 0) {
            m.add(Mensaje.ok("Apliqué <b>" + nIndOk + "</b> correcciones de falsa inducción en mina.", "Se exportan pintadas de amarillo junto con el resto del faseo."));
        }
        List<FilaResumen> rx = sesion.getResumenExcel();
        if (rx != null && !rx.isEmpty()) {
            Set<LocalDate> cs = rx.stream().map(FilaResumen::corte).collect(Collectors.toCollection(TreeSet::new));
            m.add(Mensaje.info("Tu hoja Resumen trae los cortes <b>" + cs.stream().map(Fechas::corta).collect(Collectors.joining(", ")) + "</b>.",
                    "En «Análisis de cortes» verifico cada periodo de 7 días y si la tabla dinámica cuadra con la BD."));
        }
        PaqueteRed pk = sesion.getRedVigente();
        if (pk != null && pk.getMetricas().tieneValidacion()) {
            MetricasRed mt = pk.getMetricas();
            String txt = "Red neuronal entrenada para el corte " + Fechas.corta(pk.getCorte()) + ": acierta " + Texto.fijo(mt.getAccConContexto() * 100, 0)
                    + "% con la semana conocida y " + Texto.fijo(mt.getAccSinContexto() * 100, 0) + "% sin verla (regla simple: "
                    + Texto.fijo(mt.getAccBaseline() * 100, 0) + "%).";
            m.add(mt.getAccSinContexto() >= mt.getAccBaseline() ? Mensaje.ok(txt, "") : Mensaje.alerta(txt, ""));
        }
        AuditorSemanal.Resultado aud = sesion.getAuditoria();
        if (aud != null) {
            aud.cortes().forEach((c, v) -> {
                long nC = v.hallazgos().stream().filter(h -> h.nivel() == Mensaje.Nivel.CRIT).count();
                String txt = "Auditoría del corte " + c + ": salud <b>" + v.salud() + "/100</b> · " + nC + " hallazgos críticos · " + v.propuestas().size() + " propuestas.";
                String det = v.hallazgos().isEmpty() ? "" : Texto.sinHtml(v.hallazgos().get(0).texto());
                m.add(v.salud() >= 85 ? Mensaje.ok(txt, det) : v.salud() >= 60 ? Mensaje.alerta(txt, det) : Mensaje.critico(txt, det));
            });
        } else {
            m.add(Mensaje.info("Aún no audito las semanas contra su historial.",
                    "En «Auditoría semanal» elige los cortes (p. ej. 09/11 y 16/11) y te digo qué está mal: capataz faltante, oficios, saltos, inducciones."));
        }
        int nAn = t.getAnomaliasAmarillas().tamanio() + t.getAnomaliasBlancas().tamanio();
        if (nAn > 0) {
            m.add(Mensaje.critico("Detecté <b>" + nAn + "</b> filas con un faseo que el oficio no permite (p. ej. albañiles en Mov. Tierras).",
                    t.getAnomaliasBlancas().tamanio() + " están en celdas blancas: fasea con la red usando el alcance «Además, corregir anomalías» (política abierta)."));
        }
    }

    private void briefingResultado(List<Mensaje> m, ResultadoFaseo res) {
        m.add(Mensaje.info("Ejecuté <b>" + res.getModo() + "</b>: " + Texto.miles(res.getDecisiones().size()) + " filas decididas.", ""));
        Tabla bal = res.getBalance();
        if (bal != null && !bal.estaVacia()) {
            List<Map<String, Object>> cambios = bal.getFilas().stream().filter(r -> Math.abs(num(r.get("Δ HH"))) > 0).toList();
            if (!cambios.isEmpty()) {
                String txt = cambios.stream().map(r -> Texto.corto(str(r.get("FASEO MO"))) + " " + str(r.get("CATEGORÍA")).toLowerCase() + " "
                        + Texto.conSigno(num(r.get("Δ HH")), 0) + " HH").collect(Collectors.joining(" · "));
                m.add(Mensaje.ok("Equilibré la cuadrilla según las semanas reales (" + res.getNBalance() + " reasignaciones): " + txt + ".",
                        "Así Concreto, Encofrado y Acero mantienen su mezcla habitual de capataz, operarios, oficiales y peones."));
            }
            List<Map<String, Object>> desv = bal.getFilas().stream()
                    .filter(r -> Math.abs(num(r.get("% real (semanas previas)")) - num(r.get("% después"))) > 15).limit(4).toList();
            if (!desv.isEmpty()) {
                m.add(Mensaje.alerta("Algunas categorías siguen lejos de su proporción real: " + desv.stream().map(r -> Texto.corto(str(r.get("FASEO MO"))) + " "
                                + str(r.get("CATEGORÍA")).toLowerCase() + " (" + Texto.fijo(num(r.get("% después")), 0) + "% vs "
                                + Texto.fijo(num(r.get("% real (semanas previas)")), 0) + "%)").collect(Collectors.joining(", ")) + ".",
                        "No había personal de esa categoría entre las filas que se estaban llenando; lo ya cargado no se movió."));
            }
        }
        if (res.getViolacionesQa() > 0) {
            m.add(Mensaje.alerta("La compuerta QA corrigió <b>" + res.getViolacionesQa() + "</b> filas que no respetaban el oficio.", ""));
        }
        Tabla cob = res.getCobertura();
        if (cob != null) {
            for (Map<String, Object> r : cob.getFilas()) {
                String f = str(r.get("FASEO MO"));
                if (!Catalogo.FASEOS_CIVILES.contains(f)) {
                    continue;
                }
                String e = str(r.get("Estado"));
                double c = num(r.get("Cobertura %"));
                double b = num(r.get("Brecha HH"));
                if ("Déficit".equals(e)) {
                    m.add(Mensaje.alerta("<b>" + Texto.corto(f) + "</b> queda en " + Texto.fijo(c, 0) + "% de su objetivo (faltan " + Texto.miles(Math.abs(b)) + " HH).",
                            "No había más personal compatible disponible, o su historial pesaba más hacia otro frente."));
                } else if ("Exceso".equals(e)) {
                    m.add(Mensaje.alerta("<b>" + Texto.corto(f) + "</b> supera su objetivo: " + Texto.fijo(c, 0) + "% (+" + Texto.miles(b) + " HH).",
                            "Revisa el metrado ingresado: puede que el avance real sea mayor al declarado."));
                } else if ("En rango".equals(e)) {
                    m.add(Mensaje.ok("<b>" + Texto.corto(f) + "</b> en rango: " + Texto.fijo(c, 0) + "% del objetivo.", ""));
                }
            }
        }
        Tabla raz = res.getRazonamiento();
        if (raz != null && !raz.estaVacia()) {
            List<Map<String, Object>> rev = raz.getFilas().stream().filter(r -> "Revisar".equals(r.get("Estado"))).toList();
            double prom = raz.getFilas().stream().mapToDouble(r -> num(r.get("Confianza"))).average().orElse(0);
            if (!rev.isEmpty()) {
                String nombres = rev.stream().limit(4).map(r -> str(r.get("APELLIDOS Y NOMBRES"))).collect(Collectors.joining(", "));
                m.add(Mensaje.alerta("Confianza media " + Texto.fijo(prom, 0) + "/100. <b>" + rev.size() + "</b> decisiones conviene revisarlas a mano.",
                        "Las más dudosas: " + nombres + (rev.size() > 4 ? "…" : "") + ". Pregúntame por cualquiera en la consola."));
            } else {
                m.add(Mensaje.ok("Confianza media " + Texto.fijo(prom, 0) + "/100 y ninguna decisión por debajo de "
                        + Texto.fijo(Catalogo.UMBRAL_CONFIANZA_REVISION, 0) + ".", ""));
            }
        }
        Tabla cal = sesion.getCalendario().tabla();
        if (!cal.estaVacia() && cal.getColumnas().contains("SALTOS")) {
            long n = cal.getFilas().stream().filter(r -> num(r.get("SALTOS")) > 0).count();
            if (n > 0) {
                m.add(Mensaje.alerta("<b>" + n + "</b> trabajadores tienen más de un faseo en la semana.",
                        "Vienen de días blancos originales con faseos distintos; yo seguí su último día válido. Usa en la red el alcance «Re-fasear toda la semana» si quieres una semana sin saltos para todos."));
            } else {
                m.add(Mensaje.ok("Ningún trabajador procesado cambia de faseo durante la semana.", ""));
            }
        }
        int nPost = res.getAnomaliasPost() == null ? 0 : res.getAnomaliasPost().tamanio();
        if (nPost > 0) {
            m.add(Mensaje.critico("Quedan <b>" + nPost + "</b> filas inválidas en celdas blancas que no toqué.",
                    "Vuelve a fasear con la red usando el alcance «Además, corregir anomalías»."));
        }
        Tabla cc = res.getComparativaCortes();
        if (cc != null && !cc.estaVacia() && cc.getColumnas().contains("Δ HH")) {
            Map<String, Object> max = null;
            for (Map<String, Object> r : cc.getFilas()) {
                if (max == null || Math.abs(num(r.get("Δ HH"))) > Math.abs(num(max.get("Δ HH")))) {
                    max = r;
                }
            }
            if (max != null && Math.abs(num(max.get("Δ HH"))) > 0) {
                m.add(Mensaje.info("El mayor cambio contra el corte anterior es <b>" + Texto.corto(str(max.get("FASEO MO"))) + "</b>: "
                        + Texto.conSigno(num(max.get("Δ HH")), 0) + " HH (" + Texto.conSigno(num(max.get("% Var")), 0) + "%).", ""));
            }
        }
    }

    // ------------------------------------------------------------------ consola

    /** responder_consulta: entiende palabras clave o busca a un trabajador por DNI / nombre. */
    public Respuesta responder(String q) {
        String qn = Texto.normalizar(q);
        ResultadoTareo t = sesion.getTareo();
        ResultadoFaseo res = sesion.getResultado();
        if (qn.isEmpty() || t == null) {
            return null;
        }
        if (contiene(qn, "AUDIT", "CAPATAZ", "COMPOSIC", "CUADRILLA", "SEMANA")) {
            AuditorSemanal.ResultadoCorte rc = new AuditorSemanal().auditarCorte(sesion.getBd(), t.getUltimoCorte(), t, sesion.getApu(),
                    sesion.jornadaPorDefecto(), null);
            return new Respuesta("Auditoría rápida del corte " + t.getUltimoCorteTexto() + " · salud " + rc.salud() + "/100", rc.hallazgos(),
                    rc.matriz().vista(), rc.propuestas().isEmpty() ? null
                    : "Tengo " + rc.propuestas().size() + " propuestas para este corte; revísalas y aplícalas desde la pestaña «Auditoría semanal».");
        }
        if (qn.contains("INDUC") || qn.contains("MINA")) {
            List<CorreccionInduccion> fi = sesion.getFalsasInduccion();
            Mensaje msg = fi.isEmpty() ? Mensaje.ok("No quedan falsas inducciones pendientes.", "Las correcciones se aplican desde la pestaña «Inducción en mina».")
                    : Mensaje.critico("<b>" + fi.size() + "</b> falsas inducciones pendientes en turno de mina.", "Las correcciones se aplican desde la pestaña «Inducción en mina».");
            return new Respuesta("Respuesta", List.of(msg), fi.isEmpty() ? null : DetectorInducciones.comoTabla(fi), null);
        }
        if (contiene(qn, "ANOMAL", "ERROR", "TIERRA")) {
            Tabla e = anomalias(t);
            String txt = "Encontré <b>" + e.tamanio() + "</b> filas con faseo no permitido por el oficio.";
            return new Respuesta("Respuesta", List.of(e.estaVacia() ? Mensaje.ok(txt, "") : Mensaje.critico(txt, "")), e.estaVacia() ? null : e, null);
        }
        if (res != null && contiene(qn, "COBERTURA", "APU", "BRECHA", "META")) {
            return new Respuesta("Respuesta", List.of(Mensaje.info("Así quedan los frentes contra su meta:",
                    "APU para el bloque civil; mediana de los últimos 4 cortes para el resto.")), res.getCobertura(), null);
        }
        if (res != null && contiene(qn, "REVIS", "DUDA", "CONFIANZA", "BAJA")) {
            Tabla rev = res.getRazonamiento().filtrar(r -> "Revisar".equals(r.get("Estado")));
            String txt = "<b>" + rev.tamanio() + "</b> decisiones con confianza menor a " + Texto.fijo(Catalogo.UMBRAL_CONFIANZA_REVISION, 0) + ".";
            return new Respuesta("Respuesta", List.of(rev.estaVacia() ? Mensaje.ok(txt, "") : Mensaje.alerta(txt, "")), rev.estaVacia() ? null : rev, null);
        }
        if (contiene(qn, "RESUMEN", "ESTADO", "BRIEF", "COMO VAMOS")) {
            return Respuesta.de("Respuesta", briefing());
        }
        return buscarPersona(q, qn, t, res);
    }

    /** Anomalías amarillas y blancas juntas, con la columna Celda. */
    public static Tabla anomalias(ResultadoTareo t) {
        Tabla e = new Tabla();
        for (Map<String, Object> f : t.getAnomaliasAmarillas().getFilas()) {
            Map<String, Object> x = new LinkedHashMap<>(f);
            x.put("Celda", "Amarilla");
            e.agregar(x);
        }
        for (Map<String, Object> f : t.getAnomaliasBlancas().getFilas()) {
            Map<String, Object> x = new LinkedHashMap<>(f);
            x.put("Celda", "Blanca");
            e.agregar(x);
        }
        return e;
    }

    private Respuesta buscarPersona(String q, String qn, ResultadoTareo t, ResultadoFaseo res) {
        BaseDatosTareo src = res != null ? res.getCompletado() : sesion.getBd();
        List<RegistroTareo> d = src.delCorte(t.getUltimoCorte());
        String digitos = q.replaceAll("\\D", "");
        List<RegistroTareo> hit;
        if (digitos.length() >= 5) {
            String k = Texto.normalizarDni(digitos);
            hit = d.stream().filter(r -> String.valueOf(r.getDniKey()).contains(k)).toList();
        } else {
            List<String> tokens = List.of(qn.split("\\s+")).stream().filter(x -> x.length() >= 3).toList();
            hit = tokens.isEmpty() ? List.of() : d.stream().filter(r -> {
                String n = Texto.normalizar(r.getNombre());
                return tokens.stream().allMatch(n::contains);
            }).toList();
        }
        Set<String> dnis = hit.stream().map(RegistroTareo::getDniKey).collect(Collectors.toCollection(LinkedHashSet::new));
        if (dnis.isEmpty()) {
            return Respuesta.de("Respuesta", List.of(Mensaje.alerta("No encontré a nadie con ese DNI o nombre en el último corte.",
                    "También entiendo: «auditoría», «capataz», «anomalías», «inducción», «cobertura», «revisar», «resumen».")));
        }
        if (dnis.size() > 1) {
            Tabla tb = new Tabla();
            Set<String> vistos = new LinkedHashSet<>();
            for (RegistroTareo r : hit) {
                if (vistos.add(r.getDniKey())) {
                    tb.agregar(new LinkedHashMap<>(Map.of("DNI", Objects.toString(r.getDni(), ""), "APELLIDOS Y NOMBRES", Objects.toString(r.getNombre(), ""),
                            "PUESTO", Objects.toString(r.getPuesto(), ""), "RECURSO PPTO", Objects.toString(r.getRecursoPpto(), ""))));
                }
            }
            return new Respuesta("Respuesta", List.of(Mensaje.info("Hay <b>" + dnis.size() + "</b> coincidencias; afina con el DNI o un apellido más.", "")),
                    tb.seleccionar(List.of("DNI", "APELLIDOS Y NOMBRES", "PUESTO", "RECURSO PPTO")), null);
        }
        String dk = dnis.iterator().next();
        List<RegistroTareo> g = new ArrayList<>(hit);
        g.sort(tareofaseo.analisis.AnalizadorTareo.POR_FECHA);
        RegistroTareo r0 = g.get(0);
        ReglaOficio reg = ClasificadorOficios.getInstancia().clasificar(r0.getPuesto(), r0.getArea(), r0.categoria(), t.getHistorico());
        PerfilHistorico perf = t.getPerfiles().get(dk);
        Traza tz = res != null ? res.getTrazas().get(dk) : null;
        String semana = g.stream().map(x -> Fechas.diaMes(x.getFecha()) + " " + Texto.corto(x.getFaseo())).collect(Collectors.joining(" · "));
        List<Mensaje> msgs = new ArrayList<>();
        msgs.add(Mensaje.info("<b>" + Texto.html(r0.getNombre()) + "</b> · DNI " + r0.getDni() + " · " + Texto.html(r0.getPuesto()) + " (" + r0.getRecursoPpto() + ")",
                "Familia de oficio: " + reg.getFamilia() + " · Mov. Tierras: " + (reg.isBloqueaMovTierras() ? "bloqueado" : "permitido")
                        + " · Permitidos: " + reg.getPermitidos().stream().map(Texto::corto).collect(Collectors.joining(", "))));
        msgs.add(Mensaje.info("Historial en BD: " + (perf == null ? "sin historial previo" : perf.resumenTxt()),
                "Corte anterior: " + Texto.corto(perf == null ? null : perf.corteAntFaseo()) + " · Últimos días: " + (perf == null ? "—" : perf.ultimosDiasTxt())));
        msgs.add(Mensaje.info("Semana actual (" + Texto.miles(g.stream().mapToDouble(RegistroTareo::getHh).sum()) + " HH): " + semana, ""));
        Tabla cand = null;
        String nota = null;
        if (tz != null) {
            String nv = nivelConfianza(tz.getConfianza());
            String txt = "Decidí <b>" + Texto.corto(tz.getFaseo()) + "</b> (confianza " + Texto.fijo(tz.getConfianza(), 0) + ", " + nv + ") · " + Objects.toString(tz.getNivel(), "");
            String det = Texto.html(Objects.toString(tz.getMotivo(), ""));
            msgs.add("alta".equals(nv) ? Mensaje.ok(txt, det) : "media".equals(nv) ? Mensaje.alerta(txt, det) : Mensaje.critico(txt, det));
            if (tz.getCandidatos() != null && !tz.getCandidatos().isEmpty()) {
                cand = new Tabla();
                for (Candidato c : tz.getCandidatos()) {
                    Map<String, Object> f = new LinkedHashMap<>();
                    f.put("Faseo", c.faseo());
                    f.put("Puntaje", c.score());
                    f.put("Historial", c.hist());
                    f.put("Continuidad", c.cont());
                    f.put("Brecha APU", c.need());
                    f.put("Afinidad", c.afin());
                    f.put("HH pendientes", c.deficit() == null ? "sin meta" : c.deficit());
                    cand.agregar(f);
                }
                Map<String, String> nombres = Map.of("hist", "Historial", "cont", "Continuidad", "need", "Brecha APU", "afin", "Afinidad");
                nota = "Cómo comparé las opciones (cada componente va de −1 a 1; el puntaje ya aplica los pesos). Pesos: "
                        + tz.getPesos().entrySet().stream().map(e -> nombres.getOrDefault(e.getKey(), e.getKey()) + " " + Texto.fijo(e.getValue() * 100, 0) + "%")
                        .collect(Collectors.joining(" · ")) + " (si hay poco historial, su peso pasa a Brecha APU y Afinidad).";
            }
        } else if (res != null) {
            msgs.add(Mensaje.info("No modifiqué a este trabajador: sus celdas del corte ya eran válidas.", ""));
        }
        return new Respuesta("Ficha del trabajador", msgs, cand, nota);
    }

    private static boolean contiene(String qn, String... claves) {
        for (String k : claves) {
            if (qn.contains(k)) {
                return true;
            }
        }
        return false;
    }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0.0;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }
}
