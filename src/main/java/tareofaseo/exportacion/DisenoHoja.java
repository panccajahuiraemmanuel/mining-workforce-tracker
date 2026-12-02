package tareofaseo.exportacion;

import tareofaseo.excel.EstiloCelda;
import tareofaseo.excel.EstiloCelda.Fuente;
import tareofaseo.excel.HojaNueva;
import tareofaseo.excel.PaqueteXlsx;
import java.util.List;

/**
 * Estilo común de todas las hojas que agrega el sistema: título con subtítulo, franja índigo,
 * cabecera índigo con letra blanca, filas cebra con bordes finos y fila de totales. Envuelve una
 * {@link HojaNueva} para que cada hoja se diseñe igual sin repetir código.
 */
final class DisenoHoja {

    static final String INDIGO = "4338CA";
    static final String INDIGO_OSCURO = "312E81";
    static final String INDIGO_SUAVE = "EEF2FF";
    static final String CEBRA = "F8FAFC";
    /** Fila donde va la cabecera de la tabla (debajo del título). */
    static final int FILA_CABECERA = 5;

    private final HojaNueva h;

    DisenoHoja(HojaNueva h) {
        this.h = h;
        h.setSinCuadricula(true);
        h.setImprimirAjustado(true); // al imprimir entra todo el ancho en una hoja A4 horizontal
    }

    HojaNueva hoja() {
        return h;
    }

    /** Título grande, subtítulo gris y franja índigo de la columna {@code desde} a {@code hasta}. */
    DisenoHoja titulo(String titulo, String subtitulo, int desde, int hasta) {
        hasta = Math.max(hasta, desde + 3);
        h.poner(2, desde, titulo, EstiloCelda.de(Fuente.TITULO, null, "left"));
        h.setAlto(2, 30);
        h.poner(3, desde, subtitulo, EstiloCelda.de(Fuente.SUAVE, null, "left"));
        for (int c = desde; c <= hasta; c++) {
            h.poner(4, c, null, EstiloCelda.soloRelleno(INDIGO));
        }
        h.setAlto(4, 4);
        return this;
    }

    DisenoHoja colorPestana(String rgb) {
        h.setColorPestana(rgb);
        return this;
    }

    /** Cabecera índigo con letra blanca. */
    DisenoHoja cabecera(int fila, List<String> cols, int desde) {
        for (int i = 0; i < cols.size(); i++) {
            h.poner(fila, desde + i, cols.get(i), new EstiloCelda(INDIGO, null, Fuente.CABECERA_BLANCA, true, i == 0 ? "left" : "center"));
        }
        h.setAlto(fila, 22);
        return this;
    }

    /** Estilo base de una celda de datos (cebra en filas pares). */
    static EstiloCelda celda(int fila) {
        return new EstiloCelda(fila % 2 == 0 ? CEBRA : null, null, Fuente.TEXTO, true, null);
    }

    /** Estilo de la fila de totales. */
    static EstiloCelda total() {
        return new EstiloCelda(INDIGO_SUAVE, null, Fuente.TEXTO_NEGRITA, true, null);
    }

    static String rango(int f0, int c0, int f1, int c1) {
        return PaqueteXlsx.numeroAColumna(c0) + f0 + ":" + PaqueteXlsx.numeroAColumna(c1) + f1;
    }

    /** Ancho de columna según el texto más largo (entre 10 y 48 caracteres). */
    static double ancho(String cabecera, Iterable<Object> valores) {
        int max = cabecera.length() + 4;
        int n = 0;
        for (Object v : valores) {
            if (n++ > 400) {
                break;
            }
            if (v != null) {
                String s = v instanceof Double d ? String.format("%,.2f", d) : String.valueOf(v);
                max = Math.max(max, s.length() + 2);
            }
        }
        return Math.max(10, Math.min(48, max));
    }
}
