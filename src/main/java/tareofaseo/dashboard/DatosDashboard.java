package tareofaseo.dashboard;

import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.cortes.PeriodoCorte;
import tareofaseo.ia.MetricasRed;
import tareofaseo.ia.PaqueteRed;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.Mensaje;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.motor.MetaFaseo;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Modelo único del dashboard: reúne una sola vez todos los indicadores del corte de trabajo
 * (números grandes, gráficos, frentes contra el APU, historial del personal y la red neuronal).
 *
 * <p>Las vistas de la aplicación y las hojas del Excel leen de este mismo objeto, así lo que se ve
 * en pantalla y lo que se exporta coinciden siempre. Es inmutable: si cambian los datos se construye
 * otro con {@link #construir}.</p>
 */
public final class DatosDashboard {

    /** Celdas faseo × día con HH (mapa de calor). */
    public record MapaCalor(List<String> filas, List<String> columnas, double[][] valores) {
    }

    /** HH de un faseo repartidas por categoría (capataz, operario, oficial, peón). */
    public record Composicion(String faseo, Map<String, Double> porCategoria) {

        public double total() {
            return porCategoria.values().stream().mapToDouble(Double::doubleValue).sum();
        }
    }

    /** Decisión con poca confianza que conviene revisar a mano. */
    public record PorRevisar(String dni, String nombre, String puesto, String faseo, double confianza) {
    }

    /** Un punto de la curva de aprendizaje de la red. */
    public record PuntoCurva(int epoca, double acierto, double perdida) {
    }

    public static final List<String> CATEGORIAS = List.of("CAPATAZ", "OPERARIO", "OFICIAL", "PEON");
    /** Tope de seguridad: dos años de historial. */
    private static final int MAX_SEMANAS_HISTORIAL = 104;

    private final boolean conDatos;
    private String corteTexto = "—";
    private String periodoTexto = "";
    private int registros;
    private int cortes;
    private int trabajadores;
    private double hhCorte;
    private int filasPorFasear;
    private int filasFaseadas = -1;
    private int correcciones;
    private int anomalias;
    private double confianzaMedia = Double.NaN;
    private int nPorRevisar;
    private double aciertoRed = Double.NaN;
    private boolean redValidada;
    private int redEntradas;
    private int redOcultas;
    private String corteAnteriorTexto = "";
    private final List<ValorEtiquetado> hhPorCorte = new ArrayList<>();
    private final List<ValorEtiquetado> hhPorFaseo = new ArrayList<>();
    private final Map<String, Double> hhPorFaseoAnterior = new LinkedHashMap<>();
    private final List<String> dias = new ArrayList<>();
    private final List<Double> hhDiaActual = new ArrayList<>();
    private final List<Double> hhDiaAnterior = new ArrayList<>();
    private final List<ValorEtiquetado> porCategoria = new ArrayList<>();
    private MapaCalor mapaCalor = new MapaCalor(List.of(), List.of(), new double[0][0]);
    private final List<FrenteApu> frentes = new ArrayList<>();
    private final List<Composicion> composicion = new ArrayList<>();
    private final List<PorRevisar> revisar = new ArrayList<>();
    private final List<PuntoCurva> curva = new ArrayList<>();
    private final List<ValorEtiquetado> probabilidadRed = new ArrayList<>();
    private final List<ValorEtiquetado> calidadRed = new ArrayList<>();
    private final List<HistorialTrabajador> personal = new ArrayList<>();
    private final List<LocalDate> diasHistorial = new ArrayList<>();
    private final List<Mensaje> conclusiones = new ArrayList<>();

    private DatosDashboard(boolean conDatos) {
        this.conDatos = conDatos;
    }

    /** Dashboard vacío (todavía no hay BD cargada). */
    public static DatosDashboard vacio() {
        return new DatosDashboard(false);
    }

    /**
     * Calcula todos los indicadores.
     *
     * @param res resultado del último faseo (puede ser null)
     * @param red red neuronal vigente (puede ser null)
     */
    public static DatosDashboard construir(BaseDatosTareo bd, ResultadoTareo tareo, LocalDate corte, ResultadoFaseo res,
                                           PaqueteRed red, int correcciones) {
        if (bd == null || tareo == null || corte == null) {
            return vacio();
        }
        DatosDashboard d = new DatosDashboard(true);
        d.calcularGenerales(bd, tareo, corte, res, correcciones);
        d.calcularCorte(bd, tareo, corte);
        d.calcularFrentes(res);
        d.calcularRevisar(res);
        d.calcularRed(red);
        d.calcularPersonal(bd, tareo, corte, res, red);
        return d;
    }

    /** Copia con las conclusiones del asistente (se agregan desde fuera porque el asistente usa la sesión). */
    public DatosDashboard conConclusiones(List<Mensaje> mensajes) {
        conclusiones.clear();
        if (mensajes != null) {
            conclusiones.addAll(mensajes);
        }
        return this;
    }

    // ------------------------------------------------------------------ cálculos

    private void calcularGenerales(BaseDatosTareo bd, ResultadoTareo tareo, LocalDate corte, ResultadoFaseo res, int nCorrecciones) {
        corteTexto = Fechas.corta(corte);
        PeriodoCorte p = PeriodoCorte.de(corte);
        periodoTexto = p.texto();
        registros = bd.tamanio();
        cortes = tareo.getTotalCortes();
        filasPorFasear = tareo.getNBloqueAmarillo();
        correcciones = nCorrecciones;
        anomalias = tareo.getAnomaliasBlancas().tamanio() + tareo.getAnomaliasAmarillas().tamanio();
        if (res != null) {
            filasFaseadas = res.getDecisiones().size();
            Tabla raz = res.getRazonamiento();
            confianzaMedia = raz.getFilas().stream().mapToDouble(r -> confianza(r.get("Confianza")))
                    .average().orElse(Double.NaN);
            nPorRevisar = (int) raz.getFilas().stream().filter(r -> "Revisar".equals(r.get("Estado"))).count();
        }
        TreeMap<LocalDate, Double> porCorte = new TreeMap<>();
        for (RegistroTareo r : bd.getRegistros()) {
            if (r.getCorte() != null && !r.getCorte().isAfter(corte)) {
                porCorte.merge(r.getCorte(), r.getHh(), Double::sum);
            }
        }
        porCorte.forEach((c, hh) -> hhPorCorte.add(new ValorEtiquetado(Fechas.corta(c), hh)));
    }

    private void calcularCorte(BaseDatosTareo bd, ResultadoTareo tareo, LocalDate corte) {
        List<RegistroTareo> filas = bd.delCorte(corte);
        LocalDate anterior = tareo.getCorteAnterior();
        corteAnteriorTexto = anterior == null ? "" : Fechas.corta(anterior);
        List<LocalDate> diasCorte = PeriodoCorte.de(corte).dias();
        Map<String, Double> porFaseo = new LinkedHashMap<>();
        Map<String, Double> categorias = new TreeMap<>();
        Map<String, Map<String, Double>> faseoCategoria = new LinkedHashMap<>();
        Map<String, double[]> calor = new LinkedHashMap<>();
        double[] diaActual = new double[diasCorte.size()];
        Set<String> personas = new HashSet<>();
        for (RegistroTareo r : filas) {
            String f = r.esFaseoVacio() ? "(sin faseo)" : r.faseoTexto();
            porFaseo.merge(f, r.getHh(), Double::sum);
            String cat = categoria(r);
            categorias.merge(cat, r.getHh(), Double::sum);
            faseoCategoria.computeIfAbsent(f, k -> new LinkedHashMap<>()).merge(cat, r.getHh(), Double::sum);
            int i = diasCorte.indexOf(r.getFecha());
            if (i >= 0) {
                diaActual[i] += r.getHh();
                calor.computeIfAbsent(f, k -> new double[diasCorte.size()])[i] += r.getHh();
            }
            personas.add(r.getDniKey());
            hhCorte += r.getHh();
        }
        trabajadores = personas.size();
        porFaseo.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .forEach(e -> hhPorFaseo.add(new ValorEtiquetado(e.getKey(), e.getValue(), PaletaFaseos.color(e.getKey()))));
        categorias.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .forEach(e -> porCategoria.add(new ValorEtiquetado(e.getKey(), e.getValue())));
        for (LocalDate dia : diasCorte) {
            dias.add(Catalogo.DIAS_ES.get(dia.getDayOfWeek().getValue() - 1));
        }
        for (double v : diaActual) {
            hhDiaActual.add(v);
        }
        if (anterior != null) {
            List<LocalDate> diasAnt = PeriodoCorte.de(anterior).dias();
            double[] da = new double[diasAnt.size()];
            for (RegistroTareo r : bd.delCorte(anterior)) {
                int i = diasAnt.indexOf(r.getFecha());
                if (i >= 0) {
                    da[i] += r.getHh();
                }
                hhPorFaseoAnterior.merge(r.esFaseoVacio() ? "(sin faseo)" : r.faseoTexto(), r.getHh(), Double::sum);
            }
            for (double v : da) {
                hhDiaAnterior.add(v);
            }
        }
        List<String> filasCalor = new ArrayList<>();
        List<double[]> valores = new ArrayList<>();
        for (ValorEtiquetado v : hhPorFaseo) {
            if (calor.containsKey(v.etiqueta())) {
                filasCalor.add(v.etiqueta());
                valores.add(calor.get(v.etiqueta()));
            }
        }
        mapaCalor = new MapaCalor(filasCalor, new ArrayList<>(dias), valores.toArray(new double[0][]));
        for (int i = 0; i < Math.min(6, hhPorFaseo.size()); i++) {
            String f = hhPorFaseo.get(i).etiqueta();
            Map<String, Double> m = new LinkedHashMap<>();
            for (String c : CATEGORIAS) {
                m.put(c, faseoCategoria.getOrDefault(f, Map.of()).getOrDefault(c, 0.0));
            }
            double otros = faseoCategoria.getOrDefault(f, Map.of()).entrySet().stream()
                    .filter(e -> !CATEGORIAS.contains(e.getKey())).mapToDouble(Map.Entry::getValue).sum();
            if (otros > 0) {
                m.put("OTROS", otros);
            }
            composicion.add(new Composicion(f, m));
        }
    }

    /** La tabla de razonamiento guarda la confianza en % (0–100); el dashboard la usa como fracción (0–1). */
    private static double confianza(Object v) {
        return v instanceof Number n ? n.doubleValue() / 100.0 : 0;
    }

    private static String categoria(RegistroTareo r) {
        String c = Texto.normalizar(r.getRecursoPpto());
        for (String k : CATEGORIAS) {
            if (c.contains(k)) {
                return k;
            }
        }
        return c.isEmpty() ? "OTROS" : c;
    }

    private void calcularFrentes(ResultadoFaseo res) {
        if (res == null || res.getMetas() == null) {
            return;
        }
        for (String f : Catalogo.FASEOS_CIVILES) {
            MetaFaseo m = res.getMetas().get(f);
            if (m != null) {
                frentes.add(new FrenteApu(f, m.getMetrado(), m.getUnidad(), m.getHhAsignadasBd(), m.getHhApuReal(), m.getHhHistRef(),
                        m.getPersonasAsignadas()));
            }
        }
    }

    private void calcularRevisar(ResultadoFaseo res) {
        if (res == null) {
            return;
        }
        res.getRazonamiento().getFilas().stream()
                .sorted(Comparator.comparingDouble(r -> confianza(r.get("Confianza"))))
                .limit(8)
                .forEach(r -> revisar.add(new PorRevisar(String.valueOf(r.get("DNI")), String.valueOf(r.get("APELLIDOS Y NOMBRES")),
                        String.valueOf(r.get("PUESTO")), String.valueOf(r.get("Faseo decidido")), confianza(r.get("Confianza")))));
    }

    private void calcularRed(PaqueteRed red) {
        if (red == null) {
            return;
        }
        MetricasRed mt = red.getMetricas();
        aciertoRed = mt.getAccConContexto();
        redValidada = mt.tieneValidacion();
        redEntradas = mt.getNCaracteristicas();
        redOcultas = mt.getOculta();
        Tabla c = red.getCurva();
        for (int i = 0; i < c.tamanio(); i++) {
            curva.add(new PuntoCurva(((Number) c.valor(i, "época")).intValue(), c.numero(i, "precisión validación") * 100,
                    c.numero(i, "pérdida")));
        }
        double[] media = red.probabilidadMedia();
        for (int i = 0; i < media.length; i++) {
            String f = red.getClases().get(i);
            probabilidadRed.add(new ValorEtiquetado(f, media[i] * 100, PaletaFaseos.color(f)));
        }
        probabilidadRed.sort(Comparator.comparingDouble(ValorEtiquetado::valor).reversed());
        Tabla pc = mt.getPorClase();
        if (pc != null) {
            for (int i = 0; i < pc.tamanio(); i++) {
                String f = String.valueOf(pc.valor(i, "FASEO MO"));
                calidadRed.add(new ValorEtiquetado(f, pc.numero(i, "Precisión %"), PaletaFaseos.color(f)));
            }
            calidadRed.sort(Comparator.comparingDouble(ValorEtiquetado::valor).reversed());
        }
    }

    private void calcularPersonal(BaseDatosTareo bd, ResultadoTareo tareo, LocalDate corte, ResultadoFaseo res, PaqueteRed red) {
        PeriodoCorte actual = PeriodoCorte.de(corte);
        // el historial arranca en la primera semana que tiene la BD (completa, de 7 días)
        LocalDate primera = bd.getRegistros().stream().map(RegistroTareo::getFecha).filter(java.util.Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(actual.fin());
        long semanas = Math.max(1, Math.min(MAX_SEMANAS_HISTORIAL,
                (java.time.temporal.ChronoUnit.DAYS.between(primera, actual.fin()) + 7) / 7));
        LocalDate desde = actual.fin().minusDays(7L * semanas - 1);
        for (LocalDate d = desde; !d.isAfter(actual.fin()); d = d.plusDays(1)) {
            diasHistorial.add(d);
        }
        Map<String, Map<String, Object>> razPorDni = new HashMap<>();
        if (res != null) {
            for (Map<String, Object> r : res.getRazonamiento().getFilas()) {
                razPorDni.put(Texto.normalizar(r.get("DNI")), r);
            }
        }
        // por persona: HH por día y faseo en la ventana, y días por faseo en todo el historial
        Map<String, Map<LocalDate, Map<String, Double>>> ventana = new HashMap<>();
        Map<String, Map<String, Set<LocalDate>>> diasPorFaseo = new HashMap<>();
        Map<String, Set<LocalDate>> diasTotales = new HashMap<>();
        for (RegistroTareo r : bd.getRegistros()) {
            LocalDate f = r.getFecha();
            if (f == null || f.isAfter(actual.fin())) {
                continue;
            }
            String k = r.getDniKey();
            diasTotales.computeIfAbsent(k, x -> new HashSet<>()).add(f);
            if (!r.esFaseoVacio()) {
                diasPorFaseo.computeIfAbsent(k, x -> new HashMap<>()).computeIfAbsent(r.faseoTexto(), x -> new HashSet<>()).add(f);
            }
            if (!f.isBefore(desde)) {
                ventana.computeIfAbsent(k, x -> new HashMap<>()).computeIfAbsent(f, x -> new HashMap<>())
                        .merge(r.esFaseoVacio() ? "(sin faseo)" : r.faseoTexto(), r.getHh(), Double::sum);
            }
        }
        Map<String, List<RegistroTareo>> delCorte = new LinkedHashMap<>();
        for (RegistroTareo r : bd.delCorte(corte)) {
            delCorte.computeIfAbsent(r.getDniKey(), x -> new ArrayList<>()).add(r);
        }
        ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();
        for (Map.Entry<String, List<RegistroTareo>> e : delCorte.entrySet()) {
            String k = e.getKey();
            RegistroTareo r0 = e.getValue().get(0);
            Map<LocalDate, String> porDia = new LinkedHashMap<>();
            Map<LocalDate, Map<String, Double>> v = ventana.getOrDefault(k, Map.of());
            for (LocalDate d : diasHistorial) {
                Map<String, Double> m = v.get(d);
                porDia.put(d, m == null ? null : m.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null));
            }
            int total = diasTotales.getOrDefault(k, Set.of()).size();
            String principal = "—";
            double pct = 0;
            for (Map.Entry<String, Set<LocalDate>> fe : diasPorFaseo.getOrDefault(k, Map.of()).entrySet()) {
                double p = total == 0 ? 0 : 100.0 * fe.getValue().size() / total;
                if (p > pct) {
                    pct = p;
                    principal = fe.getKey();
                }
            }
            double hh = e.getValue().stream().mapToDouble(RegistroTareo::getHh).sum();
            Map<String, Object> raz = razPorDni.get(Texto.normalizar(r0.getDni()));
            double conf = raz == null ? Double.NaN : confianza(raz.get("Confianza"));
            String decidido = raz == null ? "" : String.valueOf(raz.get("Faseo decidido"));
            String motivo = raz == null ? "" : String.valueOf(raz.get("Razonamiento"));
            Map<String, Double> probs = new LinkedHashMap<>();
            Set<String> prohibidos = new TreeSet<>();
            ReglaOficio regla = clasificador.clasificar(r0.getPuesto(), r0.getArea(), r0.categoria(), tareo.getHistorico());
            if (red != null) {
                Map<String, Double> suma = new HashMap<>();
                int n = 0;
                for (RegistroTareo r : e.getValue()) {
                    Map<String, Double> p = red.probabilidadesPermitidas(r.getFilaExcel(), regla, false);
                    if (!p.isEmpty()) {
                        n++;
                        p.forEach((f, x) -> suma.merge(f, x, Double::sum));
                    }
                }
                final int filasConPrediccion = Math.max(1, n);
                suma.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                        .forEach(x -> probs.put(x.getKey(), 100 * x.getValue() / filasConPrediccion));
                for (String c : red.getClases()) {
                    if (!regla.permite(c) && !Catalogo.INDUCCION.equals(c)) {
                        prohibidos.add(c);
                    }
                }
            }
            personal.add(new HistorialTrabajador(r0.getDni(), r0.getNombre(), r0.getPuesto(), r0.getRecursoPpto(), r0.getArea(), porDia,
                    total, principal, pct, hh, conf, decidido, motivo, probs, prohibidos,
                    e.getValue().stream().mapToDouble(RegistroTareo::getCosto).sum()));
        }
        personal.sort(Comparator.comparing(HistorialTrabajador::getNombre));
    }

    // ------------------------------------------------------------------ lectura

    public boolean isConDatos() {
        return conDatos;
    }

    public String getCorteTexto() {
        return corteTexto;
    }

    public String getPeriodoTexto() {
        return periodoTexto;
    }

    public String getCorteAnteriorTexto() {
        return corteAnteriorTexto;
    }

    public int getRegistros() {
        return registros;
    }

    public int getCortes() {
        return cortes;
    }

    public int getTrabajadores() {
        return trabajadores;
    }

    public double getHhCorte() {
        return hhCorte;
    }

    public int getFilasPorFasear() {
        return filasPorFasear;
    }

    /** Filas que decidió el último faseo (-1 si todavía no se faseó). */
    public int getFilasFaseadas() {
        return filasFaseadas;
    }

    public int getCorrecciones() {
        return correcciones;
    }

    public int getAnomalias() {
        return anomalias;
    }

    /** Confianza media del último faseo, entre 0 y 1 (NaN si no se faseó). */
    public double getConfianzaMedia() {
        return confianzaMedia;
    }

    public int getNPorRevisar() {
        return nPorRevisar;
    }

    /** Acierto de la red entre 0 y 1 (NaN si no está entrenada). */
    public double getAciertoRed() {
        return aciertoRed;
    }

    public boolean isRedValidada() {
        return redValidada;
    }

    public int getRedEntradas() {
        return redEntradas;
    }

    public int getRedOcultas() {
        return redOcultas;
    }

    public List<ValorEtiquetado> getHhPorCorte() {
        return hhPorCorte;
    }

    public List<ValorEtiquetado> getHhPorFaseo() {
        return hhPorFaseo;
    }

    public Map<String, Double> getHhPorFaseoAnterior() {
        return hhPorFaseoAnterior;
    }

    public List<String> getDias() {
        return dias;
    }

    public List<Double> getHhDiaActual() {
        return hhDiaActual;
    }

    public List<Double> getHhDiaAnterior() {
        return hhDiaAnterior;
    }

    public List<ValorEtiquetado> getPorCategoria() {
        return porCategoria;
    }

    public MapaCalor getMapaCalor() {
        return mapaCalor;
    }

    public List<FrenteApu> getFrentes() {
        return frentes;
    }

    public List<Composicion> getComposicion() {
        return composicion;
    }

    public List<PorRevisar> getRevisar() {
        return revisar;
    }

    public List<PuntoCurva> getCurva() {
        return curva;
    }

    public List<ValorEtiquetado> getProbabilidadRed() {
        return probabilidadRed;
    }

    public List<ValorEtiquetado> getCalidadRed() {
        return calidadRed;
    }

    public List<HistorialTrabajador> getPersonal() {
        return personal;
    }

    public List<LocalDate> getDiasHistorial() {
        return diasHistorial;
    }

    public List<Mensaje> getConclusiones() {
        return conclusiones;
    }
}
