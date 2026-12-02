package tareofaseo.dashboard;

import tareofaseo.modelo.Catalogo;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Color y código corto de cada faseo, compartidos por el dashboard de la aplicación y por las hojas
 * del Excel, para que un faseo se vea igual en los dos lugares.
 */
public final class PaletaFaseos {

    private static final Map<String, String[]> FASEOS = new LinkedHashMap<>();

    static {
        // faseo → {código de 3 letras, color RGB}
        FASEOS.put(Catalogo.CONCRETO, new String[]{"CON", "475569"});
        FASEOS.put(Catalogo.ENCOFRADO, new String[]{"ENC", "B45309"});
        FASEOS.put(Catalogo.ACERO, new String[]{"ACE", "1D4ED8"});
        FASEOS.put(Catalogo.MOV_TIERRAS, new String[]{"MOV", "92400E"});
        FASEOS.put(Catalogo.OBRAS_PROVISIONALES, new String[]{"OBP", "0F766E"});
        FASEOS.put(Catalogo.OPERADORES, new String[]{"OPE", "15803D"});
        FASEOS.put(Catalogo.FISURAS, new String[]{"FIS", "7C3AED"});
        FASEOS.put(Catalogo.MISCELANEOS, new String[]{"MIS", "6B7280"});
        FASEOS.put(Catalogo.INSTRUMENTACION, new String[]{"INS", "0369A1"});
        FASEOS.put(Catalogo.ELECTROMECANICAS, new String[]{"ELE", "B91C1C"});
        FASEOS.put(Catalogo.PIPING, new String[]{"PIP", "0284C7"});
        FASEOS.put(Catalogo.GEOSINTETICOS, new String[]{"GEO", "0D9488"});
        FASEOS.put(Catalogo.INDUCCION, new String[]{"IND", "E11D48"});
    }

    private PaletaFaseos() {
    }

    /** Color RGB (sin #) del faseo; gris si no está en el catálogo. */
    public static String color(String faseo) {
        String[] d = FASEOS.get(faseo);
        return d == null ? "94A3B8" : d[1];
    }

    /** Código de 3 letras para celdas pequeñas (p. ej. CON, ENC, ACE). */
    public static String codigo(String faseo) {
        String[] d = FASEOS.get(faseo);
        if (d != null) {
            return d[0];
        }
        String t = faseo == null ? "" : faseo.replace("MO. ", "").trim().toUpperCase();
        return t.isEmpty() ? "—" : t.substring(0, Math.min(3, t.length()));
    }

    /** ¿Es un faseo del catálogo? */
    public static boolean esConocido(String faseo) {
        return faseo != null && FASEOS.containsKey(faseo);
    }

    /** Versión muy clara del color del faseo (80 % blanco), para fondos de celdas con texto. */
    public static String colorSuave(String faseo) {
        int c = Integer.parseInt(color(faseo), 16);
        int[] rgb = {(c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF};
        StringBuilder sb = new StringBuilder();
        for (int v : rgb) {
            sb.append(String.format("%02X", (int) Math.round(v + (255 - v) * 0.82)));
        }
        return sb.toString();
    }

    public static Map<String, String> leyenda() {
        Map<String, String> m = new LinkedHashMap<>();
        FASEOS.forEach((f, d) -> m.put(d[0], f));
        return m;
    }
}
