package tareofaseo.excel;

/**
 * Descripción inmutable de un estilo de celda a escribir (relleno, formato, fuente, borde, alineación).
 * Al ser un record, sirve como clave de caché para no duplicar estilos en styles.xml.
 */
public record EstiloCelda(String rellenoRgb, String formatoNumero, Fuente fuente, boolean borde, String alineacion) {

    /** Fuentes que el exportador sabe crear: negrita, tamaño, color ARGB y familia. */
    public enum Fuente {
        CONSERVAR(false, 0, null, null),
        CALIBRI_10(false, 10, "FF000000", "Calibri"),
        CALIBRI_10_NEGRITA(true, 10, "FF000000", "Calibri"),
        APTOS_11(false, 11, "FF000000", "Aptos Narrow"),
        NEGRITA(true, 11, "FF000000", "Calibri"),
        // fuentes del dashboard
        TITULO(true, 20, "FF0F172A", "Calibri"),
        SECCION(true, 12, "FF0F172A", "Calibri"),
        SUAVE(false, 9, "FF64748B", "Calibri"),
        TEXTO(false, 10, "FF334155", "Calibri"),
        TEXTO_NEGRITA(true, 10, "FF0F172A", "Calibri"),
        KPI(true, 22, "FF4338CA", "Calibri"),
        KPI_BLANCO(true, 22, "FFFFFFFF", "Calibri"),
        ETIQUETA_KPI(false, 9, "FF475569", "Calibri"),
        ETIQUETA_KPI_BLANCA(false, 9, "FFC7D2FE", "Calibri"),
        CABECERA_BLANCA(true, 10, "FFFFFFFF", "Calibri"),
        CHICA_BLANCA(true, 8, "FFFFFFFF", "Calibri"),
        ROJA_NEGRITA(true, 10, "FFE11D48", "Calibri"),
        VERDE_NEGRITA(true, 10, "FF059669", "Calibri"),
        AMBAR_NEGRITA(true, 10, "FFD97706", "Calibri");

        private final boolean negrita;
        private final int tamanio;
        private final String colorArgb;
        private final String familia;

        Fuente(boolean negrita, int tamanio, String colorArgb, String familia) {
            this.negrita = negrita;
            this.tamanio = tamanio;
            this.colorArgb = colorArgb;
            this.familia = familia;
        }

        public boolean isNegrita() {
            return negrita;
        }

        public int getTamanio() {
            return tamanio;
        }

        public String getColorArgb() {
            return colorArgb;
        }

        public String getFamilia() {
            return familia;
        }
    }

    /** Estilo de texto con fuente, relleno y alineación (atajo para el dashboard). */
    public static EstiloCelda de(Fuente f, String rellenoRgb, String alineacion) {
        return new EstiloCelda(rellenoRgb, null, f, false, alineacion);
    }

    public static EstiloCelda soloRelleno(String rgb) {
        return new EstiloCelda(rgb, null, Fuente.CONSERVAR, false, null);
    }

    public EstiloCelda conRelleno(String rgb) {
        return new EstiloCelda(rgb, formatoNumero, fuente, borde, alineacion);
    }

    public EstiloCelda conFormato(String fmt) {
        return new EstiloCelda(rellenoRgb, fmt, fuente, borde, alineacion);
    }

    public EstiloCelda conFuente(Fuente f) {
        return new EstiloCelda(rellenoRgb, formatoNumero, f, borde, alineacion);
    }

    public EstiloCelda conAlineacion(String a) {
        return new EstiloCelda(rellenoRgb, formatoNumero, fuente, borde, a);
    }
}
