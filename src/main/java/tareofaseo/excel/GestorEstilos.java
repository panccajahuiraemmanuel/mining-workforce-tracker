package tareofaseo.excel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** Agrega rellenos, fuentes, bordes, formatos y estilos (xf) a xl/styles.xml sin tocar los existentes. */
class GestorEstilos {

    private final Document doc;
    private final Element fills;
    private final Element fonts;
    private final Element borders;
    private final Element cellXfs;
    private Element numFmts;
    private final List<Element> xfs = new ArrayList<>();
    private final Map<String, Integer> cacheRellenos = new HashMap<>();
    private final Map<String, Integer> cacheFormatos = new HashMap<>();
    private final Map<EstiloCelda.Fuente, Integer> cacheFuentes = new HashMap<>();
    private final Map<String, Integer> cacheXf = new HashMap<>();
    private Integer bordeFino;
    private int siguienteFormato = 164;

    GestorEstilos(Document doc) {
        this.doc = doc;
        Element raiz = doc.getDocumentElement();
        this.numFmts = hijo(raiz, "numFmts");
        this.fonts = obtenerOCrear(raiz, "fonts");
        this.fills = obtenerOCrear(raiz, "fills");
        this.borders = obtenerOCrear(raiz, "borders");
        this.cellXfs = obtenerOCrear(raiz, "cellXfs");
        NodeList hijos = cellXfs.getChildNodes();
        for (int i = 0; i < hijos.getLength(); i++) {
            if (hijos.item(i) instanceof Element e && "xf".equals(e.getLocalName())) {
                xfs.add(e);
            }
        }
        if (numFmts != null) {
            for (Element nf : hijos(numFmts, "numFmt")) {
                int id = Integer.parseInt(nf.getAttribute("numFmtId"));
                cacheFormatos.put(nf.getAttribute("formatCode"), id);
                siguienteFormato = Math.max(siguienteFormato, id + 1);
            }
        }
    }

    private Element obtenerOCrear(Element raiz, String nombre) {
        Element e = hijo(raiz, nombre);
        if (e == null) {
            e = doc.createElementNS(PaqueteXlsx.NS_MAIN, nombre);
            raiz.appendChild(e);
        }
        return e;
    }

    static Element hijo(Element padre, String local) {
        NodeList l = padre.getChildNodes();
        for (int i = 0; i < l.getLength(); i++) {
            if (l.item(i) instanceof Element e && local.equals(e.getLocalName())) {
                return e;
            }
        }
        return null;
    }

    static List<Element> hijos(Element padre, String local) {
        List<Element> out = new ArrayList<>();
        NodeList l = padre.getChildNodes();
        for (int i = 0; i < l.getLength(); i++) {
            if (l.item(i) instanceof Element e && local.equals(e.getLocalName())) {
                out.add(e);
            }
        }
        return out;
    }

    private int agregar(Element contenedor, Element nuevo, String local) {
        contenedor.appendChild(nuevo);
        int n = hijos(contenedor, local).size();
        contenedor.setAttribute("count", String.valueOf(n));
        return n - 1;
    }

    private Element el(String nombre) {
        return doc.createElementNS(PaqueteXlsx.NS_MAIN, nombre);
    }

    private int relleno(String rgb) {
        String argb = rgb.length() == 6 ? "FF" + rgb : rgb;
        return cacheRellenos.computeIfAbsent(argb, k -> {
            Element fill = el("fill");
            Element pf = el("patternFill");
            pf.setAttribute("patternType", "solid");
            Element fg = el("fgColor");
            fg.setAttribute("rgb", k);
            Element bg = el("bgColor");
            bg.setAttribute("rgb", k);
            pf.appendChild(fg);
            pf.appendChild(bg);
            fill.appendChild(pf);
            return agregar(fills, fill, "fill");
        });
    }

    private int formato(String codigo) {
        Integer existente = cacheFormatos.get(codigo);
        if (existente != null) {
            return existente;
        }
        if (numFmts == null) {
            numFmts = el("numFmts");
            doc.getDocumentElement().insertBefore(numFmts, doc.getDocumentElement().getFirstChild());
        }
        int id = siguienteFormato++;
        Element nf = el("numFmt");
        nf.setAttribute("numFmtId", String.valueOf(id));
        nf.setAttribute("formatCode", codigo);
        agregar(numFmts, nf, "numFmt");
        cacheFormatos.put(codigo, id);
        return id;
    }

    private int fuente(EstiloCelda.Fuente f, int fuenteBase) {
        if (f == EstiloCelda.Fuente.CONSERVAR) {
            return fuenteBase;
        }
        return cacheFuentes.computeIfAbsent(f, k -> {
            Element font = el("font");
            if (k.isNegrita()) {
                font.appendChild(el("b"));
            }
            Element sz = el("sz");
            sz.setAttribute("val", String.valueOf(k.getTamanio()));
            font.appendChild(sz);
            Element color = el("color");
            color.setAttribute("rgb", k.getColorArgb());
            font.appendChild(color);
            Element name = el("name");
            name.setAttribute("val", k.getFamilia());
            font.appendChild(name);
            return agregar(fonts, font, "font");
        });
    }

    private int borde() {
        if (bordeFino == null) {
            Element b = el("border");
            for (String lado : new String[]{"left", "right", "top", "bottom"}) {
                Element l = el(lado);
                l.setAttribute("style", "thin");
                Element c = el("color");
                c.setAttribute("rgb", "FFD9D9D9");
                l.appendChild(c);
                b.appendChild(l);
            }
            b.appendChild(el("diagonal"));
            bordeFino = agregar(borders, b, "border");
        }
        return bordeFino;
    }

    /** Devuelve el índice xf que resulta de aplicar el estilo pedido sobre el estilo base de la celda. */
    int estilo(int xfBase, EstiloCelda e) {
        String clave = xfBase + "|" + e;
        Integer c = cacheXf.get(clave);
        if (c != null) {
            return c;
        }
        Element base = xfBase >= 0 && xfBase < xfs.size() ? xfs.get(xfBase) : null;
        Element xf = el("xf");
        if (base != null) {
            for (int i = 0; i < base.getAttributes().getLength(); i++) {
                Node a = base.getAttributes().item(i);
                xf.setAttribute(a.getNodeName(), a.getNodeValue());
            }
            NodeList hijosBase = base.getChildNodes();
            for (int i = 0; i < hijosBase.getLength(); i++) {
                xf.appendChild(hijosBase.item(i).cloneNode(true));
            }
        } else {
            xf.setAttribute("numFmtId", "0");
            xf.setAttribute("fontId", "0");
            xf.setAttribute("fillId", "0");
            xf.setAttribute("borderId", "0");
            xf.setAttribute("xfId", "0");
        }
        if (e.rellenoRgb() != null) {
            xf.setAttribute("fillId", String.valueOf(relleno(e.rellenoRgb())));
            xf.setAttribute("applyFill", "1");
        }
        if (e.formatoNumero() != null) {
            xf.setAttribute("numFmtId", String.valueOf(formato(e.formatoNumero())));
            xf.setAttribute("applyNumberFormat", "1");
        }
        if (e.fuente() != null && e.fuente() != EstiloCelda.Fuente.CONSERVAR) {
            int fb = xf.hasAttribute("fontId") ? Integer.parseInt(xf.getAttribute("fontId")) : 0;
            xf.setAttribute("fontId", String.valueOf(fuente(e.fuente(), fb)));
            xf.setAttribute("applyFont", "1");
        }
        if (e.borde()) {
            xf.setAttribute("borderId", String.valueOf(borde()));
            xf.setAttribute("applyBorder", "1");
        }
        if (e.alineacion() != null) {
            Element al = hijo(xf, "alignment");
            if (al == null) {
                al = el("alignment");
                xf.appendChild(al);
            }
            String[] partes = e.alineacion().split("\\|"); // p. ej. "left|wrap"
            al.setAttribute("horizontal", partes[0]);
            al.setAttribute("vertical", "center");
            if (partes.length > 1 && "wrap".equals(partes[1])) {
                al.setAttribute("wrapText", "1");
            }
            xf.setAttribute("applyAlignment", "1");
        }
        int idx = agregar(cellXfs, xf, "xf");
        xfs.add(xf);
        cacheXf.put(clave, idx);
        return idx;
    }

    Document getDocumento() {
        return doc;
    }
}
