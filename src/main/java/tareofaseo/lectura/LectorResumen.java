package tareofaseo.lectura;

import tareofaseo.excel.LibroExcel;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Texto;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Lee la hoja «Resumen» (tabla dinámica) del Excel: rellena hacia abajo las celdas que la tabla deja en
 * blanco y descarta filas de totales (leer_resumen_excel).
 */
public class LectorResumen {

    /** Filas leídas y nombre de la hoja (null si no se encontró). */
    public record Resultado(List<FilaResumen> filas, String hoja) {
        public boolean estaVacio() {
            return filas.isEmpty();
        }
    }

    public Resultado leer(byte[] contenido) {
        LibroExcel libro;
        try {
            libro = new LibroExcel(contenido);
        } catch (IOException e) {
            return new Resultado(List.of(), null);
        }
        List<String> nombres = new ArrayList<>();
        for (String h : libro.getNombresHojas()) {
            if (Texto.normalizar(h).equals("RESUMEN")) {
                nombres.add(h);
            }
        }
        for (String h : libro.getNombresHojas()) {
            String n = Texto.normalizar(h);
            if (n.startsWith("RESUMEN") && !n.startsWith("RESUMEN_") && !nombres.contains(h)) {
                nombres.add(h);
            }
        }
        for (String hoja : nombres) {
            try {
                List<FilaResumen> filas = leerHoja(libro.hoja(hoja).comoGrilla());
                if (!filas.isEmpty()) {
                    return new Resultado(filas, hoja);
                }
            } catch (IOException ignorada) {
                // se prueba la siguiente hoja candidata
            }
        }
        return new Resultado(List.of(), null);
    }

    private static Integer columna(List<String> hdr, String[] claves, String... excluir) {
        for (int i = 0; i < hdr.size(); i++) {
            String h = hdr.get(i);
            boolean coincide = false;
            for (String k : claves) {
                if (k.equals(h) || h.contains(k)) {
                    coincide = true;
                    break;
                }
            }
            boolean excluida = false;
            for (String e : excluir) {
                if (h.contains(e)) {
                    excluida = true;
                    break;
                }
            }
            if (coincide && !excluida) {
                return i;
            }
        }
        return null;
    }

    private List<FilaResumen> leerHoja(Object[][] raw) {
        Integer filaHdr = null;
        for (int i = 0; i < Math.min(40, raw.length); i++) {
            boolean fc = false;
            boolean hh = false;
            for (Object v : raw[i]) {
                String n = Texto.normalizar(v);
                fc |= n.contains("FECHA CORTE");
                hh |= n.contains("SUMA DE HH") || n.equals("HH");
            }
            if (fc && hh) {
                filaHdr = i;
                break;
            }
        }
        if (filaHdr == null) {
            return List.of();
        }
        List<String> hdr = new ArrayList<>();
        for (Object v : raw[filaHdr]) {
            hdr.add(Texto.normalizar(v));
        }
        Integer cFc = columna(hdr, new String[]{"FECHA CORTE"});
        Integer cIdf = columna(hdr, new String[]{"ID FASEO"});
        Integer cF = columna(hdr, new String[]{"FASEO MO"}, "ID");
        Integer cIdr = columna(hdr, new String[]{"ID RECURSO"});
        Integer cR = columna(hdr, new String[]{"RECURSO PPTO"}, "ID");
        Integer cHh = columna(hdr, new String[]{"SUMA DE HH", "HH"});
        Integer cCo = columna(hdr, new String[]{"SUMA DE COSTO", "COSTO"});
        if (cFc == null || cHh == null) {
            return List.of();
        }
        List<FilaResumen> out = new ArrayList<>();
        Object fcPrev = null;
        Object idfPrev = null;
        Object fPrev = null;
        for (int i = filaHdr + 1; i < raw.length; i++) {
            Object[] fila = raw[i];
            Object[] v = {at(fila, cFc), at(fila, cIdf), at(fila, cF), at(fila, cIdr), at(fila, cR), at(fila, cHh), at(fila, cCo)};
            boolean esTotal = false;
            for (Object x : v) {
                if (x != null && Texto.normalizar(x).contains("TOTAL")) {
                    esTotal = true;
                    break;
                }
            }
            if (esTotal) {
                continue;
            }
            // ffill de FECHA CORTE, ID FASEO MO y FASEO MO
            fcPrev = v[0] != null ? v[0] : fcPrev;
            idfPrev = v[1] != null ? v[1] : idfPrev;
            fPrev = v[2] != null ? v[2] : fPrev;
            double hh = Numeros.parsearSeguro(v[5]);
            if (Double.isNaN(hh) || v[4] == null) {
                continue;
            }
            LocalDate corte = Fechas.parsear(fcPrev);
            if (corte == null) {
                continue;
            }
            double co = Numeros.parsearSeguro(v[6]);
            out.add(new FilaResumen(corte, (int) Numeros.aNumeroOCero(idfPrev),
                    fPrev == null ? "nan" : Texto.aTexto(fPrev).trim(), (int) Numeros.aNumeroOCero(v[3]),
                    Texto.aTexto(v[4]).trim(), hh, Double.isNaN(co) ? 0.0 : co, 0));
        }
        return out;
    }

    private static Object at(Object[] fila, Integer c) {
        return c == null || c >= fila.length ? null : fila[c];
    }
}
