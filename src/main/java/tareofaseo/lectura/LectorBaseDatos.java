package tareofaseo.lectura;

import tareofaseo.excel.HojaExcel;
import tareofaseo.excel.LibroExcel;
import tareofaseo.excel.RellenoCelda;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Texto;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lector "blindado" de la hoja BD (leer_bd_dataframe): tipa columnas, repara datos faltantes desde la hoja
 * «Datos» y detecta las celdas FASEO MO pintadas de amarillo.
 */
public class LectorBaseDatos {

    /** Resultado de la lectura. */
    public record Resultado(BaseDatosTareo bd, String hoja, ReporteReparacion reporte) {
    }

    /** Fila intermedia antes de crear el registro definitivo. */
    private static final class FilaCruda {
        int fila;
        Map<String, Object> valores;
        String faseo;
        LocalDate fecha;
        LocalDate corte;
        double hh;
        double costo;
        int idFaseo;
        int idRecurso;
    }

    public Resultado leer(byte[] contenido) throws IOException {
        LibroExcel libro = new LibroExcel(contenido);
        String hoja = libro.tieneHoja("BD") ? "BD" : libro.getNombresHojas().get(0);
        HojaExcel h = libro.hoja(hoja);

        List<String> columnas = new ArrayList<>();
        for (int c = 1; c <= h.getMaxColumna(); c++) {
            columnas.add(Texto.aTexto(h.valor(1, c)).trim());
        }
        List<FilaCruda> filas = new ArrayList<>();
        for (int r = 2; r <= h.getMaxFila(); r++) {
            if (h.filaVacia(r)) {
                continue;
            }
            Map<String, Object> v = new LinkedHashMap<>();
            for (int c = 1; c <= columnas.size(); c++) {
                String nom = columnas.get(c - 1);
                if (!v.containsKey(nom) || v.get(nom) == null) {
                    v.put(nom, h.valor(r, c));
                }
            }
            FilaCruda f = new FilaCruda();
            f.fila = r;
            f.valores = v;
            Object fas = v.get("FASEO MO");
            f.faseo = fas == null ? null : Texto.aTexto(fas).trim();
            f.fecha = Fechas.parsear(v.get("FECHA"));
            f.corte = Fechas.parsear(v.get("FECHA CORTE"));
            f.hh = Numeros.aNumeroOCero(v.get("HH"));
            double co = Numeros.parsearSeguro(v.get("COSTO"));
            f.costo = Double.isNaN(co) ? 0.0 : co;
            f.idFaseo = (int) Numeros.aNumeroOCero(v.get("ID FASEO MO"));
            f.idRecurso = (int) Numeros.aNumeroOCero(v.get("ID RECURSO"));
            filas.add(f);
        }

        ReporteReparacion rep = new ReporteReparacion();
        reparar(libro, filas, rep);

        int colFaseo = columnas.indexOf("FASEO MO") + 1;
        for (int c = 0; c < columnas.size(); c++) {
            if ("FASEO MO".equals(Texto.normalizar(columnas.get(c)))) {
                colFaseo = c + 1;
                break;
            }
        }
        if (colFaseo <= 0) {
            colFaseo = 13;
        }
        boolean hayEtiqueta = columnas.contains("ETIQUETA");
        List<RegistroTareo> registros = new ArrayList<>();
        for (FilaCruda f : filas) {
            RellenoCelda rel = h.relleno(f.fila, colFaseo);
            boolean amarillo = rel != null && rel.esAmarillo();
            Map<String, Object> v = f.valores;
            registros.add(new RegistroTareo(f.fila, texto(v.get("DNI")), texto(v.get("APELLIDOS Y NOMBRES")),
                    texto(v.get("PUESTO")), v.get("AREA") == null ? "" : Texto.aTexto(v.get("AREA")), texto(v.get("RECURSO PPTO")),
                    hayEtiqueta ? texto(v.get("ETIQUETA")) : null, f.fecha, f.corte, f.hh, f.costo, f.faseo,
                    f.idFaseo, f.idRecurso, amarillo, v));
        }
        return new Resultado(new BaseDatosTareo(registros, hayEtiqueta, hoja, columnas), hoja, rep);
    }

    private static String texto(Object v) {
        return v == null ? null : Texto.aTexto(v);
    }

    private void reparar(LibroExcel libro, List<FilaCruda> filas, ReporteReparacion rep) {
        boolean faltaCorte = false;
        boolean faltaCosto = false;
        boolean faltaIdRec = false;
        boolean faltaIdFaseo = false;
        for (FilaCruda f : filas) {
            faltaCorte |= f.corte == null && f.fecha != null;
            faltaCosto |= f.costo <= 0 && f.hh > 0;
            faltaIdRec |= f.idRecurso <= 0 && f.valores.get("RECURSO PPTO") != null;
            faltaIdFaseo |= f.idFaseo <= 0 && !Texto.esVacio(f.faseo);
        }
        if (!(faltaCorte || faltaCosto || faltaIdRec || faltaIdFaseo)) {
            return;
        }
        List<ExtractorCatalogos.FilaBase> base = new ArrayList<>();
        for (FilaCruda f : filas) {
            Object rec = f.valores.get("RECURSO PPTO");
            base.add(new ExtractorCatalogos.FilaBase(rec == null ? null : Texto.aTexto(rec), f.valores.get("ID RECURSO"), f.costo, f.hh));
        }
        ExtractorCatalogos.Catalogos cat = new ExtractorCatalogos().extraer(libro, base);
        rep.setUsoHojaDatos(true);

        if (faltaCorte) {
            int n = 0;
            for (FilaCruda f : filas) {
                if (f.corte == null && f.fecha != null && cat.fechaCorte().containsKey(f.fecha)) {
                    f.corte = cat.fechaCorte().get(f.fecha);
                    n++;
                }
            }
            LocalDate maxF = null;
            for (FilaCruda f : filas) {
                if (f.fecha != null && (maxF == null || f.fecha.isAfter(maxF))) {
                    maxF = f.fecha;
                }
            }
            if (maxF != null) {
                for (FilaCruda f : filas) {
                    if (f.corte == null && f.fecha != null) {
                        long diasAtras = Fechas.diasEntre(f.fecha, maxF);
                        f.corte = maxF.minusDays(Math.floorDiv(diasAtras, 7) * 7);
                        n++;
                    }
                }
            }
            rep.sumarCortes(n);
        }
        if (faltaIdFaseo) {
            int n = 0;
            for (FilaCruda f : filas) {
                if (f.idFaseo <= 0 && !Texto.esVacio(f.faseo)) {
                    int id = cat.idFaseo().getOrDefault(Texto.normalizar(f.faseo), 0);
                    if (id > 0) {
                        f.idFaseo = id;
                        n++;
                    }
                }
            }
            rep.setIdFaseoReparados(n);
        }
        if (faltaIdRec && !cat.idRecurso().isEmpty()) {
            int n = 0;
            for (FilaCruda f : filas) {
                Object rec = f.valores.get("RECURSO PPTO");
                if (f.idRecurso <= 0 && rec != null) {
                    int id = cat.idRecurso().getOrDefault(Texto.normalizar(rec), 0);
                    if (id > 0) {
                        f.idRecurso = id;
                        n++;
                    }
                }
            }
            rep.setIdRecursoReparados(n);
        }
        if (faltaCosto && !cat.tarifa().isEmpty()) {
            int n = 0;
            for (FilaCruda f : filas) {
                if (f.costo <= 0 && f.hh > 0) {
                    double t = cat.tarifa().getOrDefault(Texto.normalizar(f.valores.get("RECURSO PPTO")), 0.0);
                    if (t > 0) {
                        f.costo = Numeros.redondear(f.hh * t, 2);
                        n++;
                    }
                }
            }
            rep.setCostosReparados(n);
        }
    }
}
