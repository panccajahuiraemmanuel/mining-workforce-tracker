package tareofaseo.reglas;

import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Texto;
import java.util.regex.Pattern;

/**
 * Reglas obligatorias de ETIQUETA:
 * ANTAUTA → siempre MO. Induccion personal; MINA (T. día / T. noche) → nunca Inducción.
 */
public final class ReglasEtiqueta {

    /** Palabras completas: evita falsos positivos como «MEDIA» o «DIARIO». */
    public static final Pattern PATRON_TURNO_MINA = Pattern.compile(
            "\\bMINA\\b|\\bT\\.?\\s*DIA\\b|\\bT\\.?\\s*NOCHE\\b|\\bTURNO\\s+(?:DE\\s+)?(?:DIA|NOCHE)\\b|\\bDIA\\b|\\bNOCHE\\b");

    private ReglasEtiqueta() {
    }

    public static boolean esAntauta(String etiqueta) {
        return Texto.normalizar(etiqueta).contains("ANTAUTA");
    }

    /** Turno de mina que no es Antauta. */
    public static boolean esMina(String etiqueta) {
        String e = Texto.normalizar(etiqueta);
        return PATRON_TURNO_MINA.matcher(e).find() && !e.contains("ANTAUTA");
    }

    /** mascara_falsa_induccion: fila en turno de mina faseada como Inducción (116). */
    public static boolean esFalsaInduccion(RegistroTareo r, boolean hayEtiqueta) {
        if (!hayEtiqueta) {
            return false;
        }
        String e = Texto.normalizar(r.getEtiqueta());
        return r.esInduccion() && PATRON_TURNO_MINA.matcher(e).find() && !e.contains("ANTAUTA");
    }

    /** mascara_antauta_sin_induccion: etiqueta ANTAUTA fuera de MO. Induccion personal. */
    public static boolean esAntautaSinInduccion(RegistroTareo r, boolean hayEtiqueta, boolean incluirVacias) {
        if (!hayEtiqueta || !esAntauta(r.getEtiqueta())) {
            return false;
        }
        if (Catalogo.INDUCCION.equals(r.faseoTexto().trim())) {
            return false;
        }
        return incluirVacias || !r.esFaseoVacio();
    }

    /** mascara_regla_etiqueta: cualquier fila que viola ANTAUTA o MINA. */
    public static boolean violaReglaEtiqueta(RegistroTareo r, boolean hayEtiqueta, boolean incluirVacias) {
        return esAntautaSinInduccion(r, hayEtiqueta, incluirVacias) || esFalsaInduccion(r, hayEtiqueta);
    }
}
