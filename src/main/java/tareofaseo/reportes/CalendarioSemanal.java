package tareofaseo.reportes;

import tareofaseo.analisis.PerfilHistorico;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Fechas;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** construir_calendario_semanal: faseo diario de cada trabajador en el corte, con su historial resumido. */
public class CalendarioSemanal extends VistaPersonaFecha {

    private final Map<String, PerfilHistorico> perfiles;

    public CalendarioSemanal(Map<String, PerfilHistorico> perfiles) {
        this.perfiles = perfiles == null ? Map.of() : perfiles;
    }

    public static Resultado construir(BaseDatosTareo completado, Map<String, PerfilHistorico> perfiles, boolean soloModificados, LocalDate corte) {
        LocalDate c = corte != null ? corte : completado.getRegistros().stream().map(RegistroTareo::getCorte)
                .filter(x -> x != null).max(LocalDate::compareTo).orElse(null);
        if (c == null) {
            return Resultado.vacio();
        }
        List<RegistroTareo> d = completado.filtrar(r -> c.equals(r.getCorte()) && r.getFecha() != null);
        if (soloModificados) {
            Set<String> mod = d.stream().filter(RegistroTareo::isCeldaCompletada).map(RegistroTareo::getDniKey).collect(Collectors.toSet());
            if (!mod.isEmpty()) {
                d = d.stream().filter(r -> mod.contains(r.getDniKey())).toList();
            }
        }
        return new CalendarioSemanal(perfiles).construir(d);
    }

    @Override
    protected String formatoFecha(LocalDate f) {
        return Fechas.diaMes(f);
    }

    @Override
    protected String celda(RegistroTareo r) {
        return r.getFaseo();
    }

    @Override
    protected String unir(List<String> celdas) {
        return String.join(" / ", new TreeSet<>(celdas));
    }

    @Override
    protected void completarInicio(Map<String, Object> fila, String dniKey, List<RegistroTareo> g) {
        fila.put("DNI", primero(g, RegistroTareo::getDni));
        fila.put("APELLIDOS Y NOMBRES", primero(g, RegistroTareo::getNombre));
        fila.put("PUESTO", primero(g, RegistroTareo::getPuesto));
        fila.put("AREA", primero(g, RegistroTareo::getArea));
        fila.put("RECURSO PPTO", primero(g, RegistroTareo::getRecursoPpto));
        PerfilHistorico p = perfiles.get(dniKey);
        fila.put("HISTORIAL_BD", p == null ? "Sin historial" : p.resumenTxt());
    }

    @Override
    protected void completarFinal(Map<String, Object> fila, List<RegistroTareo> g) {
        fila.put("HH Sem.", g.stream().mapToDouble(RegistroTareo::getHh).sum());
        fila.put("SALTOS", Math.max(0, distintos(g, RegistroTareo::getFaseo) - 1));
    }
}
