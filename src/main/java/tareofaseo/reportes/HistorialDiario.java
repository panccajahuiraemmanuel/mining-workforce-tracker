package tareofaseo.reportes;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.util.Fechas;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** construir_historial_dia_por_dia: matriz persona × fecha con «Faseo [ETIQUETA]»; ⟲ marca las filas corregidas. */
public class HistorialDiario extends VistaPersonaFecha {

    private final boolean conEtiqueta;
    private final Set<Integer> filasMarca;

    public HistorialDiario(boolean conEtiqueta, Set<Integer> filasMarca) {
        this.conEtiqueta = conEtiqueta;
        this.filasMarca = filasMarca == null ? Set.of() : filasMarca;
    }

    public static Resultado construir(BaseDatosTareo bd, Collection<LocalDate> cortes, Set<Integer> filasMarca) {
        List<RegistroTareo> d = bd.filtrar(r -> r.getFecha() != null && (cortes == null || cortes.isEmpty() || cortes.contains(r.getCorte())));
        return new HistorialDiario(bd.isTieneEtiqueta(), filasMarca).construir(d);
    }

    @Override
    protected String formatoFecha(LocalDate f) {
        return Fechas.corta(f);
    }

    @Override
    protected String celda(RegistroTareo r) {
        String c = (r.getFaseo() == null ? "(vacío)" : r.getFaseo()).replace("MO. ", "");
        if (conEtiqueta) {
            c += " [" + (r.getEtiqueta() == null ? "—" : r.getEtiqueta().trim()) + "]";
        }
        return filasMarca.contains(r.getFilaExcel()) ? "⟲ " + c : c;
    }

    @Override
    protected String unir(List<String> celdas) {
        return unirSinRepetir(celdas);
    }

    @Override
    protected void completarInicio(Map<String, Object> fila, String dniKey, List<RegistroTareo> g) {
        fila.put("DNI", primero(g, RegistroTareo::getDni));
        fila.put("APELLIDOS Y NOMBRES", primero(g, RegistroTareo::getNombre));
        fila.put("PUESTO", primero(g, RegistroTareo::getPuesto));
        fila.put("AREA", primero(g, RegistroTareo::getArea));
        fila.put("RECURSO PPTO", primero(g, RegistroTareo::getRecursoPpto));
    }

    @Override
    protected void completarFinal(Map<String, Object> fila, List<RegistroTareo> g) {
        fila.put("Dias", distintos(g, RegistroTareo::getFecha));
        fila.put("Total HH", g.stream().mapToDouble(RegistroTareo::getHh).sum());
        fila.put("Total COSTO", g.stream().mapToDouble(RegistroTareo::getCosto).sum());
        fila.put("Saltos", Math.max(0, distintos(g, RegistroTareo::getFaseo) - 1));
    }
}
