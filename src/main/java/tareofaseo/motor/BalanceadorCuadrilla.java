package tareofaseo.motor;

import tareofaseo.analisis.PerfilHistorico;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Balanceo de cuadrilla (sección 7-G): ajusta la mezcla Capataz/Operario/Oficial/Peón de cada frente civil a su
 * proporción histórica moviendo SOLO filas que el código está llenando en esta corrida.
 */
public class BalanceadorCuadrilla {

    /** Tabla antes/después y número de reasignaciones. */
    public record Resultado(Tabla tabla, int movimientos) {
    }

    /** Fila de trabajo del balanceo. */
    private static final class Fila {
        final int fila;
        final String dniKey;
        final String cat;
        final double hh;
        final boolean decidida;
        final RegistroTareo registro;
        String faseo;

        Fila(RegistroTareo r, boolean decidida, String faseo) {
            this.fila = r.getFilaExcel();
            this.dniKey = r.getDniKey();
            this.cat = r.categoriaNormalizada();
            this.hh = r.getHh();
            this.decidida = decidida;
            this.registro = r;
            this.faseo = faseo;
        }
    }

    /** Candidato a mover. */
    private record Movimiento(double score, String dniKey, String otroFaseo, double hh) {
    }

    private static final Set<String> FIJOS = Set.of(Catalogo.INDUCCION, Catalogo.OPERADORES);
    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    private List<Fila> d;
    private double j;

    /** shares_cuadrilla_historicos: 50% semana anterior + 50% mediana de las últimas N. */
    public static Map<String, Map<String, Double>> sharesHistoricos(BaseDatosTareo df, LocalDate corte, int nBase) {
        List<RegistroTareo> h = df.filtrar(r -> r.getCorte() != null && r.getCorte().isBefore(corte) && !r.esFaseoVacio());
        if (h.isEmpty()) {
            return Map.of();
        }
        TreeSet<LocalDate> cs = new TreeSet<>();
        h.forEach(r -> cs.add(r.getCorte()));
        List<LocalDate> lc = new ArrayList<>(cs);
        List<LocalDate> cortes = lc.subList(Math.max(0, lc.size() - nBase), lc.size());
        TreeMap<String, TreeMap<LocalDate, double[]>> g = new TreeMap<>();
        for (RegistroTareo r : h) {
            int ic = Catalogo.CATEGORIAS.indexOf(r.categoriaNormalizada());
            if (!cortes.contains(r.getCorte()) || ic < 0) {
                continue;
            }
            g.computeIfAbsent(r.faseoTexto(), k -> new TreeMap<>()).computeIfAbsent(r.getCorte(), k -> new double[4])[ic] += r.getHh();
        }
        Map<String, Map<String, Double>> out = new LinkedHashMap<>();
        for (Map.Entry<String, TreeMap<LocalDate, double[]>> e : g.entrySet()) {
            List<double[]> filas = new ArrayList<>();
            LocalDate ultimo = null;
            for (Map.Entry<LocalDate, double[]> x : e.getValue().entrySet()) {
                double s = x.getValue()[0] + x.getValue()[1] + x.getValue()[2] + x.getValue()[3];
                if (s > 0) {
                    filas.add(new double[]{x.getValue()[0] / s, x.getValue()[1] / s, x.getValue()[2] / s, x.getValue()[3] / s});
                    ultimo = x.getKey();
                }
            }
            if (filas.size() < 2) {
                continue;
            }
            double[] med = new double[4];
            for (int c = 0; c < 4; c++) {
                List<Double> col = new ArrayList<>();
                for (double[] f : filas) {
                    col.add(f[c]);
                }
                med[c] = Numeros.mediana(col);
            }
            double[] prev = cortes.get(cortes.size() - 1).equals(ultimo) ? filas.get(filas.size() - 1) : med;
            double[] s = new double[4];
            double tot = 0;
            for (int c = 0; c < 4; c++) {
                s[c] = 0.5 * prev[c] + 0.5 * med[c];
                tot += s[c];
            }
            if (tot > 0) {
                Map<String, Double> m = new LinkedHashMap<>();
                for (int c = 0; c < 4; c++) {
                    m.put(Catalogo.CATEGORIAS.get(c), s[c] / tot);
                }
                out.put(e.getKey(), m);
            }
        }
        return out;
    }

    public Resultado balancear(BaseDatosTareo df, LocalDate corte, EstadoDecisiones est, MapaHistorico hist,
                               Map<String, PerfilHistorico> perfiles, double jornada) {
        List<String> faseos = Catalogo.FASEOS_CIVILES;
        this.j = Math.max(1.0, jornada);
        Map<String, Map<String, Double>> shares = sharesHistoricos(df, corte, 6);
        List<RegistroTareo> delCorte = df.delCorte(corte);
        if (delCorte.isEmpty() || shares.isEmpty()) {
            return new Resultado(Tabla.vacia(), 0);
        }
        d = new ArrayList<>();
        for (RegistroTareo r : delCorte) {
            boolean dec = est.tieneDecision(r.getFilaExcel());
            d.add(new Fila(r, dec, dec ? est.decision(r.getFilaExcel()) : r.faseoTexto()));
        }
        Map<String, Double> antes = new HashMap<>();
        Map<String, Double> totRef = new HashMap<>();
        for (String f : faseos) {
            for (String c : Catalogo.CATEGORIAS) {
                antes.put(f + "|" + c, hh(f, c));
            }
            totRef.put(f, hh(f, null));
        }
        int nMov = 0;
        for (String f : faseos) {
            Map<String, Double> sh = shares.get(f);
            if (sh == null || totRef.getOrDefault(f, 0.0) < 2 * j) {
                continue;
            }
            double total = totRef.get(f);
            for (int it = 0; it < 40; it++) {
                Map<String, Double> gaps = new HashMap<>();
                Map<String, Double> umbral = new HashMap<>();
                for (String c : Catalogo.CATEGORIAS) {
                    gaps.put(c, sh.get(c) * total - hh(f, c));
                    umbral.put(c, Math.max(j, Catalogo.TOLERANCIA_CUADRILLA * sh.get(c) * total));
                }
                boolean hizo = traerFaltante(f, sh, total, gaps, umbral, shares, totRef, faseos, est, hist, perfiles);
                if (!hizo) {
                    hizo = sacarSobrante(f, sh, total, gaps, umbral, shares, totRef, faseos, est, hist, perfiles);
                }
                if (hizo) {
                    nMov++;
                } else {
                    break;
                }
            }
        }
        Tabla t = new Tabla(List.of("FASEO MO", "CATEGORÍA", "% real (semanas previas)", "HH antes del balance", "HH después", "% después", "Δ HH"));
        for (String f : faseos) {
            if (!shares.containsKey(f) || totRef.getOrDefault(f, 0.0) <= 0) {
                continue;
            }
            double tDesp = hh(f, null);
            for (String c : Catalogo.CATEGORIAS) {
                double despues = hh(f, c);
                t.agregarValores(f, c, Numeros.redondear(shares.get(f).get(c) * 100, 1), Numeros.redondear(antes.get(f + "|" + c), 1),
                        Numeros.redondear(despues, 1), tDesp != 0 ? Numeros.redondear(despues / tDesp * 100, 1) : 0.0,
                        Numeros.redondear(despues - antes.get(f + "|" + c), 1));
            }
        }
        return new Resultado(t, nMov);
    }

    private double hh(String f, String c) {
        double s = 0;
        for (Fila x : d) {
            if (x.faseo.equals(f) && (c == null || x.cat.equals(c))) {
                s += x.hh;
            }
        }
        return s;
    }

    private int flexible(String dk) {
        boolean alguna = false;
        boolean todas = true;
        boolean hay = false;
        for (Fila x : d) {
            if (x.dniKey.equals(dk) && !FIJOS.contains(x.faseo)) {
                hay = true;
                alguna |= x.decidida;
                todas &= x.decidida;
            }
        }
        if (!hay || !alguna) {
            return 0;
        }
        return todas ? 2 : 1;
    }

    private void mover(String dk, String desde, String hacia, String motivo, EstadoDecisiones est) {
        for (Fila x : d) {
            if (x.dniKey.equals(dk) && x.decidida && x.faseo.equals(desde)) {
                est.cambiar(x.fila, hacia, motivo);
                est.setScore(x.fila, Math.min(est.score(x.fila, 80.0), 85.0));
                x.faseo = hacia;
            }
        }
        Traza t = est.traza(dk);
        if (t != null) {
            t.corregir(hacia, motivo);
        }
    }

    private TreeMap<String, List<Fila>> agrupar(java.util.function.Predicate<Fila> cond) {
        List<Fila> l = new ArrayList<>();
        for (Fila x : d) {
            if (cond.test(x)) {
                l.add(x);
            }
        }
        return Agrupador.agrupar(l, x -> x.dniKey);
    }

    private boolean traerFaltante(String f, Map<String, Double> sh, double total, Map<String, Double> gaps, Map<String, Double> umbral,
                                  Map<String, Map<String, Double>> shares, Map<String, Double> totRef, List<String> faseos,
                                  EstadoDecisiones est, MapaHistorico hist, Map<String, PerfilHistorico> perfiles) {
        List<String> orden = new ArrayList<>(Catalogo.CATEGORIAS);
        orden.sort(Comparator.comparingDouble(c -> -gaps.get(c)));
        for (String c : orden) {
            if (gaps.get(c) <= umbral.get(c)) {
                break;
            }
            List<Movimiento> cands = new ArrayList<>();
            for (Map.Entry<String, List<Fila>> e : agrupar(x -> x.decidida && x.cat.equals(c) && !x.faseo.equals(f) && !FIJOS.contains(x.faseo)).entrySet()) {
                String dk = e.getKey();
                int flex = flexible(dk);
                if (flex == 0) {
                    continue;
                }
                RegistroTareo r0 = e.getValue().get(0).registro;
                ReglaOficio reg = clasificador.clasificar(r0.getPuesto(), r0.getArea(), c, hist);
                if (!reg.getPermitidos().contains(f)) {
                    continue;
                }
                String donante = Agrupador.moda(e.getValue().stream().map(x -> x.faseo).toList());
                double hhW = e.getValue().stream().filter(x -> x.faseo.equals(donante)).mapToDouble(x -> x.hh).sum();
                if (faseos.contains(donante) && shares.containsKey(donante)) {
                    double objD = shares.get(donante).get(c) * totRef.getOrDefault(donante, 0.0);
                    if (hh(donante, c) - hhW < objD - Math.max(j, Catalogo.TOLERANCIA_CUADRILLA * objD)) {
                        continue;
                    }
                }
                double sc = (flex == 2 ? 1.0 : 0.0) + 0.5 * perfiles.getOrDefault(dk, PerfilHistorico.VACIO).pesoEn(f)
                        + 0.3 * reg.afinidad(f, 0.45) + 0.2 * (hhW <= gaps.get(c) * 1.3 ? 1.0 : 0.0);
                cands.add(new Movimiento(sc, dk, donante, hhW));
            }
            if (!cands.isEmpty()) {
                cands.sort((a, b) -> Double.compare(b.score(), a.score()));
                Movimiento m = cands.get(0);
                if (m.hh() > gaps.get(c) * 1.8 && hh(f, c) > 0) {
                    continue;
                }
                mover(m.dniKey(), m.otroFaseo(), f, "Balance de cuadrilla · " + Texto.corto(f) + " tenía " + Texto.miles(hh(f, c)) + " HH de " + c
                        + " y su proporción real es " + Texto.fijo(sh.get(c) * 100, 0) + "% (~" + Texto.miles(sh.get(c) * total)
                        + " HH): se trae desde " + Texto.corto(m.otroFaseo()), est);
                return true;
            }
        }
        return false;
    }

    private boolean sacarSobrante(String f, Map<String, Double> sh, double total, Map<String, Double> gaps, Map<String, Double> umbral,
                                  Map<String, Map<String, Double>> shares, Map<String, Double> totRef, List<String> faseos,
                                  EstadoDecisiones est, MapaHistorico hist, Map<String, PerfilHistorico> perfiles) {
        List<String> orden = new ArrayList<>(Catalogo.CATEGORIAS);
        orden.sort(Comparator.comparingDouble(gaps::get));
        for (String c : orden) {
            if (-gaps.get(c) <= umbral.get(c)) {
                break;
            }
            List<Movimiento> cands = new ArrayList<>();
            for (Map.Entry<String, List<Fila>> e : agrupar(x -> x.decidida && x.cat.equals(c) && x.faseo.equals(f)).entrySet()) {
                String dk = e.getKey();
                int flex = flexible(dk);
                if (flex == 0) {
                    continue;
                }
                double hhW = e.getValue().stream().mapToDouble(x -> x.hh).sum();
                if (hh(f, c) - hhW < sh.get(c) * total - umbral.get(c)) {
                    continue;
                }
                RegistroTareo r0 = e.getValue().get(0).registro;
                ReglaOficio reg = clasificador.clasificar(r0.getPuesto(), r0.getArea(), c, hist);
                List<String> alts = reg.getPermitidos().stream().filter(x -> !x.equals(f) && !x.equals(Catalogo.INDUCCION)).toList();
                if (alts.isEmpty()) {
                    continue;
                }
                PerfilHistorico perf = perfiles.getOrDefault(dk, PerfilHistorico.VACIO);
                String destino = null;
                double mejor = Double.NEGATIVE_INFINITY;
                for (String x : alts) {
                    double v = valorDestino(x, c, perf, shares, totRef, faseos);
                    if (v > mejor) {
                        mejor = v;
                        destino = x;
                    }
                }
                Double gapD = (shares.containsKey(destino) && faseos.contains(destino))
                        ? shares.get(destino).get(c) * totRef.getOrDefault(destino, 0.0) - hh(destino, c) : null;
                double histD = perf.pesoEn(destino);
                if (!((gapD != null && gapD >= 0.5 * hhW) || (gapD == null && histD >= 0.20))) {
                    continue;
                }
                cands.add(new Movimiento(mejor + (flex == 2 ? 1.0 : 0.0), dk, destino, hhW));
            }
            if (!cands.isEmpty()) {
                cands.sort((a, b) -> Double.compare(b.score(), a.score()));
                Movimiento m = cands.get(0);
                mover(m.dniKey(), f, m.otroFaseo(), "Balance de cuadrilla · " + Texto.corto(f) + " tenía " + Texto.miles(hh(f, c)) + " HH de " + c
                        + " y su proporción real es " + Texto.fijo(sh.get(c) * 100, 0) + "% (~" + Texto.miles(sh.get(c) * total)
                        + " HH): se reubica en " + Texto.corto(m.otroFaseo()), est);
                return true;
            }
        }
        return false;
    }

    private double valorDestino(String x, String c, PerfilHistorico perf, Map<String, Map<String, Double>> shares,
                                Map<String, Double> totRef, List<String> faseos) {
        double gapX = (shares.containsKey(x) && faseos.contains(x)) ? shares.get(x).get(c) * totRef.getOrDefault(x, 0.0) - hh(x, c) : 0.0;
        return (gapX > 0 ? 1.0 : 0.0) + perf.pesoEn(x);
    }
}
