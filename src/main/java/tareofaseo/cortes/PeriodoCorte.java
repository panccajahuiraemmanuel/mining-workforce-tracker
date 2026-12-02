package tareofaseo.cortes;

import tareofaseo.modelo.Catalogo;
import tareofaseo.util.Fechas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Periodo de 7 días que cubre un corte: el corte del 09/11 cubre del 03/11 al 09/11. */
public record PeriodoCorte(LocalDate inicio, LocalDate fin) {

    public static PeriodoCorte de(LocalDate corte) {
        return new PeriodoCorte(corte.minusDays(Catalogo.DIAS_PERIODO - 1), corte);
    }

    public boolean contiene(LocalDate f) {
        return f != null && !f.isBefore(inicio) && !f.isAfter(fin);
    }

    public List<LocalDate> dias() {
        List<LocalDate> l = new ArrayList<>();
        for (LocalDate x = inicio; !x.isAfter(fin); x = x.plusDays(1)) {
            l.add(x);
        }
        return l;
    }

    /** «dd/MM–dd/MM». */
    public String texto() {
        return Fechas.formato(inicio, "dd/MM", "") + "–" + Fechas.formato(fin, "dd/MM", "");
    }

    /** _corte_para_fecha: el corte cuyo periodo contiene la fecha, o el siguiente día de corte de la semana. */
    public static LocalDate cortePara(LocalDate fecha, Collection<LocalDate> cortes) {
        List<LocalDate> orden = new ArrayList<>(cortes);
        orden.sort(null);
        for (LocalDate k : orden) {
            if (de(k).contiene(fecha)) {
                return k;
            }
        }
        if (orden.isEmpty()) {
            return null;
        }
        int wd = orden.get(orden.size() - 1).getDayOfWeek().getValue() - 1;
        int fw = fecha.getDayOfWeek().getValue() - 1;
        return fecha.plusDays(Math.floorMod(wd - fw, 7));
    }
}
