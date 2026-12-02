package tareofaseo.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/**
 * Utilidades de texto (equivale a norm_txt, norm_dni, _corto y fmt_excel_num del Python).
 * Clase utilitaria: constructor privado y solo métodos estáticos.
 */
public final class Texto {

    /** Valores que el sistema original considera "celda vacía". */
    public static final Set<String> VALORES_VACIOS = Set.of("", "nan", "None", "0", "(en blanco)");

    private Texto() {
    }

    /** Quita tildes, pasa a mayúsculas y colapsa espacios (norm_txt). */
    public static String normalizar(Object valor) {
        String s = aTexto(valor);
        if (s.isEmpty()) {
            return "";
        }
        String nfkd = Normalizer.normalize(s, Normalizer.Form.NFKD);
        StringBuilder ascii = new StringBuilder(nfkd.length());
        for (char ch : nfkd.toCharArray()) {
            if (ch < 128) {
                ascii.append(ch);
            }
        }
        return String.join(" ", ascii.toString().toUpperCase(Locale.ROOT).trim().split("\\s+")).trim();
    }

    /** Normaliza un DNI: quita ".0" final y ceros a la izquierda (norm_dni). */
    public static String normalizarDni(Object valor) {
        String txt = aTexto(valor).trim();
        if (txt.endsWith(".0")) {
            txt = txt.substring(0, txt.length() - 2);
        }
        String sinCeros = txt.replaceFirst("^0+", "");
        return sinCeros.isEmpty() ? txt : sinCeros;
    }

    /** Convierte cualquier valor a texto como lo haría str() en Python (null -> ""). */
    public static String aTexto(Object valor) {
        if (valor == null) {
            return "";
        }
        if (valor instanceof Double d) {
            if (d.isNaN()) {
                return "";
            }
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return String.valueOf(d.longValue());
            }
            return String.valueOf(d);
        }
        if (valor instanceof Float f) {
            return aTexto(f.doubleValue());
        }
        return valor.toString();
    }

    /** "MO. Concreto" -> "Concreto" (_corto). */
    public static String corto(String faseo) {
        return (faseo == null || faseo.isEmpty() ? "—" : faseo).replace("MO. ", "");
    }

    /** true si el texto representa una celda de faseo vacía. */
    public static boolean esVacio(String valor) {
        return valor == null || VALORES_VACIOS.contains(valor.trim());
    }

    /** Número con formato Excel latino: 1.234,56 (fmt_excel_num). */
    public static String numeroExcel(double valor, int decimales) {
        if (Double.isNaN(valor)) {
            return "";
        }
        String s = String.format(Locale.US, "%,." + decimales + "f", valor);
        return s.replace(",", "X").replace(".", ",").replace("X", ".");
    }

    /** Equivalente a f"{x:,.Nf}" de Python. */
    public static String miles(double valor, int decimales) {
        return String.format(Locale.US, "%,." + decimales + "f", valor);
    }

    /** Equivalente a f"{x:,.0f}". */
    public static String miles(double valor) {
        return miles(valor, 0);
    }

    /** Equivalente a f"{x:.Nf}". */
    public static String fijo(double valor, int decimales) {
        return String.format(Locale.US, "%." + decimales + "f", valor);
    }

    /** Equivalente a f"{x:+,.Nf}". */
    public static String conSigno(double valor, int decimales) {
        return String.format(Locale.US, "%+,." + decimales + "f", valor);
    }

    /** Escapa texto para insertarlo en HTML. */
    public static String html(Object valor) {
        return aTexto(valor).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Quita etiquetas HTML (re.sub(r"<[^>]+>", "", txt)). */
    public static String sinHtml(String txt) {
        return txt == null ? "" : txt.replaceAll("<[^>]+>", "");
    }
}
