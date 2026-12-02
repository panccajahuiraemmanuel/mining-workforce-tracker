package tareofaseo.exportacion;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.FrenteApu;
import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.dashboard.PaletaFaseos;
import tareofaseo.dashboard.ValorEtiquetado;
import tareofaseo.excel.EditorLibroExcel;
import tareofaseo.excel.EstiloCelda;
import tareofaseo.excel.EstiloCelda.Fuente;
import tareofaseo.excel.HojaNueva;
import tareofaseo.excel.HojaNueva.FormatoCondicional;
import tareofaseo.excel.PaqueteXlsx;
import tareofaseo.modelo.Mensaje;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

/**
 * Escribe el dashboard dentro del Excel exportado, en tres hojas:
 * <ul>
 *   <li><b>Dashboard</b>: tablero nativo de Excel (tarjetas, frentes con semáforo, barras de datos y mapa de calor),
 *       editable y filtrable como cualquier hoja.</li>
 *   <li><b>Dashboard_Visual</b>: las vistas del sistema como imágenes, tal cual se ven en pantalla.</li>
 *   <li><b>Historial_Personal</b>: una fila por trabajador y una columna por día con el faseo coloreado.</li>
 * </ul>
 */
final class HojasDashboard {

    private static final String INDIGO = "4338CA";
    private static final String INDIGO_OSCURO = "312E81";
    private static final String INDIGO_SUAVE = "EEF2FF";
    private static final String GRIS_SUAVE = "F8FAFC";
    private static final String BORDE_GRIS = "E2E8F0";
    private static final DateTimeFormatter DDMM = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DDMM_AA = DateTimeFormatter.ofPattern("dd/MM/yy");

    private final DatosDashboard d;
    private final Map<String, byte[]> imagenes;

    HojasDashboard(DatosDashboard d, Map<String, byte[]> imagenes) {
        this.d = d;
        this.imagenes = imagenes;
    }

    /** Hojas de versiones anteriores que la nueva Historial_Personal reemplaza (si el archivo ya se exportó antes). */
    private static final List<String> HOJAS_REEMPLAZADAS = List.of("Historial_Diario_Personal");

    void escribir(EditorLibroExcel ed) throws IOException {
        for (String vieja : HOJAS_REEMPLAZADAS) {
            if (ed.tieneHoja(vieja)) {
                ed.eliminarHoja(vieja);
            }
        }
        reemplazar(ed, tablero());
        if (!imagenes.isEmpty()) {
            reemplazar(ed, visual());
        }
        if (!d.getPersonal().isEmpty()) {
            reemplazar(ed, historial());
        }
    }

    private static void reemplazar(EditorLibroExcel ed, HojaNueva h) throws IOException {
        HojasOriginales.verificarNueva(h.getNombre());
        if (ed.tieneHoja(h.getNombre())) {
            ed.eliminarHoja(h.getNombre());
        }
        ed.agregarHoja(h);
    }

    // ------------------------------------------------------------------ hoja Dashboard

    private HojaNueva tablero() {
        HojaNueva h = new HojaNueva("Dashboard");
        h.setSinCuadricula(true);
        h.setColorPestana(INDIGO);
        h.setActiva(true);
        h.setImprimirAjustado(false);
        h.setAncho(1, 2);
        h.setAncho(2, 34);
        for (int c = 3; c <= 13; c++) {
            h.setAncho(c, 12.5);
        }
        encabezado(h, "Dashboard del corte " + d.getCorteTexto(), d.getPeriodoTexto() + "  ·  generado "
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + "  ·  Sistema de Control de Tareo y Faseo", 13);
        int fila = tarjetas(h, 5);
        fila = frentes(h, fila + 1);
        fila = hhPorFaseo(h, fila + 1);
        fila = mapaCalor(h, fila + 1);
        fila = revisar(h, fila + 1);
        conclusiones(h, fila + 1);
        return h;
    }

    private static void encabezado(HojaNueva h, String titulo, String subtitulo, int ultimaCol) {
        String fin = PaqueteXlsx.numeroAColumna(ultimaCol);
        h.poner(2, 2, titulo, EstiloCelda.de(Fuente.TITULO, null, "left"));
        h.combinar("B2:" + fin + "2");
        h.setAlto(2, 30);
        h.poner(3, 2, subtitulo, EstiloCelda.de(Fuente.SUAVE, null, "left"));
        h.combinar("B3:" + fin + "3");
        for (int c = 2; c <= ultimaCol; c++) { // franja índigo bajo el título
            h.poner(4, c, null, EstiloCelda.soloRelleno(INDIGO));
        }
        h.setAlto(4, 4);
    }

    private int tarjetas(HojaNueva h, int fila) {
        String[][] kpis = {
            {"HH DEL CORTE", fmt(d.getHhCorte(), 1), d.getTrabajadores() + " trabajadores"},
            {"REGISTROS", fmt(d.getRegistros(), 0), d.getCortes() + " cortes en la BD"},
            {"FILAS FASEADAS", d.getFilasFaseadas() < 0 ? "—" : fmt(d.getFilasFaseadas(), 0), d.getFilasPorFasear() + " estaban por fasear"},
            {"CONFIANZA MEDIA", Double.isNaN(d.getConfianzaMedia()) ? "—" : fmt(d.getConfianzaMedia() * 100, 0) + "%", d.getNPorRevisar() + " por revisar"},
            {"ACIERTO DE LA RED", Double.isNaN(d.getAciertoRed()) ? "—" : fmt(d.getAciertoRed() * 100, 1) + "%",
                d.isRedValidada() ? "validado en semanas no vistas" : "sin validación"},
            {"ANOMALÍAS", fmt(d.getAnomalias(), 0), d.getCorrecciones() + " correcciones aplicadas"},
        };
        // columnas: B (1 tarjeta), C:D, E:F, G:H, I:J, K:M → mismas proporciones visuales
        int[][] rangos = {{2, 2}, {3, 4}, {5, 6}, {7, 8}, {9, 10}, {11, 13}};
        for (int i = 0; i < kpis.length; i++) {
            boolean destacada = i == 0;
            String relleno = destacada ? INDIGO_OSCURO : INDIGO_SUAVE;
            int c0 = rangos[i][0];
            int c1 = rangos[i][1];
            for (int c = c0; c <= c1; c++) {
                for (int f = fila; f <= fila + 2; f++) {
                    h.poner(f, c, null, EstiloCelda.soloRelleno(relleno));
                }
            }
            h.poner(fila, c0, kpis[i][0], EstiloCelda.de(destacada ? Fuente.ETIQUETA_KPI_BLANCA : Fuente.ETIQUETA_KPI, relleno, "left"));
            h.poner(fila + 1, c0, kpis[i][1], EstiloCelda.de(destacada ? Fuente.KPI_BLANCO : Fuente.KPI, relleno, "left"));
            h.poner(fila + 2, c0, kpis[i][2], EstiloCelda.de(destacada ? Fuente.ETIQUETA_KPI_BLANCA : Fuente.SUAVE, relleno, "left"));
            if (c1 > c0) {
                for (int f = fila; f <= fila + 2; f++) {
                    h.combinar(rango(f, c0, f, c1));
                }
            }
        }
        h.setAlto(fila, 18);
        h.setAlto(fila + 1, 34);
        h.setAlto(fila + 2, 18);
        return fila + 3;
    }

    private static int seccion(HojaNueva h, int fila, String titulo, String nota) {
        h.poner(fila, 2, titulo, EstiloCelda.de(Fuente.SECCION, null, "left"));
        if (nota != null) {
            h.poner(fila, 3, nota, EstiloCelda.de(Fuente.SUAVE, null, "left"));
            h.combinar(rango(fila, 3, fila, 13));
        }
        h.setAlto(fila, 22);
        return fila + 1;
    }

    private static void cabecera(HojaNueva h, int fila, List<String> cols, int desde) {
        for (int i = 0; i < cols.size(); i++) {
            h.poner(fila, desde + i, cols.get(i), new EstiloCelda(INDIGO, null, Fuente.CABECERA_BLANCA, true, i == 0 ? "left" : "center"));
        }
        h.setAlto(fila, 20);
    }

    private int frentes(HojaNueva h, int fila) {
        fila = seccion(h, fila, "Frentes civiles vs APU", "Semáforo: verde dentro de la meta (+20%), ámbar hasta el doble, rojo por encima");
        if (d.getFrentes().isEmpty()) {
            h.poner(fila, 2, "Todavía no hay faseo con APU: ejecuta la red neuronal para ver los frentes.", EstiloCelda.de(Fuente.SUAVE, null, "left"));
            return fila + 1;
        }
        cabecera(h, fila, List.of("Frente", "Metrado", "Unidad", "HH reales", "HH meta APU", "Veces APU", "HH corte ant.", "Personas", "Estado"), 2);
        int primera = fila + 1;
        for (FrenteApu f : d.getFrentes()) {
            fila++;
            EstiloCelda base = new EstiloCelda(null, null, Fuente.TEXTO, true, "center");
            h.poner(fila, 2, f.faseo(), base.conFuente(Fuente.TEXTO_NEGRITA).conAlineacion("left"));
            h.poner(fila, 3, f.metrado(), base.conFormato("#,##0.0"));
            h.poner(fila, 4, f.unidad(), base);
            h.poner(fila, 5, f.hhReales(), base.conFormato("#,##0.0"));
            h.poner(fila, 6, f.hhApu(), base.conFormato("#,##0.0"));
            h.poner(fila, 7, Double.isNaN(f.veces()) ? null : f.veces(), base.conFormato("0.00\"×\""));
            h.poner(fila, 8, f.hhAnterior(), base.conFormato("#,##0.0"));
            h.poner(fila, 9, (double) f.personas(), base.conFormato("0"));
            FrenteApu.Semaforo s = f.semaforo();
            h.poner(fila, 10, switch (s) {
                case VERDE -> "En meta";
                case AMBAR -> "Atención";
                case ROJO -> "Excedido";
            }, new EstiloCelda(s.getColor(), null, Fuente.CABECERA_BLANCA, true, "center"));
        }
        h.agregarFormatoCondicional(new FormatoCondicional(rango(primera, 5, fila, 5), FormatoCondicional.Tipo.BARRA_DATOS, null, "818CF8"));
        return fila + 1;
    }

    private int hhPorFaseo(HojaNueva h, int fila) {
        fila = seccion(h, fila, "HH por faseo", "Corte " + d.getCorteTexto()
                + (d.getCorteAnteriorTexto().isEmpty() ? "" : " comparado con el corte " + d.getCorteAnteriorTexto()));
        cabecera(h, fila, List.of("Faseo", "Código", "HH corte", "% del corte", "HH anterior", "Variación"), 2);
        int primera = fila + 1;
        double total = Math.max(1e-9, d.getHhCorte());
        for (ValorEtiquetado v : d.getHhPorFaseo()) {
            fila++;
            EstiloCelda base = new EstiloCelda(null, null, Fuente.TEXTO, true, "center");
            h.poner(fila, 2, v.etiqueta(), base.conAlineacion("left"));
            h.poner(fila, 3, PaletaFaseos.codigo(v.etiqueta()), new EstiloCelda(PaletaFaseos.color(v.etiqueta()), null, Fuente.CHICA_BLANCA, true, "center"));
            h.poner(fila, 4, v.valor(), base.conFormato("#,##0.0"));
            h.poner(fila, 5, v.valor() / total, base.conFormato("0.0%"));
            Double ant = d.getHhPorFaseoAnterior().get(v.etiqueta());
            h.poner(fila, 6, ant, base.conFormato("#,##0.0"));
            h.poner(fila, 7, ant == null || ant == 0 ? null : (v.valor() - ant) / ant, base.conFormato("+0.0%;-0.0%;0.0%"));
        }
        if (fila >= primera) {
            h.agregarFormatoCondicional(new FormatoCondicional(rango(primera, 4, fila, 4), FormatoCondicional.Tipo.BARRA_DATOS, null, "6366F1"));
            h.agregarFormatoCondicional(new FormatoCondicional(rango(primera, 7, fila, 7), FormatoCondicional.Tipo.ESCALA_COLOR, "D1FAE5", "FFE4E6"));
        }
        return fila + 1;
    }

    private int mapaCalor(HojaNueva h, int fila) {
        DatosDashboard.MapaCalor m = d.getMapaCalor();
        if (m.filas().isEmpty()) {
            return fila;
        }
        fila = seccion(h, fila, "Mapa de calor · HH por faseo y día", "Más oscuro = más horas en ese frente ese día");
        List<String> cols = new java.util.ArrayList<>();
        cols.add("Faseo");
        cols.addAll(m.columnas());
        cols.add("Total");
        cabecera(h, fila, cols, 2);
        int primera = fila + 1;
        for (int i = 0; i < m.filas().size(); i++) {
            fila++;
            h.poner(fila, 2, m.filas().get(i), new EstiloCelda(null, null, Fuente.TEXTO, true, "left"));
            double tot = 0;
            for (int j = 0; j < m.columnas().size(); j++) {
                double v = m.valores()[i][j];
                tot += v;
                h.poner(fila, 3 + j, v == 0 ? null : v, new EstiloCelda(null, "#,##0", Fuente.TEXTO, true, "center"));
            }
            h.poner(fila, 3 + m.columnas().size(), tot, new EstiloCelda(GRIS_SUAVE, "#,##0.0", Fuente.TEXTO_NEGRITA, true, "center"));
        }
        h.agregarFormatoCondicional(new FormatoCondicional(rango(primera, 3, fila, 2 + m.columnas().size()),
                FormatoCondicional.Tipo.ESCALA_COLOR, "EEF2FF", "6366F1"));
        return fila + 1;
    }

    private int revisar(HojaNueva h, int fila) {
        if (d.getRevisar().isEmpty()) {
            return fila;
        }
        fila = seccion(h, fila, "Decisiones para revisar", "Las de menor confianza de la red: conviene mirarlas antes de cerrar el corte");
        cabecera(h, fila, List.of("Trabajador", "DNI", "Puesto", "", "Faseo decidido", "", "", "Confianza"), 2);
        h.combinar(rango(fila, 4, fila, 5));
        h.combinar(rango(fila, 6, fila, 8));
        int primera = fila + 1;
        for (DatosDashboard.PorRevisar r : d.getRevisar()) {
            fila++;
            EstiloCelda base = new EstiloCelda(null, null, Fuente.TEXTO, true, "left");
            h.poner(fila, 2, r.nombre(), base.conFuente(Fuente.TEXTO_NEGRITA));
            h.poner(fila, 3, r.dni(), base.conAlineacion("center"));
            h.poner(fila, 4, r.puesto(), base);
            h.poner(fila, 5, null, base);
            h.combinar(rango(fila, 4, fila, 5));
            h.poner(fila, 6, r.faseo(), base);
            h.poner(fila, 7, null, base);
            h.poner(fila, 8, null, base);
            h.combinar(rango(fila, 6, fila, 8));
            h.poner(fila, 9, r.confianza(), base.conFormato("0%").conAlineacion("center"));
        }
        h.agregarFormatoCondicional(new FormatoCondicional(rango(primera, 9, fila, 9), FormatoCondicional.Tipo.ESCALA_COLOR, "FECDD3", "D1FAE5"));
        return fila + 1;
    }

    private void conclusiones(HojaNueva h, int fila) {
        if (d.getConclusiones().isEmpty()) {
            return;
        }
        fila = seccion(h, fila, "Conclusiones del asistente", null);
        for (Mensaje m : d.getConclusiones()) {
            String color = m.nivel().getColor().replace("#", "").toUpperCase();
            h.poner(fila, 2, tareofaseo.util.Texto.sinHtml(m.texto()), new EstiloCelda(GRIS_SUAVE, null, Fuente.TEXTO_NEGRITA, false, "left|wrap"));
            h.poner(fila, 1, null, EstiloCelda.soloRelleno(color.length() == 6 ? color : INDIGO));
            h.combinar(rango(fila, 2, fila, 13));
            h.setAlto(fila, 30);
            fila++;
        }
    }

    // ------------------------------------------------------------------ hoja Dashboard_Visual

    private HojaNueva visual() {
        HojaNueva h = new HojaNueva("Dashboard_Visual");
        h.setSinCuadricula(true);
        h.setColorPestana("6366F1");
        h.setImprimirAjustado(false);
        h.setAncho(1, 2);
        encabezado(h, "Dashboard visual · corte " + d.getCorteTexto(), "Las cuatro vistas del sistema tal como se ven en pantalla", 18);
        int fila = 6;
        for (Map.Entry<String, byte[]> e : imagenes.entrySet()) {
            h.poner(fila, 2, e.getKey(), EstiloCelda.de(Fuente.SECCION, null, "left"));
            h.setAlto(fila, 22);
            int[] tam = tamanio(e.getValue());
            int ancho = tam[1] > tam[0] ? 640 : 1100; // la hoja A4 (vertical) más angosta
            int alto = (int) Math.round(ancho * (double) tam[1] / Math.max(1, tam[0]));
            h.agregarImagen(new HojaNueva.Imagen(e.getValue(), fila + 1, 2, ancho, alto, e.getKey()));
            int filas = (int) Math.ceil(alto / 20.0) + 2;
            for (int f = fila + 1; f <= fila + filas; f++) {
                h.setAlto(f, 15); // 15 pt = 20 px: así el alto es igual en Excel y en LibreOffice
            }
            fila += filas + 2;
        }
        return h;
    }

    private static int[] tamanio(byte[] png) {
        try {
            BufferedImage im = ImageIO.read(new ByteArrayInputStream(png));
            return im == null ? new int[]{1600, 1000} : new int[]{im.getWidth(), im.getHeight()};
        } catch (IOException e) {
            return new int[]{1600, 1000};
        }
    }

    // ------------------------------------------------------------------ hoja Historial_Personal

    private HojaNueva historial() {
        HojaNueva h = new HojaNueva("Historial_Personal");
        h.setColorPestana("0F766E");
        h.setImprimirAjustado(true);
        h.setSinCuadricula(true);
        List<LocalDate> dias = d.getDiasHistorial();
        String[] info = {"DNI", "Apellidos y nombres", "Puesto", "Categoría", "Faseo principal", "% días", "HH corte", "Costo corte",
            "Días trabajados", "Saltos", "Faseo decidido", "Confianza"};
        int c0 = info.length + 1;
        int ultima = info.length + dias.size();
        encabezado(h, "Historial del personal · " + (dias.size() / 7) + " semanas (desde el " + dias.get(0).format(DDMM_AA) + ")",
                "Cada celda es un día con el faseo que más horas tuvo. Corte de trabajo " + d.getCorteTexto()
                        + ". Leyenda de códigos al final.", Math.min(ultima, 30));
        int filaSem = 6;
        int filaCab = 7;
        // fila de semanas (combinada cada 7 días)
        for (int i = 0; i < dias.size(); i += 7) {
            int a = c0 + i;
            int b = Math.min(c0 + i + 6, ultima);
            h.poner(filaSem, a, "Semana al " + dias.get(Math.min(i + 6, dias.size() - 1)).format(DDMM),
                    new EstiloCelda(i / 7 % 2 == 0 ? INDIGO_OSCURO : INDIGO, null, Fuente.CHICA_BLANCA, true, "center"));
            for (int c = a + 1; c <= b; c++) {
                h.poner(filaSem, c, null, new EstiloCelda(i / 7 % 2 == 0 ? INDIGO_OSCURO : INDIGO, null, Fuente.CHICA_BLANCA, true, null));
            }
            h.combinar(rango(filaSem, a, filaSem, b));
        }
        for (int i = 0; i < info.length; i++) {
            h.poner(filaCab, i + 1, info[i], new EstiloCelda(INDIGO, null, Fuente.CABECERA_BLANCA, true, i == 1 ? "left" : "center"));
        }
        String[] letras = {"L", "M", "X", "J", "V", "S", "D"};
        for (int j = 0; j < dias.size(); j++) {
            LocalDate dia = dias.get(j);
            h.poner(filaCab, c0 + j, letras[dia.getDayOfWeek().getValue() - 1] + dia.getDayOfMonth(),
                    new EstiloCelda("E0E7FF", null, Fuente.TEXTO_NEGRITA, true, "center"));
            h.setAncho(c0 + j, 4.6);
        }
        h.setAlto(filaCab, 20);
        double[] anchos = {11, 34, 26, 12, 30, 8, 9, 11, 10, 8, 30, 10};
        for (int i = 0; i < anchos.length; i++) {
            h.setAncho(i + 1, anchos[i]);
        }
        int fila = filaCab;
        for (HistorialTrabajador t : d.getPersonal()) {
            fila++;
            String zebra = fila % 2 == 0 ? GRIS_SUAVE : null;
            EstiloCelda base = new EstiloCelda(zebra, null, Fuente.TEXTO, true, "center");
            h.poner(fila, 1, t.getDni(), base);
            h.poner(fila, 2, t.getNombre(), base.conFuente(Fuente.TEXTO_NEGRITA).conAlineacion("left"));
            h.poner(fila, 3, t.getPuesto(), base.conAlineacion("left"));
            h.poner(fila, 4, t.getCategoria(), base);
            h.poner(fila, 5, t.getFaseoPrincipal(), base.conAlineacion("left"));
            h.poner(fila, 6, t.getPctPrincipal() / 100, base.conFormato("0%"));
            h.poner(fila, 7, t.getHhCorte(), base.conFormato("#,##0.0"));
            h.poner(fila, 8, t.getCostoCorte(), base.conFormato("#,##0.00"));
            h.poner(fila, 9, (double) t.diasEnVentana(), base.conFormato("0"));
            int saltos = t.saltos();
            h.poner(fila, 10, (double) saltos, saltos == 0 ? base.conFormato("0")
                    : new EstiloCelda(saltos > 2 ? "FFE4E6" : "FEF3C7", "0", saltos > 2 ? Fuente.ROJA_NEGRITA : Fuente.AMBAR_NEGRITA, true, "center"));
            h.poner(fila, 11, t.getFaseoDecidido(), base.conAlineacion("left"));
            h.poner(fila, 12, Double.isNaN(t.getConfianza()) ? null : t.getConfianza(), base.conFormato("0%"));
            for (int j = 0; j < dias.size(); j++) {
                String f = t.getFaseoPorDia().get(dias.get(j));
                if (f == null) {
                    h.poner(fila, c0 + j, null, new EstiloCelda(zebra, null, Fuente.SUAVE, true, null));
                } else if ("(sin faseo)".equals(f)) {
                    h.poner(fila, c0 + j, "?", new EstiloCelda("FDE68A", null, Fuente.TEXTO_NEGRITA, true, "center"));
                } else {
                    h.poner(fila, c0 + j, PaletaFaseos.codigo(f), new EstiloCelda(PaletaFaseos.color(f), null, Fuente.CHICA_BLANCA, true, "center"));
                }
            }
        }
        if (fila > filaCab) {
            h.agregarFormatoCondicional(new FormatoCondicional(rango(filaCab + 1, 12, fila, 12), FormatoCondicional.Tipo.ESCALA_COLOR, "FECDD3", "D1FAE5"));
            h.agregarFormatoCondicional(new FormatoCondicional(rango(filaCab + 1, 7, fila, 7), FormatoCondicional.Tipo.BARRA_DATOS, null, "2DD4BF"));
            h.setAutoFiltro(rango(filaCab, 1, fila, ultima));
        }
        h.congelar(filaCab, 2);
        h.poner(fila + 2, 2, "Saltos: cambios de faseo entre días trabajados seguidos en todo el historial (ámbar 1–2, rojo 3 o más).",
                EstiloCelda.de(Fuente.SUAVE, null, "left"));
        fila += 1;
        // leyenda
        fila += 2;
        h.poner(fila, 2, "Leyenda de códigos", EstiloCelda.de(Fuente.SECCION, null, "left"));
        for (Map.Entry<String, String> e : PaletaFaseos.leyenda().entrySet()) {
            fila++;
            h.poner(fila, 1, e.getKey(), new EstiloCelda(PaletaFaseos.color(e.getValue()), null, Fuente.CHICA_BLANCA, true, "center"));
            h.poner(fila, 2, e.getValue(), EstiloCelda.de(Fuente.TEXTO, null, "left"));
        }
        fila++;
        h.poner(fila, 1, "?", new EstiloCelda("FDE68A", null, Fuente.TEXTO_NEGRITA, true, "center"));
        h.poner(fila, 2, "Día con faseo vacío (por fasear)", EstiloCelda.de(Fuente.TEXTO, null, "left"));
        return h;
    }

    // ------------------------------------------------------------------ utilidades

    private static String rango(int f0, int c0, int f1, int c1) {
        return PaqueteXlsx.numeroAColumna(c0) + f0 + ":" + PaqueteXlsx.numeroAColumna(c1) + f1;
    }

    private static String fmt(double v, int dec) {
        return tareofaseo.util.Texto.miles(v, dec);
    }
}
