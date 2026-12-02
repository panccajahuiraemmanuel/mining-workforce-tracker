package tareofaseo.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Utilidades numéricas: parseo seguro, redondeos y estadísticos (mediana, media). */
public final class Numeros {

    private Numeros() {
    }

    /** parsear_numero_seguro: entiende "1.234,56", "1,234.56", "S/ 12", etc. Devuelve NaN si no puede. */
    public static double parsearSeguro(Object valor) {
        if (valor == null) {
            return Double.NaN;
        }
        if (valor instanceof Number n) {
            return n.doubleValue();
        }
        if (valor instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        String s = valor.toString().trim().replace("$", "").replace("S/", "").replace(" ", "");
        if (s.isEmpty()) {
            return Double.NaN;
        }
        if (s.contains(",") && s.contains(".")) {
            s = s.lastIndexOf(',') > s.lastIndexOf('.') ? s.replace(".", "").replace(",", ".") : s.replace(",", "");
        } else if (s.contains(",")) {
            String[] partes = s.split(",", -1);
            s = (partes.length == 2 && partes[1].length() <= 2) ? s.replace(",", ".") : s.replace(",", "");
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** pd.to_numeric(errors="coerce"): solo números o texto numérico estricto. */
    public static double aNumero(Object valor) {
        if (valor == null) {
            return Double.NaN;
        }
        if (valor instanceof Number n) {
            return n.doubleValue();
        }
        if (valor instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        try {
            return Double.parseDouble(valor.toString().trim());
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Igual que aNumero pero con 0 cuando no es número (fillna(0)). */
    public static double aNumeroOCero(Object valor) {
        double v = aNumero(valor);
        return Double.isNaN(v) ? 0.0 : v;
    }

    /** round() de Python (redondeo bancario) con n decimales. */
    public static double redondear(double valor, int decimales) {
        if (Double.isNaN(valor) || Double.isInfinite(valor)) {
            return valor;
        }
        return new BigDecimal(Double.toString(valor)).setScale(decimales, RoundingMode.HALF_EVEN).doubleValue();
    }

    /** redondear_jornada: múltiplo de la jornada más cercano. */
    public static double redondearJornada(double valor, double jornadaH) {
        double j = Math.max(1.0, jornadaH);
        return Math.rint(valor / j) * j;
    }

    public static double limitar(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    /** Mediana ignorando NaN; NaN si no hay datos. */
    public static double mediana(Collection<Double> valores) {
        List<Double> v = new ArrayList<>();
        for (Double d : valores) {
            if (d != null && !d.isNaN()) {
                v.add(d);
            }
        }
        if (v.isEmpty()) {
            return Double.NaN;
        }
        v.sort(Double::compare);
        int n = v.size();
        return n % 2 == 1 ? v.get(n / 2) : (v.get(n / 2 - 1) + v.get(n / 2)) / 2.0;
    }

    /** Media ignorando NaN; NaN si no hay datos. */
    public static double media(Collection<Double> valores) {
        double s = 0;
        int n = 0;
        for (Double d : valores) {
            if (d != null && !d.isNaN()) {
                s += d;
                n++;
            }
        }
        return n == 0 ? Double.NaN : s / n;
    }

    public static double suma(Collection<Double> valores) {
        double s = 0;
        for (Double d : valores) {
            if (d != null && !d.isNaN()) {
                s += d;
            }
        }
        return s;
    }

    public static boolean esNumero(double v) {
        return !Double.isNaN(v);
    }
}
