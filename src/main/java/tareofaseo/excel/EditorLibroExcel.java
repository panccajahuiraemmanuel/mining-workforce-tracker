package tareofaseo.excel;

import tareofaseo.util.Fechas;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Edita un .xlsx existente conservando todo lo demás (fórmulas, tablas dinámicas, formatos):
 * cambia celdas puntuales de una hoja, borra/crea hojas y fuerza el recálculo al abrir.
 */
public class EditorLibroExcel extends PaqueteXlsx {

    private static final Pattern FILA = Pattern.compile("<row\\b[^>]*?(/>|>)");
    private static final Pattern CELDA = Pattern.compile("<c\\b[^>]*?(?:/>|>.*?</c>)", Pattern.DOTALL);
    private static final Pattern ATR_R = Pattern.compile("\\br=\"([A-Z]*)(\\d+)\"");
    private static final Pattern ATR_S = Pattern.compile("\\bs=\"(\\d+)\"");
    private static final Pattern ATR_SPANS = Pattern.compile("\\s+spans=\"[^\"]*\"");

    private record Edicion(Object valor, EstiloCelda estilo) {
    }

    private final GestorEstilos estilos;
    private final Document workbook;
    private final Document relsWorkbook;
    private final Document tiposContenido;
    private final Map<String, TreeMap<Integer, TreeMap<Integer, Edicion>>> ediciones = new HashMap<>();
    private final List<HojaNueva> hojasNuevas = new ArrayList<>();
    private boolean recalcular;

    public EditorLibroExcel(byte[] contenido) throws IOException {
        super(contenido);
        this.estilos = new GestorEstilos(parsear(entradas.get("xl/styles.xml")));
        this.workbook = parsear(entradas.get("xl/workbook.xml"));
        this.relsWorkbook = parsear(entradas.get("xl/_rels/workbook.xml.rels"));
        this.tiposContenido = parsear(entradas.get("[Content_Types].xml"));
    }

    /** Programa el cambio de una celda (fila/col 1-based). estilo puede ser null para dejar el formato. */
    public void editarCelda(String hoja, int fila, int col, Object valor, EstiloCelda estilo) {
        ediciones.computeIfAbsent(hoja, k -> new TreeMap<>())
                .computeIfAbsent(fila, k -> new TreeMap<>())
                .put(col, new Edicion(valor, estilo));
    }

    /** Cambia solo el estilo de una celda conservando su valor actual. */
    public void pintarCelda(String hoja, int fila, int col, EstiloCelda estilo) {
        editarCelda(hoja, fila, col, MANTENER, estilo);
    }

    private static final Object MANTENER = new Object();

    public void eliminarHoja(String nombre) throws IOException {
        String ruta = hojas.remove(nombre);
        if (ruta == null) {
            return;
        }
        Element sheets = GestorEstilos.hijo(workbook.getDocumentElement(), "sheets");
        List<Element> lista = GestorEstilos.hijos(sheets, "sheet");
        int indice = -1;
        for (int i = 0; i < lista.size(); i++) {
            if (nombre.equals(lista.get(i).getAttribute("name"))) {
                indice = i;
                String rid = lista.get(i).getAttributeNS(NS_REL, "id");
                sheets.removeChild(lista.get(i));
                for (Element r : GestorEstilos.hijos(relsWorkbook.getDocumentElement(), "Relationship")) {
                    if (rid.equals(r.getAttribute("Id"))) {
                        relsWorkbook.getDocumentElement().removeChild(r);
                    }
                }
            }
        }
        ajustarNombresDefinidos(indice);
        quitarDibujos(ruta);
        entradas.remove(ruta);
        entradas.remove(ruta.replace("worksheets/", "worksheets/_rels/") + ".rels");
        quitarTipo("/" + ruta);
    }

    /** Borra los dibujos (e imágenes) de una hoja que se elimina, para no dejar partes huérfanas. */
    private void quitarDibujos(String rutaHoja) throws IOException {
        byte[] rels = entradas.get(rutaHoja.replace("worksheets/", "worksheets/_rels/") + ".rels");
        if (rels == null) {
            return;
        }
        Matcher m = Pattern.compile("Target=\"\\.\\./drawings/(drawing\\d+\\.xml)\"").matcher(texto(rels));
        while (m.find()) {
            String dibujo = "xl/drawings/" + m.group(1);
            byte[] relsDibujo = entradas.remove("xl/drawings/_rels/" + m.group(1) + ".rels");
            if (relsDibujo != null) {
                Matcher mi = Pattern.compile("Target=\"\\.\\./media/([^\"]+)\"").matcher(texto(relsDibujo));
                while (mi.find()) {
                    entradas.remove("xl/media/" + mi.group(1));
                }
            }
            entradas.remove(dibujo);
            quitarTipo("/" + dibujo);
        }
    }

    private void ajustarNombresDefinidos(int indiceBorrado) {
        Element dn = GestorEstilos.hijo(workbook.getDocumentElement(), "definedNames");
        if (dn == null || indiceBorrado < 0) {
            return;
        }
        for (Element d : GestorEstilos.hijos(dn, "definedName")) {
            if (!d.hasAttribute("localSheetId")) {
                continue;
            }
            int id = Integer.parseInt(d.getAttribute("localSheetId"));
            if (id == indiceBorrado) {
                dn.removeChild(d);
            } else if (id > indiceBorrado) {
                d.setAttribute("localSheetId", String.valueOf(id - 1));
            }
        }
        if (GestorEstilos.hijos(dn, "definedName").isEmpty()) {
            workbook.getDocumentElement().removeChild(dn);
        }
    }

    private void quitarTipo(String parte) {
        for (Element o : GestorEstilos.hijos(tiposContenido.getDocumentElement(), "Override")) {
            if (parte.equals(o.getAttribute("PartName"))) {
                tiposContenido.getDocumentElement().removeChild(o);
            }
        }
    }

    public void agregarHoja(HojaNueva hoja) {
        hojasNuevas.add(hoja);
    }

    /** Equivale a wb.calculation.fullCalcOnLoad = True. */
    public void activarRecalculoAlAbrir() {
        this.recalcular = true;
    }

    public byte[] guardar() throws IOException {
        for (Map.Entry<String, TreeMap<Integer, TreeMap<Integer, Edicion>>> e : ediciones.entrySet()) {
            String ruta = hojas.get(e.getKey());
            if (ruta != null && entradas.containsKey(ruta)) {
                String xml = texto(entradas.get(ruta));
                entradas.put(ruta, aplicarEdiciones(xml, e.getValue()).getBytes(StandardCharsets.UTF_8));
            }
        }
        for (HojaNueva h : hojasNuevas) {
            registrarHojaNueva(h);
        }
        if (recalcular) {
            configurarRecalculo();
        }
        quitarCadenaDeCalculo();
        entradas.put("xl/styles.xml", serializar(estilos.getDocumento()));
        entradas.put("xl/workbook.xml", serializar(workbook));
        entradas.put("xl/_rels/workbook.xml.rels", serializar(relsWorkbook));
        entradas.put("[Content_Types].xml", serializar(tiposContenido));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            byte[] ct = entradas.remove("[Content_Types].xml");
            LinkedHashMap<String, byte[]> orden = new LinkedHashMap<>();
            orden.put("[Content_Types].xml", ct);
            orden.putAll(entradas);
            entradas.put("[Content_Types].xml", ct);
            for (Map.Entry<String, byte[]> e : orden.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue());
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    // ------------------------------------------------------------------ edición de celdas existentes

    private String aplicarEdiciones(String xml, TreeMap<Integer, TreeMap<Integer, Edicion>> porFila) {
        StringBuilder out = new StringBuilder(xml.length() + porFila.size() * 120);
        TreeMap<Integer, TreeMap<Integer, Edicion>> pendientes = new TreeMap<>(porFila);
        Matcher m = FILA.matcher(xml);
        int pos = 0;
        int finSheetData = xml.indexOf("</sheetData>");
        while (m.find(pos)) {
            int ini = m.start();
            String apertura = m.group();
            Matcher mr = Pattern.compile("\\br=\"(\\d+)\"").matcher(apertura);
            int numFila = mr.find() ? Integer.parseInt(mr.group(1)) : -1;
            boolean autocerrada = apertura.endsWith("/>");
            int fin = autocerrada ? m.end() : xml.indexOf("</row>", m.end()) + "</row>".length();
            out.append(xml, pos, ini);
            // filas nuevas que van antes de esta
            while (!pendientes.isEmpty() && pendientes.firstKey() < numFila) {
                Map.Entry<Integer, TreeMap<Integer, Edicion>> nueva = pendientes.pollFirstEntry();
                out.append(filaNueva(nueva.getKey(), nueva.getValue()));
            }
            TreeMap<Integer, Edicion> cambios = pendientes.remove(numFila);
            if (cambios == null) {
                out.append(xml, ini, fin);
            } else {
                String contenido = autocerrada ? "" : xml.substring(m.end(), fin - "</row>".length());
                String abre = ATR_SPANS.matcher(autocerrada ? apertura.substring(0, apertura.length() - 2) + ">" : apertura).replaceAll("");
                out.append(abre).append(reescribirFila(numFila, contenido, cambios)).append("</row>");
            }
            pos = fin;
            if (finSheetData >= 0 && pos > finSheetData) {
                break;
            }
        }
        int cierre = xml.indexOf("</sheetData>", pos);
        if (cierre < 0) {
            out.append(xml.substring(pos));
            return out.toString();
        }
        out.append(xml, pos, cierre);
        for (Map.Entry<Integer, TreeMap<Integer, Edicion>> nueva : pendientes.entrySet()) {
            out.append(filaNueva(nueva.getKey(), nueva.getValue()));
        }
        out.append(xml.substring(cierre));
        return out.toString();
    }

    private String filaNueva(int fila, TreeMap<Integer, Edicion> cambios) {
        return "<row r=\"" + fila + "\">" + reescribirFila(fila, "", cambios) + "</row>";
    }

    private String reescribirFila(int fila, String contenido, TreeMap<Integer, Edicion> cambios) {
        TreeMap<Integer, String> celdas = new TreeMap<>();
        Matcher mc = CELDA.matcher(contenido);
        int implicita = 1;
        int ultimoFin = 0;
        StringBuilder resto = new StringBuilder();
        while (mc.find()) {
            resto.append(contenido, ultimoFin, mc.start());
            ultimoFin = mc.end();
            String c = mc.group();
            Matcher mr = ATR_R.matcher(c.substring(0, c.indexOf('>') + 1));
            int col = mr.find() ? columnaANumero(mr.group(1)) : implicita;
            implicita = col + 1;
            Edicion ed = cambios.get(col);
            if (ed == null) {
                celdas.put(col, c);
            } else {
                Matcher ms = ATR_S.matcher(c.substring(0, c.indexOf('>') + 1));
                int base = ms.find() ? Integer.parseInt(ms.group(1)) : 0;
                celdas.put(col, ed.valor() == MANTENER ? cambiarEstilo(c, base, ed.estilo()) : celda(fila, col, ed.valor(), base, ed.estilo()));
            }
        }
        resto.append(contenido.substring(ultimoFin));
        for (Map.Entry<Integer, Edicion> e : cambios.entrySet()) {
            if (!celdas.containsKey(e.getKey())) {
                Object v = e.getValue().valor() == MANTENER ? null : e.getValue().valor();
                celdas.put(e.getKey(), celda(fila, e.getKey(), v, 0, e.getValue().estilo()));
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String c : celdas.values()) {
            sb.append(c);
        }
        return sb.append(resto.toString().trim()).toString();
    }

    private String cambiarEstilo(String celdaXml, int base, EstiloCelda estilo) {
        if (estilo == null) {
            return celdaXml;
        }
        int nuevo = estilos.estilo(base, estilo);
        int finApertura = celdaXml.indexOf('>');
        String apertura = celdaXml.substring(0, finApertura + 1);
        String resto = celdaXml.substring(finApertura + 1);
        Matcher ms = ATR_S.matcher(apertura);
        if (ms.find()) {
            apertura = ms.replaceFirst("s=\"" + nuevo + "\"");
        } else {
            apertura = apertura.replaceFirst("^<c\\b", "<c s=\"" + nuevo + "\"");
        }
        return apertura + resto;
    }

    /** XML de una celda con su valor tipado. */
    private String celda(int fila, int col, Object valor, int xfBase, EstiloCelda estilo) {
        int s = estilo == null ? xfBase : estilos.estilo(xfBase, estilo);
        String ref = numeroAColumna(col) + fila;
        String atrS = s > 0 ? " s=\"" + s + "\"" : "";
        if (valor == null) {
            return "<c r=\"" + ref + "\"" + atrS + "/>";
        }
        if (valor instanceof HojaNueva.Formula f) {
            return "<c r=\"" + ref + "\"" + atrS + "><f>" + escapar(f.expresion()) + "</f></c>";
        }
        if (valor instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return "<c r=\"" + ref + "\"" + atrS + "/>";
            }
            return "<c r=\"" + ref + "\"" + atrS + "><v>" + numero(d) + "</v></c>";
        }
        if (valor instanceof Boolean b) {
            return "<c r=\"" + ref + "\"" + atrS + " t=\"b\"><v>" + (b ? 1 : 0) + "</v></c>";
        }
        if (valor instanceof LocalDate d) {
            return "<c r=\"" + ref + "\"" + atrS + "><v>" + numero(Fechas.aSerialExcel(d)) + "</v></c>";
        }
        if (valor instanceof LocalDateTime d) {
            return "<c r=\"" + ref + "\"" + atrS + "><v>" + numero(Fechas.aSerialExcel(d.toLocalDate())) + "</v></c>";
        }
        return "<c r=\"" + ref + "\"" + atrS + " t=\"inlineStr\"><is><t xml:space=\"preserve\">" + escapar(valor.toString()) + "</t></is></c>";
    }

    private static String numero(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    private static String escapar(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> {
                    if (ch >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ hojas nuevas

    private void registrarHojaNueva(HojaNueva h) throws IOException {
        eliminarHoja(h.getNombre());
        int n = 1;
        while (entradas.containsKey("xl/worksheets/sheet" + n + ".xml")) {
            n++;
        }
        String ruta = "xl/worksheets/sheet" + n + ".xml";
        entradas.put(ruta, xmlHoja(h).getBytes(StandardCharsets.UTF_8));

        String rid = "rIdTf" + n;
        Element rel = relsWorkbook.createElementNS(NS_PKG_REL, "Relationship");
        rel.setAttribute("Id", rid);
        rel.setAttribute("Type", "http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet");
        rel.setAttribute("Target", "worksheets/sheet" + n + ".xml");
        relsWorkbook.getDocumentElement().appendChild(rel);

        Element sheets = GestorEstilos.hijo(workbook.getDocumentElement(), "sheets");
        int maxId = 0;
        for (Element s : GestorEstilos.hijos(sheets, "sheet")) {
            maxId = Math.max(maxId, Integer.parseInt(s.getAttribute("sheetId")));
        }
        Element sheet = workbook.createElementNS(NS_MAIN, "sheet");
        sheet.setAttribute("name", h.getNombre());
        sheet.setAttribute("sheetId", String.valueOf(maxId + 1));
        sheet.setAttributeNS(NS_REL, "r:id", rid);
        sheets.appendChild(sheet);

        Element ov = tiposContenido.createElementNS("http://schemas.openxmlformats.org/package/2006/content-types", "Override");
        ov.setAttribute("PartName", "/" + ruta);
        ov.setAttribute("ContentType", "application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml");
        tiposContenido.getDocumentElement().appendChild(ov);
        hojas.put(h.getNombre(), ruta);
        if (!h.getImagenes().isEmpty()) {
            registrarDibujo(h, ruta);
        }
        if (h.isActiva()) {
            activarHoja(GestorEstilos.hijos(sheets, "sheet").size() - 1);
        }
    }

    /** Crea drawingN.xml con las imágenes de la hoja y lo enlaza (hoja → dibujo → media). */
    private void registrarDibujo(HojaNueva h, String rutaHoja) {
        int d = 1;
        while (entradas.containsKey("xl/drawings/drawing" + d + ".xml")) {
            d++;
        }
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                .append("<xdr:wsDr xmlns:xdr=\"http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing\" ")
                .append("xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"").append(NS_REL).append("\">");
        StringBuilder rels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                .append("<Relationships xmlns=\"").append(NS_PKG_REL).append("\">");
        int k = 1;
        for (HojaNueva.Imagen im : h.getImagenes()) {
            int m = 1;
            while (entradas.containsKey("xl/media/imagenTf" + m + ".png")) {
                m++;
            }
            entradas.put("xl/media/imagenTf" + m + ".png", im.png());
            long cx = im.anchoPx() * 9525L;
            long cy = im.altoPx() * 9525L;
            xml.append("<xdr:oneCellAnchor><xdr:from><xdr:col>").append(im.col() - 1).append("</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>")
                    .append(im.fila() - 1).append("</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:ext cx=\"").append(cx).append("\" cy=\"")
                    .append(cy).append("\"/><xdr:pic><xdr:nvPicPr><xdr:cNvPr id=\"").append(k + 1).append("\" name=\"").append(escapar(im.nombre()))
                    .append("\"/><xdr:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></xdr:cNvPicPr></xdr:nvPicPr><xdr:blipFill><a:blip r:embed=\"rIdImg")
                    .append(k).append("\"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill><xdr:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"")
                    .append(cx).append("\" cy=\"").append(cy).append("\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic>")
                    .append("<xdr:clientData/></xdr:oneCellAnchor>");
            rels.append("<Relationship Id=\"rIdImg").append(k).append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" ")
                    .append("Target=\"../media/imagenTf").append(m).append(".png\"/>");
            k++;
        }
        xml.append("</xdr:wsDr>");
        rels.append("</Relationships>");
        entradas.put("xl/drawings/drawing" + d + ".xml", xml.toString().getBytes(StandardCharsets.UTF_8));
        entradas.put("xl/drawings/_rels/drawing" + d + ".xml.rels", rels.toString().getBytes(StandardCharsets.UTF_8));
        entradas.put(rutaHoja.replace("worksheets/", "worksheets/_rels/") + ".rels", ("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"" + NS_PKG_REL + "\"><Relationship Id=\"rIdDibujo\" "
                + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing\" Target=\"../drawings/drawing" + d
                + ".xml\"/></Relationships>").getBytes(StandardCharsets.UTF_8));
        String nsTipos = "http://schemas.openxmlformats.org/package/2006/content-types";
        boolean hayPng = false;
        for (Element def : GestorEstilos.hijos(tiposContenido.getDocumentElement(), "Default")) {
            hayPng |= "png".equalsIgnoreCase(def.getAttribute("Extension"));
        }
        if (!hayPng) {
            Element def = tiposContenido.createElementNS(nsTipos, "Default");
            def.setAttribute("Extension", "png");
            def.setAttribute("ContentType", "image/png");
            tiposContenido.getDocumentElement().insertBefore(def, tiposContenido.getDocumentElement().getFirstChild());
        }
        Element ov = tiposContenido.createElementNS(nsTipos, "Override");
        ov.setAttribute("PartName", "/xl/drawings/drawing" + d + ".xml");
        ov.setAttribute("ContentType", "application/vnd.openxmlformats-officedocument.drawing+xml");
        tiposContenido.getDocumentElement().appendChild(ov);
    }

    /** Deja la hoja {@code indice} como la visible al abrir el libro y quita la selección de las demás. */
    private void activarHoja(int indice) {
        Element vistas = GestorEstilos.hijo(workbook.getDocumentElement(), "bookViews");
        if (vistas != null) {
            for (Element v : GestorEstilos.hijos(vistas, "workbookView")) {
                v.setAttribute("activeTab", String.valueOf(indice));
            }
        }
        for (Map.Entry<String, String> e : hojas.entrySet()) {
            byte[] x = entradas.get(e.getValue());
            if (x == null) {
                continue;
            }
            String t = texto(x);
            int fin = Math.min(t.length(), 4000); // tabSelected está en la cabecera de la hoja
            String cabecera = t.substring(0, fin);
            if (cabecera.contains("tabSelected=\"1\"") && !e.getKey().equals(hojaActivaNombre(indice))) {
                entradas.put(e.getValue(), (cabecera.replace(" tabSelected=\"1\"", "") + t.substring(fin)).getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private String hojaActivaNombre(int indice) {
        List<Element> lista = GestorEstilos.hijos(GestorEstilos.hijo(workbook.getDocumentElement(), "sheets"), "sheet");
        return indice >= 0 && indice < lista.size() ? lista.get(indice).getAttribute("name") : "";
    }

    private String xmlHoja(HojaNueva h) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"").append(NS_MAIN).append("\" xmlns:r=\"").append(NS_REL).append("\">");
        if (h.getColorPestana() != null || h.isImprimirAjustado()) {
            sb.append("<sheetPr>");
            if (h.getColorPestana() != null) {
                sb.append("<tabColor rgb=\"FF").append(h.getColorPestana()).append("\"/>");
            }
            if (h.isImprimirAjustado()) {
                sb.append("<pageSetUpPr fitToPage=\"1\"/>");
            }
            sb.append("</sheetPr>");
        }
        int cf = h.isCongelarPrimeraFila() ? 1 : h.getCongelarFilas();
        int cc = h.isCongelarPrimeraFila() ? 0 : h.getCongelarColumnas();
        sb.append("<sheetViews><sheetView workbookViewId=\"0\"").append(h.isSinCuadricula() ? " showGridLines=\"0\"" : "")
                .append(h.isActiva() ? " tabSelected=\"1\"" : "").append(">");
        if (cf > 0 || cc > 0) {
            String celda = numeroAColumna(cc + 1) + (cf + 1);
            String panel = cf > 0 && cc > 0 ? "bottomRight" : cf > 0 ? "bottomLeft" : "topRight";
            sb.append("<pane").append(cc > 0 ? " xSplit=\"" + cc + "\"" : "").append(cf > 0 ? " ySplit=\"" + cf + "\"" : "")
                    .append(" topLeftCell=\"").append(celda).append("\" activePane=\"").append(panel).append("\" state=\"frozen\"/>")
                    .append("<selection pane=\"").append(panel).append("\" activeCell=\"").append(celda).append("\" sqref=\"").append(celda).append("\"/>");
        }
        sb.append("</sheetView></sheetViews>");
        if (!h.getAnchos().isEmpty()) {
            sb.append("<cols>");
            for (Map.Entry<Integer, Double> a : h.getAnchos().entrySet()) {
                sb.append("<col min=\"").append(a.getKey()).append("\" max=\"").append(a.getKey())
                  .append("\" width=\"").append(a.getValue()).append("\" customWidth=\"1\"/>");
            }
            sb.append("</cols>");
        }
        sb.append("<sheetData>");
        java.util.TreeSet<Integer> filas = new java.util.TreeSet<>(h.getCeldas().keySet());
        filas.addAll(h.getAlturas().keySet());
        for (int f : filas) {
            sb.append("<row r=\"").append(f).append("\"");
            Double alto = h.getAlturas().get(f);
            if (alto != null) {
                sb.append(" ht=\"").append(alto).append("\" customHeight=\"1\"");
            }
            sb.append(">");
            for (Map.Entry<Integer, HojaNueva.Celda> c : h.getCeldas().getOrDefault(f, new TreeMap<>()).entrySet()) {
                sb.append(celda(f, c.getKey(), c.getValue().valor(), 0, c.getValue().estilo()));
            }
            sb.append("</row>");
        }
        sb.append("</sheetData>");
        if (h.getAutoFiltro() != null) {
            sb.append("<autoFilter ref=\"").append(h.getAutoFiltro()).append("\"/>");
        }
        if (!h.getCombinaciones().isEmpty()) {
            sb.append("<mergeCells count=\"").append(h.getCombinaciones().size()).append("\">");
            for (String m : h.getCombinaciones()) {
                sb.append("<mergeCell ref=\"").append(m).append("\"/>");
            }
            sb.append("</mergeCells>");
        }
        int prioridad = 1;
        for (HojaNueva.FormatoCondicional fc : h.getCondicionales()) {
            sb.append("<conditionalFormatting sqref=\"").append(fc.rango()).append("\">");
            if (fc.tipo() == HojaNueva.FormatoCondicional.Tipo.BARRA_DATOS) {
                sb.append("<cfRule type=\"dataBar\" priority=\"").append(prioridad++).append("\"><dataBar>")
                  .append("<cfvo type=\"num\" val=\"0\"/><cfvo type=\"max\"/><color rgb=\"FF").append(fc.colorAltoRgb()).append("\"/></dataBar></cfRule>");
            } else {
                sb.append("<cfRule type=\"colorScale\" priority=\"").append(prioridad++).append("\"><colorScale>")
                  .append("<cfvo type=\"min\"/><cfvo type=\"max\"/><color rgb=\"FF").append(fc.colorBajoRgb()).append("\"/><color rgb=\"FF")
                  .append(fc.colorAltoRgb()).append("\"/></colorScale></cfRule>");
            }
            sb.append("</conditionalFormatting>");
        }
        sb.append("<pageMargins left=\"0.4\" right=\"0.4\" top=\"0.5\" bottom=\"0.5\" header=\"0.3\" footer=\"0.3\"/>");
        if (h.isImprimirAjustado()) {
            sb.append("<pageSetup paperSize=\"9\" orientation=\"").append(h.isImprimirHorizontal() ? "landscape" : "portrait")
                    .append("\" fitToWidth=\"1\" fitToHeight=\"0\"/>");
        }
        if (!h.getImagenes().isEmpty()) {
            sb.append("<drawing r:id=\"rIdDibujo\"/>");
        }
        sb.append("</worksheet>");
        return sb.toString();
    }

    // ------------------------------------------------------------------ libro

    private void configurarRecalculo() {
        Element raiz = workbook.getDocumentElement();
        Element calc = GestorEstilos.hijo(raiz, "calcPr");
        if (calc == null) {
            calc = workbook.createElementNS(NS_MAIN, "calcPr");
            Element ancla = null;
            for (String n : new String[]{"sheets", "functionGroups", "externalReferences", "definedNames"}) {
                Element e = GestorEstilos.hijo(raiz, n);
                if (e != null) {
                    ancla = e;
                }
            }
            raiz.insertBefore(calc, ancla == null ? null : ancla.getNextSibling());
        }
        calc.setAttribute("fullCalcOnLoad", "1");
        calc.setAttribute("calcMode", "auto");
    }

    private void quitarCadenaDeCalculo() {
        if (entradas.remove("xl/calcChain.xml") != null) {
            for (Element r : GestorEstilos.hijos(relsWorkbook.getDocumentElement(), "Relationship")) {
                if (r.getAttribute("Target").endsWith("calcChain.xml")) {
                    relsWorkbook.getDocumentElement().removeChild(r);
                }
            }
            quitarTipo("/xl/calcChain.xml");
        }
    }

    private static byte[] serializar(Document doc) throws IOException {
        try {
            Transformer t = TransformerFactory.newInstance().newTransformer();
            t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            t.setOutputProperty(OutputKeys.STANDALONE, "yes");
            StringWriter w = new StringWriter();
            t.transform(new DOMSource(doc), new StreamResult(w));
            return w.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IOException("No se pudo escribir el XML: " + e.getMessage(), e);
        }
    }
}
