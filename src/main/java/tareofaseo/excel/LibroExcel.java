package tareofaseo.excel;

import tareofaseo.util.Fechas;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/** Libro .xlsx en modo lectura (valores en caché de las fórmulas, como data_only=True). */
public class LibroExcel extends PaqueteXlsx {

    private final List<String> cadenasCompartidas = new ArrayList<>();
    private final EstilosLibro estilos;
    private final Map<String, HojaExcel> cache = new HashMap<>();

    public LibroExcel(byte[] contenido) throws IOException {
        super(contenido);
        byte[] st = entradas.get("xl/styles.xml");
        estilos = new EstilosLibro(st == null ? null : parsear(st));
        byte[] sst = entradas.get("xl/sharedStrings.xml");
        if (sst != null) {
            leerCadenasCompartidas(sst);
        }
    }

    private static XMLStreamReader lector(byte[] xml) throws XMLStreamException {
        XMLInputFactory f = XMLInputFactory.newFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true);
        return f.createXMLStreamReader(new ByteArrayInputStream(xml));
    }

    private void leerCadenasCompartidas(byte[] xml) throws IOException {
        try {
            XMLStreamReader r = lector(xml);
            StringBuilder actual = null;
            boolean enFonetica = false;
            while (r.hasNext()) {
                int ev = r.next();
                if (ev == XMLStreamConstants.START_ELEMENT) {
                    String n = r.getLocalName();
                    if ("si".equals(n)) {
                        actual = new StringBuilder();
                    } else if ("rPh".equals(n)) {
                        enFonetica = true;
                    } else if ("t".equals(n) && actual != null && !enFonetica) {
                        actual.append(r.getElementText());
                    }
                } else if (ev == XMLStreamConstants.END_ELEMENT) {
                    String n = r.getLocalName();
                    if ("si".equals(n) && actual != null) {
                        cadenasCompartidas.add(actual.toString());
                        actual = null;
                    } else if ("rPh".equals(n)) {
                        enFonetica = false;
                    }
                }
            }
        } catch (XMLStreamException e) {
            throw new IOException("sharedStrings.xml inválido: " + e.getMessage(), e);
        }
    }

    /** Indica si la última celda leída tenía fórmula (<f>). */
    private boolean conFormula;

    /** Lee (y guarda en caché) una hoja por nombre. */
    public HojaExcel hoja(String nombre) throws IOException {
        HojaExcel h = cache.get(nombre);
        if (h != null) {
            return h;
        }
        String ruta = hojas.get(nombre);
        if (ruta == null || !entradas.containsKey(ruta)) {
            throw new IOException("No existe la hoja «" + nombre + "»");
        }
        h = leerHoja(nombre, entradas.get(ruta));
        cache.put(nombre, h);
        return h;
    }

    private HojaExcel leerHoja(String nombre, byte[] xml) throws IOException {
        HojaExcel hoja = new HojaExcel(nombre, estilos);
        try {
            XMLStreamReader r = lector(xml);
            int filaActual = 0;
            int colSiguiente = 1;
            while (r.hasNext()) {
                int ev = r.next();
                if (ev != XMLStreamConstants.START_ELEMENT) {
                    continue;
                }
                String n = r.getLocalName();
                if ("row".equals(n)) {
                    String rAttr = r.getAttributeValue(null, "r");
                    filaActual = rAttr != null ? Integer.parseInt(rAttr) : filaActual + 1;
                    colSiguiente = 1;
                } else if ("c".equals(n)) {
                    String ref = r.getAttributeValue(null, "r");
                    int col = colSiguiente;
                    if (ref != null) {
                        col = columnaANumero(ref.replaceAll("[0-9]", ""));
                    }
                    colSiguiente = col + 1;
                    String tipo = r.getAttributeValue(null, "t");
                    String s = r.getAttributeValue(null, "s");
                    int estilo = s == null ? 0 : Integer.parseInt(s);
                    conFormula = false;
                    Object valor = leerValorCelda(r, tipo, estilo);
                    hoja.poner(filaActual, col, valor, estilo);
                    if (conFormula) {
                        hoja.marcarFormula(filaActual, col);
                    }
                }
            }
        } catch (XMLStreamException e) {
            throw new IOException("Hoja «" + nombre + "» inválida: " + e.getMessage(), e);
        }
        return hoja;
    }

    /** Lee el contenido de <c> hasta su cierre y devuelve el valor tipado. */
    private Object leerValorCelda(XMLStreamReader r, String tipo, int estilo) throws XMLStreamException {
        String v = null;
        StringBuilder inline = null;
        int profundidad = 1;
        while (r.hasNext() && profundidad > 0) {
            int ev = r.next();
            if (ev == XMLStreamConstants.START_ELEMENT) {
                String n = r.getLocalName();
                if ("v".equals(n)) {
                    v = r.getElementText();
                } else if ("f".equals(n)) {
                    conFormula = true;
                    r.getElementText();
                } else if ("t".equals(n)) {
                    if (inline == null) {
                        inline = new StringBuilder();
                    }
                    inline.append(r.getElementText());
                } else {
                    profundidad++;
                }
            } else if (ev == XMLStreamConstants.END_ELEMENT) {
                profundidad--;
            }
        }
        if ("inlineStr".equals(tipo)) {
            return inline == null ? null : inline.toString();
        }
        if (v == null) {
            return null;
        }
        if ("s".equals(tipo)) {
            int i = Integer.parseInt(v.trim());
            return i < cadenasCompartidas.size() ? cadenasCompartidas.get(i) : null;
        }
        if ("str".equals(tipo)) {
            return v;
        }
        if ("b".equals(tipo)) {
            return "1".equals(v.trim());
        }
        if ("e".equals(tipo)) {
            return null;
        }
        try {
            double d = Double.parseDouble(v);
            if (estilo > 0 && estilos.esFormatoFecha(estilo)) {
                return Fechas.desdeSerialExcelConHora(d);
            }
            return d;
        } catch (NumberFormatException e) {
            return v;
        }
    }
}
