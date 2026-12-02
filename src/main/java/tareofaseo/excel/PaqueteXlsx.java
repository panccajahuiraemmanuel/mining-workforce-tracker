package tareofaseo.excel;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Base común para leer y editar un .xlsx (que es un ZIP con XML dentro).
 * Reemplaza a openpyxl / pandas.ExcelFile usando solo el JDK.
 */
public abstract class PaqueteXlsx {

    public static final String NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    public static final String NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    public static final String NS_PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships";

    /** Entradas del zip en su orden original. */
    protected final LinkedHashMap<String, byte[]> entradas = new LinkedHashMap<>();
    /** Nombre de hoja -> ruta interna (xl/worksheets/sheetN.xml). */
    protected final LinkedHashMap<String, String> hojas = new LinkedHashMap<>();

    protected PaqueteXlsx(byte[] contenido) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(contenido))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (!e.isDirectory()) {
                    entradas.put(e.getName(), zip.readAllBytes());
                }
            }
        }
        if (!entradas.containsKey("xl/workbook.xml")) {
            throw new IOException("El archivo no es un libro .xlsx válido (falta xl/workbook.xml)");
        }
        cargarIndiceHojas();
    }

    private void cargarIndiceHojas() throws IOException {
        Map<String, String> rels = new LinkedHashMap<>();
        Document docRels = parsear(entradas.get("xl/_rels/workbook.xml.rels"));
        NodeList lr = docRels.getElementsByTagNameNS("*", "Relationship");
        for (int i = 0; i < lr.getLength(); i++) {
            Element r = (Element) lr.item(i);
            rels.put(r.getAttribute("Id"), resolverRuta(r.getAttribute("Target")));
        }
        Document wb = parsear(entradas.get("xl/workbook.xml"));
        NodeList ls = wb.getElementsByTagNameNS("*", "sheet");
        for (int i = 0; i < ls.getLength(); i++) {
            Element s = (Element) ls.item(i);
            String rid = s.getAttributeNS(NS_REL, "id");
            hojas.put(s.getAttribute("name"), rels.get(rid));
        }
    }

    protected static String resolverRuta(String target) {
        if (target.startsWith("/")) {
            return target.substring(1);
        }
        return "xl/" + target;
    }

    public List<String> getNombresHojas() {
        return new ArrayList<>(hojas.keySet());
    }

    public boolean tieneHoja(String nombre) {
        return hojas.containsKey(nombre);
    }

    protected static Document parsear(byte[] xml) throws IOException {
        if (xml == null) {
            throw new IOException("Falta una parte XML obligatoria del libro");
        }
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder b = f.newDocumentBuilder();
            return b.parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw new IOException("XML inválido dentro del .xlsx: " + e.getMessage(), e);
        }
    }

    protected static String texto(byte[] datos) {
        return new String(datos, StandardCharsets.UTF_8);
    }

    protected static byte[] leerTodo(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        in.transferTo(out);
        return out.toByteArray();
    }

    /** "AB" -> 28 (1-based). */
    public static int columnaANumero(String letras) {
        int n = 0;
        for (char ch : letras.toCharArray()) {
            if (Character.isLetter(ch)) {
                n = n * 26 + (Character.toUpperCase(ch) - 'A' + 1);
            }
        }
        return n;
    }

    /** 28 -> "AB" (get_column_letter). */
    public static String numeroAColumna(int n) {
        StringBuilder sb = new StringBuilder();
        while (n > 0) {
            int r = (n - 1) % 26;
            sb.insert(0, (char) ('A' + r));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }
}
