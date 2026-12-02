package tareofaseo.exportacion;

import tareofaseo.excel.EditorLibroExcel;
import tareofaseo.excel.EstiloCelda;
import tareofaseo.excel.EstiloCelda.Fuente;
import tareofaseo.excel.HojaExcel;
import tareofaseo.excel.HojaNueva;
import tareofaseo.excel.LibroExcel;
import tareofaseo.excel.PaqueteXlsx;
import tareofaseo.dashboard.PaletaFaseos;
import tareofaseo.modelo.Catalogo;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * exportar_excel_completo: escribe en el Excel original los faseos decididos (amarillo / naranja),
 * marca las inducciones pendientes, corrige FECHA CORTE y agrega las hojas de análisis.
 * Los comentarios de celda de openpyxl se reemplazan por la hoja «Notas_Sistema».
 */
public class ExportadorExcel {

    private static final String VERDE = "E2EFDA";
    private static final Set<String> COLS_NUMERICAS = Set.of("Suma de HH", "Suma de COSTO", "HH", "Δ HH", "HH Sem.", "HH Semana",
            "HH Objetivo", "HH Asignadas", "Brecha HH", "Total HH", "Total COSTO", "COSTO");
    private static final Set<String> COLS_TOTAL = Set.of("Suma de HH", "Suma de COSTO", "Completados (Amarillos)", "HH");

    private static final EstiloCelda AMARILLO = new EstiloCelda(Catalogo.AMARILLO_EXCEL, null, Fuente.APTOS_11, false, null);
    private static final EstiloCelda NARANJA = new EstiloCelda(Catalogo.NARANJA_EXCEL, null, Fuente.APTOS_11, false, null);

    /** Nota que en Python era un comentario de celda. */
    private record Nota(String hoja, String celda, String texto) {
    }

    public byte[] exportar(byte[] original, ContenidoExportacion c) throws IOException {
        LibroExcel lector = new LibroExcel(original);
        EditorLibroExcel ed = new EditorLibroExcel(original);
        ed.activarRecalculoAlAbrir();
        String hojaBd = lector.tieneHoja("BD") ? "BD" : lector.getNombresHojas().get(0);
        HojaExcel ws = lector.hoja(hojaBd);
        Map<String, Integer> headers = new HashMap<>();
        for (int ci = ws.getMaxColumna(); ci >= 1; ci--) {
            headers.put(Texto.aTexto(ws.valor(1, ci)).trim().toUpperCase(), ci);
        }
        int colFaseo = headers.getOrDefault("FASEO MO", 13);
        Integer colId = headers.get("ID FASEO MO");
        Integer colFc = headers.get("FECHA CORTE");
        List<Nota> notas = new ArrayList<>();
        Map<Integer, String> dec = c.getDecisiones();
        Set<Integer> naranja = c.getFilasNaranja();

        for (Map.Entry<Integer, String> e : dec.entrySet()) {
            int fila = e.getKey();
            String f = e.getValue();
            boolean esInd = naranja.contains(fila);
            ed.editarCelda(hojaBd, fila, colFaseo, f, esInd ? NARANJA : AMARILLO);
            if (esInd) {
                notas.add(new Nota(hojaBd, ref(fila, colFaseo), Catalogo.INDUCCION.equals(f)
                        ? "Etiqueta ANTAUTA: siempre «MO. Induccion personal» (regla obligatoria, corregido por el sistema)."
                        : "Era «MO. Induccion personal» en turno de mina. Corregido a «" + f + "» por el sistema."));
            }
            if (colId != null) {
                EstiloCelda est = esInd ? EstiloCelda.soloRelleno(Catalogo.NARANJA_EXCEL) : null;
                if (!ws.tieneFormula(fila, colId)) {
                    ed.editarCelda(hojaBd, fila, colId, (double) Catalogo.ID_FASEO.getOrDefault(f, 107), est);
                } else if (est != null) {
                    ed.pintarCelda(hojaBd, fila, colId, est);
                }
            }
        }
        int nPend = 0;
        for (Map.Entry<Integer, String> e : c.getPendientesNaranja().entrySet()) {
            if (dec.containsKey(e.getKey())) {
                continue;
            }
            nPend++;
            ed.pintarCelda(hojaBd, e.getKey(), colFaseo, EstiloCelda.soloRelleno(Catalogo.NARANJA_SUAVE_EXCEL));
            notas.add(new Nota(hojaBd, ref(e.getKey(), colFaseo), Catalogo.INDUCCION.equals(e.getValue())
                    ? "Etiqueta ANTAUTA: debería ser «MO. Induccion personal» (pendiente de aplicar en el sistema)."
                    : "Inducción en turno de mina: debería cambiar a «" + e.getValue() + "» (pendiente de aplicar en el sistema)."));
        }
        if (colFc != null) {
            for (Map.Entry<Integer, LocalDate> e : c.getCortesFix().entrySet()) {
                if (ws.tieneFormula(e.getKey(), colFc)) {
                    continue; // es fórmula: se recalcula sola al abrir
                }
                ed.editarCelda(hojaBd, e.getKey(), colFc, e.getValue(), new EstiloCelda(Catalogo.AMARILLO_EXCEL, "d/mm/yy", Fuente.CONSERVAR, false, null));
            }
        }

        for (Map.Entry<String, Tabla> h : c.getHojas().entrySet()) {
            escribirHoja(ed, h.getKey(), h.getValue(), c.conTotal(h.getKey()));
        }
        escribirLeyenda(ed, (int) dec.keySet().stream().filter(naranja::contains).count(), nPend,
                (int) dec.keySet().stream().filter(x -> !naranja.contains(x)).count());
        escribirNotas(ed, notas);
        if (c.getDashboard() != null && c.getDashboard().isConDatos()) {
            new HojasDashboard(c.getDashboard(), c.getImagenesDashboard()).escribir(ed);
        }
        return ed.guardar();
    }

    private static String ref(int fila, int col) {
        return PaqueteXlsx.numeroAColumna(col) + fila;
    }

    /** Subtítulo de cada hoja que agrega el sistema. */
    private static final Map<String, String> DESCRIPCIONES = Map.ofEntries(
            Map.entry("Resumen_Corte", "Horas-hombre y costo por faseo del corte trabajado"),
            Map.entry("Auditoria_Historial_DNI", "Cada decisión del faseo comparada con el historial del trabajador"),
            Map.entry("Calendario_Semanal", "Qué hizo cada persona cada día de la semana del corte"),
            Map.entry("Comparativa_Cortes", "Variación de horas-hombre entre el corte trabajado y los anteriores"),
            Map.entry("Razonamiento_Faseo", "Por qué la red neuronal eligió cada faseo y con qué confianza"),
            Map.entry("Cobertura_Metas", "Horas asignadas frente a las metas del APU"),
            Map.entry("Balance_Cuadrilla", "Reasignaciones para equilibrar la cuadrilla según las semanas reales"),
            Map.entry("Correcciones_Induccion_Mina", "Reglas obligatorias de inducción ANTAUTA / MINA aplicadas"),
            Map.entry("Correcciones_Auditoria", "Propuestas de la auditoría semanal que se aceptaron"),
            Map.entry("Correcciones_Fecha_Corte", "Filas con FECHA CORTE corregida"),
            Map.entry("Verificacion_Semanas", "Semanas revisadas y su resultado"));

    private static String descripcion(String hoja) {
        return DESCRIPCIONES.entrySet().stream().filter(e -> hoja.startsWith(e.getKey())).map(Map.Entry::getValue).findFirst()
                .orElse("Hoja generada por el sistema");
    }

    private static String colorPestana(String hoja) {
        return hoja.startsWith("Correcciones") || hoja.startsWith("Verificacion") ? "F59E0B" : "6366F1";
    }

    private void escribirHoja(EditorLibroExcel ed, String titulo, Tabla t, boolean conTotal) throws IOException {
        String nombre = titulo.length() > 31 ? titulo.substring(0, 31) : titulo;
        HojasOriginales.verificarNueva(nombre);
        if (ed.tieneHoja(nombre)) {
            ed.eliminarHoja(nombre);
        }
        HojaNueva ws = new HojaNueva(nombre);
        List<String> cols = t.getColumnas();
        int f0 = DisenoHoja.FILA_CABECERA;
        DisenoHoja d = new DisenoHoja(ws)
                .titulo(nombre.replace('_', ' '), descripcion(nombre) + "  ·  " + t.tamanio() + " filas", 1, cols.size())
                .colorPestana(colorPestana(nombre))
                .cabecera(f0, cols, 1);
        int iTipo = cols.indexOf("Tipo");
        int ri = f0 + 1;
        for (Map<String, Object> fila : t.getFilas()) {
            boolean esInd = iTipo >= 0 && Texto.normalizar(fila.get("Tipo")).contains("INDUCC");
            for (int ci = 1; ci <= cols.size(); ci++) {
                String cn = cols.get(ci - 1);
                Object v = fila.get(cn);
                ws.poner(ri, ci, v, estiloDato(DisenoHoja.celda(ri), cn, v, esInd));
            }
            ri++;
        }
        int n = t.tamanio();
        int ultima = f0 + n;
        if (conTotal) {
            int ft = ultima + 1;
            for (int ci = 1; ci <= cols.size(); ci++) {
                String cn = cols.get(ci - 1);
                Object v = null;
                EstiloCelda est = DisenoHoja.total();
                if (ci == 1) {
                    v = "Total general";
                } else if (COLS_TOTAL.contains(cn)) {
                    String l = PaqueteXlsx.numeroAColumna(ci);
                    v = new HojaNueva.Formula("SUM(" + l + (f0 + 1) + ":" + l + ultima + ")");
                    if (!"Completados (Amarillos)".equals(cn)) {
                        est = est.conFormato("#,##0.00").conAlineacion("right");
                    }
                }
                ws.poner(ft, ci, v, est);
            }
            ws.setAlto(ft, 20);
        }
        for (int ci = 1; ci <= cols.size(); ci++) {
            String cn = cols.get(ci - 1);
            ws.setAncho(ci, DisenoHoja.ancho(cn, t.getFilas().stream().map(f -> f.get(cn)).toList()));
            if (n > 1 && (cn.equals("Suma de HH") || cn.equals("HH") || cn.equals("HH Semana") || cn.equals("Total HH"))) {
                ws.agregarFormatoCondicional(new HojaNueva.FormatoCondicional(DisenoHoja.rango(f0 + 1, ci, ultima, ci),
                        HojaNueva.FormatoCondicional.Tipo.BARRA_DATOS, null, "818CF8"));
            } else if (n > 1 && cn.equals("Confianza")) {
                ws.agregarFormatoCondicional(new HojaNueva.FormatoCondicional(DisenoHoja.rango(f0 + 1, ci, ultima, ci),
                        HojaNueva.FormatoCondicional.Tipo.ESCALA_COLOR, "FECDD3", "D1FAE5"));
            }
        }
        if (n > 0) {
            ws.setAutoFiltro(DisenoHoja.rango(f0, 1, ultima, cols.size()));
        }
        ws.congelar(f0, cols.isEmpty() ? 0 : 1);
        ed.agregarHoja(d.hoja());
    }

    /** Estilo de una celda de datos según su columna y su valor. */
    private static EstiloCelda estiloDato(EstiloCelda est, String cn, Object v, boolean esInd) {
        if (cn.equals("Suma de HH") || cn.equals("Suma de COSTO")) {
            est = est.conFuente(Fuente.TEXTO_NEGRITA);
        }
        if ("FASEO MO".equals(cn)) {
            return est.conRelleno(VERDE);
        }
        if ("FASEO CORREGIDO".equals(cn) || ("FASEO PROPUESTO".equals(cn) && esInd)) {
            return est.conRelleno(Catalogo.NARANJA_EXCEL);
        }
        if (COLS_NUMERICAS.contains(cn)) {
            return est.conFormato("#,##0.00").conAlineacion("right");
        }
        if ("% Var".equals(cn)) {
            return est.conFormato("0.0\"%\"").conAlineacion("right");
        }
        if (v instanceof Number) {
            return est.conAlineacion("center");
        }
        String s = v == null ? "" : String.valueOf(v).trim();
        if (s.equals("OK") || s.equals("✅") || s.equalsIgnoreCase("Sí")) {
            return new EstiloCelda("D1FAE5", null, Fuente.VERDE_NEGRITA, true, "center");
        }
        if (s.equals("Revisar") || s.equals("Falla") || s.equals("❌")) {
            return new EstiloCelda("FFE4E6", null, Fuente.ROJA_NEGRITA, true, "center");
        }
        if (PaletaFaseos.esConocido(s)) {
            return est.conRelleno(PaletaFaseos.colorSuave(s));
        }
        return est;
    }

    private void escribirLeyenda(EditorLibroExcel ed, int nNaranja, int nPend, int nAmarillo) throws IOException {
        for (String vieja : List.of("Leyenda_DAVS", "Leyenda_Colores")) { // también borra la versión antigua
            if (ed.tieneHoja(vieja)) {
                ed.eliminarHoja(vieja);
            }
        }
        HojaNueva wl = new HojaNueva("Leyenda_Colores");
        DisenoHoja d = new DisenoHoja(wl).titulo("Leyenda de colores", "Qué significa cada color que el sistema pinta en la hoja BD", 1, 3)
                .colorPestana("64748B").cabecera(DisenoHoja.FILA_CABECERA, List.of("Color", "Significado", "Filas"), 1);
        Object[][] filas = {
            {Catalogo.NARANJA_EXCEL, "Regla de etiqueta corregida: MINA sacada de Inducción, o ANTAUTA puesta en Inducción", nNaranja},
            {Catalogo.NARANJA_SUAVE_EXCEL, "Regla de etiqueta incumplida (MINA en Inducción o ANTAUTA fuera de Inducción), pendiente (ver Notas_Sistema)", nPend},
            {Catalogo.AMARILLO_EXCEL, "Faseo completado o corregido por el sistema (resto de correcciones)", nAmarillo},
        };
        int r = DisenoHoja.FILA_CABECERA;
        for (Object[] f : filas) {
            r++;
            wl.poner(r, 1, "", new EstiloCelda((String) f[0], null, Fuente.TEXTO, true, null));
            wl.poner(r, 2, f[1], DisenoHoja.celda(r).conAlineacion("left|wrap"));
            wl.poner(r, 3, ((Integer) f[2]).doubleValue(), DisenoHoja.celda(r).conFormato("0").conFuente(Fuente.TEXTO_NEGRITA).conAlineacion("center"));
            wl.setAlto(r, 30);
        }
        wl.setAncho(1, 10);
        wl.setAncho(2, 90);
        wl.setAncho(3, 10);
        ed.agregarHoja(d.hoja());
    }

    private void escribirNotas(EditorLibroExcel ed, List<Nota> notas) throws IOException {
        for (String vieja : List.of("Notas_DAVS", "Notas_Sistema")) { // también borra la versión antigua
            if (ed.tieneHoja(vieja)) {
                ed.eliminarHoja(vieja);
            }
        }
        if (notas.isEmpty()) {
            return;
        }
        HojaNueva wn = new HojaNueva("Notas_Sistema");
        int f0 = DisenoHoja.FILA_CABECERA;
        DisenoHoja d = new DisenoHoja(wn).titulo("Notas del sistema", "Explicación de cada celda corregida o pendiente en la hoja BD  ·  "
                + notas.size() + " notas", 1, 3).colorPestana("64748B").cabecera(f0, List.of("Hoja", "Celda", "Nota"), 1);
        int r = f0;
        for (Nota n : notas) {
            r++;
            wn.poner(r, 1, n.hoja(), DisenoHoja.celda(r).conAlineacion("center"));
            wn.poner(r, 2, n.celda(), DisenoHoja.celda(r).conFuente(Fuente.TEXTO_NEGRITA).conAlineacion("center"));
            wn.poner(r, 3, n.texto(), DisenoHoja.celda(r).conAlineacion("left|wrap"));
        }
        wn.setAncho(1, 12);
        wn.setAncho(2, 10);
        wn.setAncho(3, 100);
        wn.setAutoFiltro(DisenoHoja.rango(f0, 1, r, 3));
        wn.congelar(f0, 0);
        ed.agregarHoja(d.hoja());
    }
}
