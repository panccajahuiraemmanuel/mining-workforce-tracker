package tareofaseo.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

/** Parseo y formato de fechas (equivale a parsear_serie_fechas y a los strftime del Python). */
public final class Fechas {

    private static final LocalDate ORIGEN_EXCEL = LocalDate.of(1899, 12, 30);
    private static final List<DateTimeFormatter> FORMATOS = List.of(
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yy"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("d-M-yy"),
            DateTimeFormatter.ofPattern("d.M.yyyy"),
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy/M/d"));

    private Fechas() {
    }

    /** Convierte un valor de celda a fecha normalizada (sin hora). Devuelve null si no es fecha. */
    public static LocalDate parsear(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof LocalDate d) {
            return d;
        }
        if (valor instanceof LocalDateTime dt) {
            return dt.toLocalDate();
        }
        if (valor instanceof Date d) {
            return new java.sql.Date(d.getTime()).toLocalDate();
        }
        if (valor instanceof Number n) {
            double v = n.doubleValue();
            return (v >= 30000 && v <= 65000) ? desdeSerialExcel(v) : null;
        }
        String txt = valor.toString().trim();
        if (txt.isEmpty() || List.of("0", "nan", "None", "NaT").contains(txt)) {
            return null;
        }
        double num = Numeros.aNumero(txt);
        if (!Double.isNaN(num)) {
            return (num >= 30000 && num <= 65000) ? desdeSerialExcel(num) : null;
        }
        String soloFecha = txt.split("[ T]")[0];
        for (DateTimeFormatter f : FORMATOS) {
            try {
                return LocalDate.parse(soloFecha, f);
            } catch (DateTimeParseException ignorada) {
                // se prueba el siguiente formato
            }
        }
        return null;
    }

    public static LocalDate desdeSerialExcel(double serial) {
        return ORIGEN_EXCEL.plusDays((long) Math.floor(serial));
    }

    public static LocalDateTime desdeSerialExcelConHora(double serial) {
        long dias = (long) Math.floor(serial);
        long segundos = Math.round((serial - dias) * 86400.0);
        return ORIGEN_EXCEL.atStartOfDay().plusDays(dias).plusSeconds(segundos);
    }

    public static double aSerialExcel(LocalDate fecha) {
        return ChronoUnit.DAYS.between(ORIGEN_EXCEL, fecha);
    }

    /** dd/MM/yy */
    public static String corta(LocalDate f) {
        return formato(f, "dd/MM/yy", "");
    }

    /** dd/MM/yyyy */
    public static String larga(LocalDate f) {
        return formato(f, "dd/MM/yyyy", "");
    }

    /** dd/MM */
    public static String diaMes(LocalDate f) {
        return formato(f, "dd/MM", "?");
    }

    public static String formato(LocalDate f, String patron, String siNulo) {
        return f == null ? siNulo : f.format(DateTimeFormatter.ofPattern(patron));
    }

    /** Lee "dd/MM/yy" o "dd/MM/yyyy" (pd.to_datetime(dayfirst=True)). */
    public static LocalDate desdeTextoCorto(String txt) {
        return parsear(txt);
    }

    public static long diasEntre(LocalDate a, LocalDate b) {
        return ChronoUnit.DAYS.between(a, b);
    }
}
