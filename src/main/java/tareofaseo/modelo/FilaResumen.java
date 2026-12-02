package tareofaseo.modelo;

import java.time.LocalDate;

/** Una fila de la tabla dinámica Resumen: corte × faseo × recurso con sus sumas de HH y costo. */
public record FilaResumen(LocalDate corte, int idFaseo, String faseo, int idRecurso, String recurso,
                          double hh, double costo, int completados) {
}
