package tareofaseo.excel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** Lectura de xl/styles.xml: rellenos y formatos numéricos de cada estilo de celda (xf). */
public class EstilosLibro {

    private final List<RellenoCelda> rellenos = new ArrayList<>();
    private final List<Integer> xfRelleno = new ArrayList<>();
    private final List<Integer> xfFormato = new ArrayList<>();
    private final Map<Integer, String> formatos = new HashMap<>();

    public EstilosLibro(Document doc) {
        if (doc == null) {
            return;
        }
        NodeList nf = doc.getElementsByTagNameNS("*", "numFmt");
        for (int i = 0; i < nf.getLength(); i++) {
            Element e = (Element) nf.item(i);
            formatos.put(Integer.parseInt(e.getAttribute("numFmtId")), e.getAttribute("formatCode"));
        }
        NodeList fills = doc.getElementsByTagNameNS("*", "fill");
        for (int i = 0; i < fills.getLength(); i++) {
            Element fill = (Element) fills.item(i);
            Element pf = primero(fill, "patternFill");
            if (pf == null) {
                rellenos.add(new RellenoCelda(null, null, null));
                continue;
            }
            Element fg = primero(pf, "fgColor");
            String rgb = fg != null && fg.hasAttribute("rgb") ? fg.getAttribute("rgb") : null;
            Integer idx = fg != null && fg.hasAttribute("indexed") ? Integer.valueOf(fg.getAttribute("indexed")) : null;
            rellenos.add(new RellenoCelda(pf.getAttribute("patternType"), rgb, idx));
        }
        NodeList xfsPadre = doc.getElementsByTagNameNS("*", "cellXfs");
        if (xfsPadre.getLength() > 0) {
            NodeList hijos = xfsPadre.item(0).getChildNodes();
            for (int i = 0; i < hijos.getLength(); i++) {
                Node n = hijos.item(i);
                if (n instanceof Element e && "xf".equals(e.getLocalName())) {
                    xfRelleno.add(entero(e.getAttribute("fillId")));
                    xfFormato.add(entero(e.getAttribute("numFmtId")));
                }
            }
        }
    }

    private static int entero(String s) {
        try {
            return s == null || s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static Element primero(Element padre, String local) {
        NodeList l = padre.getElementsByTagNameNS("*", local);
        return l.getLength() > 0 ? (Element) l.item(0) : null;
    }

    public RellenoCelda relleno(int indiceXf) {
        if (indiceXf < 0 || indiceXf >= xfRelleno.size()) {
            return null;
        }
        int f = xfRelleno.get(indiceXf);
        return f < rellenos.size() ? rellenos.get(f) : null;
    }

    /** true si el estilo corresponde a un formato de fecha (incorporado o personalizado). */
    public boolean esFormatoFecha(int indiceXf) {
        if (indiceXf < 0 || indiceXf >= xfFormato.size()) {
            return false;
        }
        int id = xfFormato.get(indiceXf);
        if ((id >= 14 && id <= 22) || (id >= 45 && id <= 47)) {
            return true;
        }
        String cod = formatos.get(id);
        if (cod == null) {
            return false;
        }
        String limpio = cod.replaceAll("\"[^\"]*\"", "").replaceAll("\\[[^]]*]", "").toLowerCase();
        return limpio.contains("d") || limpio.contains("y") || (limpio.contains("m") && !limpio.contains("h"));
    }
}
