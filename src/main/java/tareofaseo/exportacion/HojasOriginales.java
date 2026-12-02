package tareofaseo.exportacion;

import java.util.Locale;
import java.util.Set;

/**
 * Hojas que trae el Excel que se sube al sistema (DATOS, BD y RESUMEN). Su diseño no se toca nunca:
 * en BD solo se escriben los faseos decididos (marcados en amarillo / naranja) y las demás hojas se
 * copian tal cual. Todo lo que el sistema agrega va en hojas nuevas, con su propio diseño.
 */
final class HojasOriginales {

    private static final Set<String> PROTEGIDAS = Set.of("DATOS", "BD", "RESUMEN");

    private HojasOriginales() {
    }

    static boolean esOriginal(String hoja) {
        return hoja != null && PROTEGIDAS.contains(hoja.trim().toUpperCase(Locale.ROOT));
    }

    /** Falla si alguna vez se intentara reemplazar una hoja original (protección ante un nombre repetido). */
    static void verificarNueva(String hoja) {
        if (esOriginal(hoja)) {
            throw new IllegalStateException("La hoja «" + hoja + "» es del Excel original y no se reemplaza.");
        }
    }
}
