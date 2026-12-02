package tareofaseo.motor;

import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.ia.PaqueteRed;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Numeros;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Faseo con la red neuronal: un faseo por persona-semana elegido por probabilidad media de la red (75%)
 * + brecha APU (25%), siempre dentro de las reglas de oficio (ejecutar_modo_red).
 */
public class ModoRedNeuronal extends ModoFaseo {

    /** Qué filas re-fasea el modo. */
    public enum Alcance { VACIAS, ANOMALIAS, SEMANA }

    private final PaqueteRed red;
    private final Alcance alcance;

    public ModoRedNeuronal(PaqueteRed red, Alcance alcance) {
        if (red == null) {
            throw new IllegalArgumentException("Primero hay que entrenar la red para el corte de trabajo");
        }
        this.red = red;
        this.alcance = alcance;
    }

    @Override
    public String nombre() {
        return "Red neuronal · Faseo del corte";
    }

    @Override
    protected Set<Integer> seleccionarObjetivo(BaseDatosTareo df, ResultadoTareo tareo, LocalDate corte) {
        Set<Integer> obj = new HashSet<>();
        boolean etq = df.isTieneEtiqueta();
        List<RegistroTareo> delCorte = df.delCorte(corte);
        for (RegistroTareo r : delCorte) {
            boolean incluir = alcance == Alcance.SEMANA
                    ? !Catalogo.OPERADORES.equals(r.faseoTexto())
                    : r.esFaseoVacio() || r.tieneColorAmarillo() || ReglasEtiqueta.esFalsaInduccion(r, etq)
                      || ReglasEtiqueta.esAntautaSinInduccion(r, etq, true);
            if (incluir) {
                obj.add(r.getFilaExcel());
            }
        }
        if (alcance == Alcance.ANOMALIAS) {
            Set<Integer> anom = new HashSet<>(tareo.getFilasAnomaliasBlancas());
            anom.addAll(tareo.getFilasAnomaliasAmarillas());
            for (RegistroTareo r : delCorte) {
                if (r.esFaseoVacio() || obj.contains(r.getFilaExcel()) || !red.tienePrediccion(r.getFilaExcel())
                        || !red.getClases().contains(r.faseoTexto())) {
                    continue;
                }
                ReglaOficio reg = clasificador.clasificar(r.getPuesto(), r.getArea(), r.categoria(), tareo.getHistorico());
                Map<String, Double> p = red.probabilidadesPermitidas(r.getFilaExcel(), reg, false);
                if (!p.isEmpty() && p.getOrDefault(r.faseoTexto(), 0.0) < 0.05
                        && p.values().stream().mapToDouble(Double::doubleValue).max().orElse(0) >= 0.70) {
                    anom.add(r.getFilaExcel());
                }
            }
            obj.addAll(anom);
        }
        return obj;
    }

    @Override
    protected void asignar(List<BloqueSemanal> bloques, Contexto ctx) {
        boolean sinCtx = alcance == Alcance.SEMANA;
        for (BloqueSemanal b : bloques) {
            String cat = b.categoria();
            double hhB = Math.max(1.0, b.hh());
            Map<String, double[]> suma = new LinkedHashMap<>();
            for (RegistroTareo r : b.filas()) {
                Map<String, Double> p = red.probabilidadesPermitidas(r.getFilaExcel(), b.regla(), sinCtx);
                p.forEach((f, v) -> {
                    double[] acc = suma.computeIfAbsent(f, k -> new double[2]);
                    acc[0] += v;
                    acc[1]++;
                });
            }
            String fSel;
            String motivo;
            double conf;
            Traza traza;
            if (suma.isEmpty()) {
                SelectorFaseoSemanal.Decision d = selector.elegir(cat, hhB, b.regla(), ctx.tareo().perfil(b.dniKey()), ctx.contabilidad());
                fSel = d.faseo();
                conf = d.confianza();
                motivo = "Sin predicción de la red (faseo no aprendido) · " + d.motivo();
                traza = d.traza();
            } else {
                List<Candidato> cands = new ArrayList<>();
                for (Map.Entry<String, double[]> e : suma.entrySet()) {
                    double p = e.getValue()[0] / e.getValue()[1];
                    Double defi = ctx.contabilidad().deficit(e.getKey(), cat);
                    double need = defi == null ? 0.0 : Numeros.limitar(defi / hhB, -1.0, 1.0);
                    cands.add(new Candidato(e.getKey(), Numeros.redondear(0.75 * p + 0.25 * need, 4), Numeros.redondear(p, 3), 0.0, need, 0.0, defi));
                }
                cands.sort((x, y) -> Double.compare(y.score(), x.score()));
                Candidato best = cands.get(0);
                Candidato s2 = cands.size() > 1 ? cands.get(1) : null;
                double margen = best.score() - (s2 == null ? 0.0 : s2.score());
                conf = Numeros.redondear(Math.max(5.0, Math.min(99.0, 100 * (0.65 * best.hist() + 0.35 * Math.min(1.0, margen / 0.25)))), 1);
                fSel = best.faseo();
                double def = best.deficit() == null ? 0.0 : best.deficit();
                motivo = "Red neuronal: " + Texto.fijo(best.hist() * 100, 0) + "% " + Texto.corto(fSel)
                        + (def > 0 ? " · brecha APU " + Texto.miles(def) + " HH" : "")
                        + (s2 != null ? " · alternativa " + Texto.corto(s2.faseo()) + " (" + Texto.fijo(s2.hist() * 100, 0) + "%)" : "")
                        + " · " + b.regla().getFamilia();
                Map<String, Double> pesos = new LinkedHashMap<>();
                pesos.put("hist", 0.75);
                pesos.put("need", 0.25);
                traza = new Traza("Red neuronal", fSel, conf, motivo, cands.subList(0, Math.min(3, cands.size())), pesos,
                        ctx.tareo().perfil(b.dniKey()).totalDiasHist());
            }
            asignarBloque(b, fSel, motivo, conf, ctx);
            ctx.estado().registrarTraza(b.dniKey(), traza);
        }
    }
}
