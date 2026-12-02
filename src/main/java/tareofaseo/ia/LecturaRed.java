package tareofaseo.ia;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.util.Tabla;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lo que la red espera ver en el corte frente a lo cargado (pestaña Red neuronal). */
public record LecturaRed(int filasAtipicas, int celdasVacias, Tabla comparacion) {

    public static LecturaRed calcular(BaseDatosTareo bd, LocalDate corte, PaqueteRed red, MapaHistorico hist) {
        Map<String, Double> esperado = new HashMap<>();
        Map<String, Double> cargado = new HashMap<>();
        int atip = 0;
        int vacias = 0;
        for (RegistroTareo r : bd.delCorte(corte)) {
            ReglaOficio reg = ClasificadorOficios.getInstancia().clasificar(r.getPuesto(), r.getArea(), r.categoriaNormalizada(), hist);
            Map<String, Double> pr = red.probabilidadesPermitidas(r.getFilaExcel(), reg, false);
            pr.forEach((f, p) -> esperado.merge(f, p * r.getHh(), Double::sum));
            String cur = r.faseoTexto();
            double max = pr.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
            if (!pr.isEmpty() && red.getClases().contains(cur) && pr.getOrDefault(cur, 0.0) < 0.05 && max >= 0.70) {
                atip++;
            }
            if (r.esFaseoVacio()) {
                vacias++;
            } else {
                cargado.merge(r.getFaseo(), r.getHh(), Double::sum);
            }
        }
        List<String> faseos = new ArrayList<>(cargado.keySet());
        esperado.keySet().stream().filter(f -> !cargado.containsKey(f)).forEach(faseos::add);
        faseos.sort((a, b) -> Double.compare(esperado.getOrDefault(b, 0.0), esperado.getOrDefault(a, 0.0)));
        Tabla t = new Tabla();
        for (String f : faseos) {
            Map<String, Object> m = new LinkedHashMap<>();
            double c = cargado.getOrDefault(f, 0.0);
            double e = esperado.getOrDefault(f, 0.0);
            m.put("FASEO MO", f);
            m.put("HH cargadas", c);
            m.put("HH que espera la red", e);
            m.put("Δ", c - e);
            t.agregar(m);
        }
        return new LecturaRed(atip, vacias, t);
    }
}
