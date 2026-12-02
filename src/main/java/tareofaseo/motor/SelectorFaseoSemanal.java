package tareofaseo.motor;

import tareofaseo.analisis.PerfilHistorico;
import tareofaseo.modelo.Catalogo;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.util.Numeros;
import tareofaseo.util.Texto;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Elige UN ÚNICO faseo para toda la semana de un trabajador (0 saltos entre días) combinando historial,
 * continuidad, brecha APU y afinidad del oficio con pesos adaptativos (_elegir_faseo_semanal_bloque).
 */
public class SelectorFaseoSemanal {

    /** Resultado de la elección. */
    public record Decision(String faseo, String motivo, double confianza, Traza traza) {
    }

    public Decision elegir(String categoria, double hhBloque, ReglaOficio reg, PerfilHistorico perf, FuenteDeficit deficit) {
        List<String> perm = new ArrayList<>();
        for (String f : reg.getPermitidos()) {
            if (!Catalogo.INDUCCION.equals(f)) {
                perm.add(f);
            }
        }
        if (perm.isEmpty()) {
            perm = reg.getPermitidos();
        }
        Map<String, Double> dist = perf.distribucion();
        String corteAnt = perf.corteAntFaseo();
        String ultVal = perf.ultimoValido();
        int nHist = perf.totalDiasHist();

        double fiab = Math.min(1.0, nHist / Catalogo.DIAS_HIST_FIABLE);
        Map<String, Double> pesos = new LinkedHashMap<>();
        pesos.put("hist", 0.40 * fiab);
        pesos.put("cont", (corteAnt != null || ultVal != null) ? 0.20 : 0.0);
        pesos.put("need", 0.25);
        pesos.put("afin", 0.15);
        double libre = 1.0 - pesos.values().stream().mapToDouble(Double::doubleValue).sum();
        pesos.put("need", pesos.get("need") + 0.6 * libre);
        pesos.put("afin", pesos.get("afin") + 0.4 * libre);

        double hhB = Math.max(hhBloque, 1.0);
        List<Candidato> cands = new ArrayList<>();
        for (String f : perm) {
            Double defi = deficit.deficit(f, categoria);
            double sNeed = defi == null ? 0.0 : Numeros.limitar(defi / hhB, -1.0, 1.0);
            double sHist = dist.getOrDefault(f, 0.0);
            double sCont = f.equals(corteAnt) ? 1.0 : (f.equals(ultVal) ? 0.70 : 0.0);
            double sAfin = reg.afinidad(f, 0.45);
            double score = pesos.get("hist") * sHist + pesos.get("cont") * sCont + pesos.get("need") * sNeed + pesos.get("afin") * sAfin;
            cands.add(new Candidato(f, Numeros.redondear(score, 4), sHist, sCont, sNeed, sAfin, defi));
        }
        if (cands.isEmpty()) {
            String f = reg.getDefecto();
            Traza t = new Traza("Regla", f, 50.0, "Sin candidatos permitidos", List.of(), pesos, nHist);
            return new Decision(f, Texto.corto(f) + " por regla por defecto · " + reg.getFamilia(), 50.0, t);
        }
        cands.sort((a, b) -> Double.compare(b.score(), a.score()));
        Candidato best = cands.get(0);
        Candidato second = cands.size() > 1 ? cands.get(1) : null;
        double margen = best.score() - (second == null ? 0.0 : second.score());
        double conf = confianza(best.score(), margen, fiab);
        String motivo = explicar(best, second, pesos, reg, categoria);
        Map<String, Double> pesosR = new LinkedHashMap<>();
        pesos.forEach((k, v) -> pesosR.put(k, Numeros.redondear(v, 3)));
        Traza t = new Traza("Motor", best.faseo(), conf, motivo, cands.subList(0, Math.min(3, cands.size())), pesosR, nHist);
        return new Decision(best.faseo(), motivo, conf, t);
    }

    /** 0–100: calidad de la mejor opción, margen frente a la segunda y evidencia disponible. */
    public static double confianza(double score, double margen, double fiabHist) {
        double c = 100.0 * (0.50 * Numeros.limitar(score, 0, 1) + 0.30 * Numeros.limitar(margen / 0.25, 0, 1) + 0.20 * fiabHist);
        return Numeros.redondear(Math.max(5.0, Math.min(99.0, c)), 1);
    }

    private static String explicar(Candidato best, Candidato second, Map<String, Double> pesos, ReglaOficio reg, String cat) {
        Map<String, String> textos = new LinkedHashMap<>();
        textos.put("hist", "historial del DNI (" + Texto.fijo(best.hist() * 100, 0) + "% en " + Texto.corto(best.faseo()) + ")");
        textos.put("cont", best.cont() >= 1.0 ? "continuidad con el corte anterior" : "continuidad con su último faseo válido");
        double d = best.deficit() == null ? 0.0 : best.deficit();
        textos.put("need", d > 0 ? "cubre brecha APU de " + cat + " (" + Texto.miles(d) + " HH pendientes)" : "frente sin meta APU (neutral)");
        textos.put("afin", "afinidad natural del oficio");
        List<Map.Entry<String, Double>> aportes = new ArrayList<>();
        for (String k : pesos.keySet()) {
            aportes.add(Map.entry(k, pesos.get(k) * best.componente(k)));
        }
        aportes.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<String> claves = new ArrayList<>();
        for (Map.Entry<String, Double> e : aportes) {
            if (e.getValue() > 0.01) {
                claves.add(e.getKey());
            }
        }
        String principal = claves.isEmpty() ? "regla por defecto del oficio" : textos.get(claves.get(0));
        String apoyo = claves.size() > 1 ? "; apoyo: " + textos.get(claves.get(1)) : "";
        String alt = second == null ? "" : " · alternativa: " + Texto.corto(second.faseo()) + " (−" + Texto.fijo(best.score() - second.score(), 2) + ")";
        return Texto.corto(best.faseo()) + " por " + principal + apoyo + alt + " · " + reg.getFamilia();
    }
}
