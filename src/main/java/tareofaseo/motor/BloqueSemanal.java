package tareofaseo.motor;

import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ReglaOficio;
import java.util.Comparator;
import java.util.List;

/**
 * Semana de un trabajador que hay que fasear (todas sus filas objetivo del corte) con su regla de oficio.
 * La prioridad hace que primero se asignen los oficios exclusivos y los que bloquean Mov. Tierras.
 */
public record BloqueSemanal(String dniKey, List<RegistroTareo> filas, ReglaOficio regla) {

    /** Orden de proceso: (prioridad, -HH). */
    public static final Comparator<BloqueSemanal> ORDEN =
            Comparator.comparingInt(BloqueSemanal::prioridad).thenComparingDouble(b -> -b.hh());

    public int prioridad() {
        return regla.isExclusivo() ? 0 : (regla.isBloqueaMovTierras() ? 1 : 2);
    }

    public double hh() {
        return filas.stream().mapToDouble(RegistroTareo::getHh).sum();
    }

    public RegistroTareo primera() {
        return filas.get(0);
    }

    public String categoria() {
        return primera().categoria();
    }
}
