package tareofaseo.sesion;

import tareofaseo.analisis.AnalizadorApu;
import tareofaseo.analisis.AnalizadorTareo;
import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenApu;
import tareofaseo.analisis.ResumenOficial;
import tareofaseo.auditoria.AuditorSemanal;
import tareofaseo.auditoria.CorreccionInduccion;
import tareofaseo.auditoria.DetectorInducciones;
import tareofaseo.auditoria.PropuestaCorreccion;
import tareofaseo.cortes.AnalizadorCortes;
import tareofaseo.cortes.PeriodoCorte;
import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.RenderizadorDashboard;
import tareofaseo.excel.LibroExcel;
import tareofaseo.exportacion.ContenidoExportacion;
import tareofaseo.exportacion.ExportadorExcel;
import tareofaseo.ia.EntrenadorRed;
import tareofaseo.ia.PaqueteRed;
import tareofaseo.lectura.LectorBaseDatos;
import tareofaseo.lectura.LectorResumen;
import tareofaseo.lectura.ReporteReparacion;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.Mensaje;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.motor.ModoFaseo;
import tareofaseo.motor.ParametrosFaseo;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.reportes.CalendarioSemanal;
import tareofaseo.reportes.VistaPersonaFecha;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Estado de trabajo de la aplicación (reemplaza a st.session_state): archivos cargados, BD corregida,
 * corte de trabajo, correcciones acumuladas, red neuronal, auditoría y último resultado de un modo.
 * Toda la lógica de «qué pasa cuando el usuario aplica algo» vive aquí, separada de la interfaz.
 */
public class SesionTrabajo {

    private byte[] bytesBdOriginal;
    private Path rutaBd;
    private BaseDatosTareo bd;
    private BaseDatosTareo bdOriginal;
    private ReporteReparacion reporte;
    private List<FilaResumen> resumenExcel = List.of();
    private String hojaResumen;
    private ResumenApu apu;
    private Path rutaApu;
    private LocalDate corteTrabajo;
    private ResultadoTareo tareo;
    private List<CorreccionInduccion> falsasInduccion = List.of();
    private boolean politicaEstricta = true;

    private final Map<Integer, String> correcciones = new LinkedHashMap<>();
    private final Map<Integer, LocalDate> correccionesCorte = new LinkedHashMap<>();
    private Tabla induccionesAplicadas = new Tabla();
    private Tabla auditoriaAplicada = new Tabla();
    private Tabla cortesAplicados = new Tabla();
    private final TreeMap<LocalDate, VerificacionSemana> verificaciones = new TreeMap<>();

    private PaqueteRed red;
    private long versionRed = -1;
    private long versionBd;
    private AuditorSemanal.Resultado auditoria;
    private Map<String, Integer> saludPrevia = Map.of();

    private ResultadoFaseo resultado;
    private VistaPersonaFecha.Resultado calendario = VistaPersonaFecha.Resultado.vacio();
    private RenderizadorDashboard renderizador;
    private Supplier<List<Mensaje>> fuenteConclusiones = List::of;
    private boolean conVistas;
    private byte[] excelExportado;

    // ------------------------------------------------------------------ carga

    /** Carga el Excel de mano de obra y reinicia todo lo que dependía del archivo anterior. */
    public void cargarBaseDatos(Path ruta) throws IOException {
        byte[] b = Files.readAllBytes(ruta);
        LectorBaseDatos.Resultado r = new LectorBaseDatos().leer(b);
        LectorResumen.Resultado rr = new LectorResumen().leer(b);
        this.bytesBdOriginal = b;
        this.rutaBd = ruta;
        this.bd = r.bd();
        this.bdOriginal = r.bd().copia();
        this.reporte = r.reporte();
        this.resumenExcel = rr.filas();
        this.hojaResumen = rr.hoja();
        this.correcciones.clear();
        this.correccionesCorte.clear();
        this.induccionesAplicadas = new Tabla();
        this.auditoriaAplicada = new Tabla();
        this.cortesAplicados = new Tabla();
        this.verificaciones.clear();
        this.red = null;
        this.auditoria = null;
        this.saludPrevia = Map.of();
        this.versionBd++;
        limpiarResultado();
        this.excelExportado = null;
        this.tareo = new AnalizadorTareo().analizar(bd, null);
        this.corteTrabajo = tareo.getUltimoCorte();
        this.falsasInduccion = new DetectorInducciones().detectar(bd, tareo.getHistorico());
    }

    /** Carga el APU (primera hoja del libro). */
    public void cargarApu(Path ruta) throws IOException {
        LibroExcel libro = new LibroExcel(Files.readAllBytes(ruta));
        Object[][] grilla = libro.hoja(libro.getNombresHojas().get(0)).comoGrilla();
        this.apu = new AnalizadorApu().analizar(grilla);
        this.rutaApu = ruta;
    }

    /** Cambia la semana de trabajo: el historial pasa a ser solo el de los cortes anteriores. */
    public void seleccionarCorte(LocalDate corte) {
        if (corte == null || corte.equals(corteTrabajo)) {
            return;
        }
        this.corteTrabajo = corte;
        this.tareo = new AnalizadorTareo().analizar(bd, corte);
        limpiarResultado();
    }

    // ------------------------------------------------------------------ correcciones

    /** registrar_correcciones: consolida cambios, re-analiza el corte y vuelve a detectar inducciones. */
    private void registrarCorrecciones(Map<Integer, String> aplicadas) {
        correcciones.putAll(aplicadas);
        versionBd++;
        tareo = new AnalizadorTareo().analizar(bd, corteTrabajo);
        falsasInduccion = new DetectorInducciones().detectar(bd, tareo.getHistorico());
    }

    /** Aplica las correcciones de inducción (todas o solo las de confianza suficiente). */
    public int aplicarCorreccionesInduccion(boolean soloSeguras) throws IOException {
        List<CorreccionInduccion> sel = falsasInduccion.stream()
                .filter(c -> !soloSeguras || c.confianza() >= Catalogo.UMBRAL_CONFIANZA_REVISION).toList();
        if (sel.isEmpty()) {
            return 0;
        }
        Map<Integer, String> aplicadas = DetectorInducciones.aplicar(bd, sel);
        induccionesAplicadas = induccionesAplicadas.concatenar(DetectorInducciones.comoTabla(sel));
        registrarCorrecciones(aplicadas);
        limpiarResultado();
        excelExportado = exportarSoloCorrecciones();
        return aplicadas.size();
    }

    /** Audita los cortes indicados con la política de la sesión. */
    public AuditorSemanal.Resultado auditar(List<LocalDate> cortes, double jornada, boolean encadenar, boolean usarRed) {
        auditoria = new AuditorSemanal().auditarCortes(bd, cortes, apu, jornada, encadenar, usarRed, 15, politicaEstricta);
        saludPrevia = Map.of();
        return auditoria;
    }

    /** Aplica las propuestas marcadas, exporta y vuelve a auditar para mostrar el antes/después. */
    public int aplicarPropuestas(List<PropuestaCorreccion> seleccion, double jornada, boolean encadenar, boolean usarRed) throws IOException {
        if (seleccion.isEmpty()) {
            return 0;
        }
        Map<Integer, String> aplicadas = AuditorSemanal.aplicar(bd, seleccion);
        Tabla t = new Tabla();
        seleccion.forEach(p -> t.agregar(p.comoFila()));
        auditoriaAplicada = auditoriaAplicada.concatenar(t.sinColumnas("Aplicar"));
        registrarCorrecciones(aplicadas);
        limpiarResultado();
        excelExportado = exportarSoloCorrecciones();
        Map<String, Integer> previa = new LinkedHashMap<>();
        auditoria.cortes().forEach((c, v) -> previa.put(c, v.salud()));
        List<LocalDate> cortes = auditoria.cortes().keySet().stream().map(Fechas::desdeTextoCorto).toList();
        auditar(cortes, jornada, encadenar, usarRed);
        saludPrevia = previa;
        return aplicadas.size();
    }

    /** Corrige FECHA CORTE de las filas fuera de su periodo (botón de «Análisis de cortes»). */
    public int corregirCortes(AnalizadorCortes.Integridad integridad) throws IOException {
        Map<Integer, LocalDate> fix = integridad.correccionesCorte();
        int n = 0;
        for (Map.Entry<Integer, LocalDate> e : fix.entrySet()) {
            RegistroTareo r = bd.porFila(e.getKey());
            if (r != null && e.getValue() != null) {
                r.setCorte(e.getValue());
                correccionesCorte.put(e.getKey(), e.getValue());
                n++;
            }
        }
        cortesAplicados = cortesAplicados.concatenar(integridad.problemas().filtrar(f -> !"".equals(f.get("CORTE SUGERIDO"))));
        registrarCorrecciones(Map.of());
        limpiarResultado();
        auditoria = null;
        excelExportado = exportarSoloCorrecciones();
        return n;
    }

    /** Guarda la verificación de una semana y regenera el Excel. */
    public void guardarVerificacion(LocalDate corte, boolean ok, String nota, int nObligatorias, int nControles) throws IOException {
        double hh = bd.delCorte(corte).stream().mapToDouble(RegistroTareo::getHh).sum();
        verificaciones.put(corte, new VerificacionSemana(ok, nota, LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                nObligatorias, nControles, hh));
        regenerarExcel();
    }

    // ------------------------------------------------------------------ red neuronal y modos

    public PaqueteRed entrenarRed(int epocas, int oculta, int maxCortes) {
        red = new EntrenadorRed().entrenar(bd, corteTrabajo, tareo.getHistorico(), epocas, oculta, maxCortes, 60000, true, 7);
        versionRed = red == null ? -1 : versionBd;
        return red;
    }

    /** La red solo vale para la BD y el corte con los que se entrenó. */
    public PaqueteRed getRedVigente() {
        return red != null && versionRed == versionBd && corteTrabajo.equals(red.getCorte()) ? red : null;
    }

    public boolean isRedDesactualizada() {
        return red != null && getRedVigente() == null;
    }

    // ------------------------------------------------------------------ dashboard

    /** Indicadores del corte de trabajo para las vistas del dashboard y las hojas del Excel. */
    public DatosDashboard datosDashboard() {
        if (!listos()) {
            return DatosDashboard.vacio();
        }
        return DatosDashboard.construir(bd, tareo, corteTrabajo, resultado, getRedVigente(), correcciones.size())
                .conConclusiones(fuenteConclusiones.get());
    }

    /** La interfaz gráfica registra aquí cómo dibujar las vistas para pegarlas en el Excel. */
    public void setRenderizadorDashboard(RenderizadorDashboard r) {
        this.renderizador = r;
    }

    /** Quién redacta las conclusiones del dashboard (el asistente); por defecto ninguna. */
    public void setFuenteConclusiones(Supplier<List<Mensaje>> fuente) {
        this.fuenteConclusiones = fuente == null ? List::of : fuente;
    }

    /** Ejecuta un modo de faseo y consolida su resultado en la sesión (guardar_en_sesion). */
    public ResultadoFaseo ejecutarModo(ModoFaseo modo, ParametrosFaseo p) throws IOException {
        boolean redVigenteAntes = getRedVigente() != null;
        ResultadoFaseo res = modo.ejecutar(bd, apu, tareo, p);
        calendario = CalendarioSemanal.construir(res.getCompletado(), tareo.getPerfiles(), true, tareo.getUltimoCorte());
        for (Map.Entry<Integer, String> e : res.getDecisiones().entrySet()) {
            RegistroTareo r = bd.porFila(e.getKey());
            if (r != null) {
                r.asignarFaseo(e.getValue(), true);
            }
        }
        registrarCorrecciones(res.getDecisiones());
        if (redVigenteAntes) {
            versionRed = versionBd; // la red sigue valiendo después de su propio faseo
        }
        resultado = res;
        excelExportado = exportar(res);
        return res;
    }

    private void limpiarResultado() {
        resultado = null;
        calendario = VistaPersonaFecha.Resultado.vacio();
    }

    // ------------------------------------------------------------------ exportación

    /** Vuelve a generar el Excel con lo que haya (resultado de un modo o solo correcciones). */
    public void regenerarExcel() throws IOException {
        if (resultado != null) {
            excelExportado = exportar(resultado);
        } else if (tareo != null) {
            excelExportado = exportarSoloCorrecciones();
        }
    }

    private byte[] exportar(ResultadoFaseo res) throws IOException {
        ContenidoExportacion c = base()
                .hoja("Resumen_Corte_" + tareo.getUltimoCorteEtiqueta(), res.getResumenUltimo(), true)
                .hoja("Auditoria_Historial_DNI", res.getAuditoria(), true)
                .hoja("Calendario_Semanal", calendario.tabla(), false)
                .hoja("Comparativa_Cortes", res.getComparativaCortes(), false)
                .hoja("Razonamiento_Faseo", res.getRazonamiento(), false)
                .hoja("Cobertura_Metas", res.getCobertura(), false);
        anexos(c);
        c.hoja("Balance_Cuadrilla", res.getBalance(), false);
        return new ExportadorExcel().exportar(bytesBdOriginal, c);
    }

    /** exportar_solo_correcciones: Excel sin resultado de modo, con todas las correcciones acumuladas. */
    public byte[] exportarSoloCorrecciones() throws IOException {
        Tabla resUlt = ResumenOficial.comoTabla(ResumenOficial.delCorte(ResumenOficial.generar(bd), tareo.getUltimoCorte()), false);
        ContenidoExportacion c = base().hoja("Resumen_Corte_" + tareo.getUltimoCorteEtiqueta(), resUlt, true);
        anexos(c);
        return new ExportadorExcel().exportar(bytesBdOriginal, c);
    }

    private ContenidoExportacion base() {
        DatosDashboard dash = datosDashboard();
        return new ContenidoExportacion()
                .dashboard(dash, conVistas && renderizador != null ? renderizador.renderizar(dash) : null)
                .decisiones(correcciones)
                .corteTag(tareo.getUltimoCorteEtiqueta())
                .cortesFix(correccionesCorte)
                .filasNaranja(filasInduccionCorregidas())
                .pendientesNaranja(DetectorInducciones.pendientes(falsasInduccion));
    }

    private void anexos(ContenidoExportacion c) {
        c.hoja("Correcciones_Induccion_Mina", induccionesAplicadas, false)
                .hoja("Correcciones_Auditoria", auditoriaAplicada, false)
                .hoja("Correcciones_Fecha_Corte", cortesAplicados, false)
                .hoja("Verificacion_Semanas", tablaVerificaciones(), false);
    }

    public Tabla tablaVerificaciones() {
        Tabla t = new Tabla();
        verificaciones.forEach((c, v) -> {
            PeriodoCorte p = PeriodoCorte.de(c);
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("CORTE", Fechas.corta(c));
            f.put("PERIODO", Fechas.corta(p.inicio()) + " al " + Fechas.corta(p.fin()));
            f.put("VERIFICADA", v.ok() ? "Sí" : "No");
            f.put("REGLAS OBLIGATORIAS INCUMPLIDAS", v.obligatoriasIncumplidas());
            f.put("CONTROLES CON ALERTA", v.controlesAlerta());
            f.put("HH", v.hh());
            f.put("NOTA", v.nota());
            f.put("FECHA REVISIÓN", v.fecha());
            t.agregar(f);
        });
        return t;
    }

    /** filas_induccion_mina_corregidas: incumplían la regla de etiqueta en el original y ya no la incumplen. */
    public Set<Integer> filasInduccionCorregidas() {
        if (bdOriginal == null) {
            return Set.of();
        }
        boolean etq = bdOriginal.isTieneEtiqueta();
        Set<Integer> s = new HashSet<>();
        for (RegistroTareo o : bdOriginal.getRegistros()) {
            if ((ReglasEtiqueta.esFalsaInduccion(o, etq) || ReglasEtiqueta.esAntautaSinInduccion(o, etq, false))
                    && correcciones.containsKey(o.getFilaExcel())) {
                RegistroTareo a = bd.porFila(o.getFilaExcel());
                if (a != null && !ReglasEtiqueta.violaReglaEtiqueta(a, bd.isTieneEtiqueta(), false)) {
                    s.add(o.getFilaExcel());
                }
            }
        }
        return s;
    }

    /** Guarda el Excel exportado en la ruta indicada. */
    /**
     * Guarda el Excel exportado. Siempre termina en .xlsx, se escribe primero en un archivo temporal de la
     * misma carpeta, se comprueba que sea un libro válido y recién entonces reemplaza al destino; así un
     * error a mitad de camino nunca deja un archivo vacío o dañado. Devuelve la ruta realmente usada.
     */
    public Path guardarExcel(Path destino) throws IOException {
        if (excelExportado == null || renderizador != null) {
            conVistas = true; // las imágenes del dashboard solo se dibujan al guardar (son lo más costoso)
            try {
                regenerarExcel();
            } finally {
                conVistas = false;
            }
        }
        if (excelExportado == null || excelExportado.length < 4 || excelExportado[0] != 'P' || excelExportado[1] != 'K') {
            throw new IOException("El Excel generado está vacío o dañado; no se guardó nada.");
        }
        Path destinoFinal = conExtensionXlsx(destino).toAbsolutePath();
        Path carpeta = destinoFinal.getParent();
        Path temporal = carpeta.resolve("." + destinoFinal.getFileName() + ".tf-tmp");
        try {
            Files.write(temporal, excelExportado);
            if (Files.size(temporal) != excelExportado.length) {
                throw new IOException("No se pudo escribir el archivo completo en " + carpeta);
            }
            LibroExcel verificacion = new LibroExcel(Files.readAllBytes(temporal));
            if (verificacion.getNombresHojas().isEmpty()) {
                throw new IOException("El archivo escrito no contiene hojas.");
            }
            try {
                Files.move(temporal, destinoFinal, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, destinoFinal, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
        return destinoFinal;
    }

    /** Agrega «.xlsx» si el nombre no lo trae (p. ej. «prueb» → «prueb.xlsx»). */
    public static Path conExtensionXlsx(Path p) {
        String n = p.getFileName().toString();
        if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx")) {
            return p;
        }
        if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".xls") || n.endsWith(".")) {
            n = n.substring(0, n.lastIndexOf('.'));
        }
        return p.resolveSibling(n + ".xlsx");
    }

    // ------------------------------------------------------------------ consultas

    public double jornadaPorDefecto() {
        return apu != null ? apu.getSinapsis().jornadaApu() : 10.0;
    }

    public boolean hayBaseDatos() {
        return bd != null;
    }

    public boolean listos() {
        return bd != null && apu != null;
    }

    public BaseDatosTareo getBd() {
        return bd;
    }

    public BaseDatosTareo getBdOriginal() {
        return bdOriginal;
    }

    /** La BD que se muestra: el resultado del último modo si lo hay. */
    public BaseDatosTareo getBdVisible() {
        return resultado != null ? resultado.getCompletado() : bd;
    }

    public ReporteReparacion getReporte() {
        return reporte;
    }

    public List<FilaResumen> getResumenExcel() {
        return resumenExcel;
    }

    public String getHojaResumen() {
        return hojaResumen;
    }

    public ResumenApu getApu() {
        return apu;
    }

    public LocalDate getCorteTrabajo() {
        return corteTrabajo;
    }

    public ResultadoTareo getTareo() {
        return tareo;
    }

    public List<CorreccionInduccion> getFalsasInduccion() {
        return falsasInduccion;
    }

    public boolean isPoliticaEstricta() {
        return politicaEstricta;
    }

    public void setPoliticaEstricta(boolean v) {
        this.politicaEstricta = v;
    }

    public Map<Integer, String> getCorrecciones() {
        return Map.copyOf(correcciones);
    }

    public VerificacionSemana getVerificacion(LocalDate corte) {
        return verificaciones.get(corte);
    }

    public AuditorSemanal.Resultado getAuditoria() {
        return auditoria;
    }

    public Map<String, Integer> getSaludPrevia() {
        return saludPrevia;
    }

    public ResultadoFaseo getResultado() {
        return resultado;
    }

    public VistaPersonaFecha.Resultado getCalendario() {
        return calendario;
    }

    public byte[] getExcelExportado() {
        return excelExportado;
    }

    public Path getRutaBd() {
        return rutaBd;
    }

    public Path getRutaApu() {
        return rutaApu;
    }
}
