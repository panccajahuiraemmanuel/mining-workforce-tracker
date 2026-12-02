package tareofaseo.ui.graficos;

import java.awt.Color;
import java.util.List;

/** Una serie de datos con nombre y color (la usan los gráficos de líneas y de columnas). */
public record Serie(String nombre, List<Double> valores, Color color) {

    public Serie {
        valores = List.copyOf(valores);
    }

    public double maximo() {
        return valores.stream().mapToDouble(Double::doubleValue).max().orElse(0);
    }
}
