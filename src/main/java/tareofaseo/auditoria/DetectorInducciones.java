package tareofaseo.auditoria;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.motor.Empaquetador;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Reglas obligatorias de etiqueta aplicadas a toda la BD (sección 7-B):
 * MINA T.DÍA / T.NOCHE → nunca Inducción (propone su faseo operativo); ANTAUTA → siempre Inducción.
 */
public class DetectorInducciones {

    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    /** detectar_falsas_inducciones_en_mina: primero las de mina, luego las de Antauta. */
    public List<CorreccionInduccion> detectar(BaseDatosTareo bd, MapaHistorico hist) {
        List<CorreccionInduccion> out = new ArrayList<>(detectarMina(bd, hist));
        for (RegistroTareo r : bd.getRegistros()) {
            if (!ReglasEtiqueta.esAntautaSinInduccion(r, bd.isTieneEtiqueta(), true)) {
                continue;
            }
            String actual = (r.getFaseo() != null && !List.of("", "nan").contains(r.getFaseo().trim())) ? r.getFaseo() : "(vacío)";
            out.add(new CorreccionInduccion(r.getFilaExcel(), Fechas.corta(r.getFecha()), Fechas.corta(r.getCorte()), r.getDni(),
                    r.getNombre(), r.getPuesto().trim(), r.getArea(), r.categoria(), r.getEtiqueta(), r.getHh(), r.getCosto(), actual,
                    Catalogo.INDUCCION, 116, "Regla obligatoria", 99.0,
                    "La etiqueta «" + Texto.aTexto(r.getEtiqueta()) + "» es ANTAUTA: siempre va en MO. Induccion personal"
                            + ("(vacío)".equals(actual) ? "." : " (estaba en " + Texto.corto(actual) + ")."),
                    Catalogo.REGLA_ANTAUTA));
        }
        return out;
    }

    /**
     * _detectar_falsas_mina: 1) misma semana, 2) historial propio (últimos 4 cortes ×2.5), 3) faseo base del oficio.
     * Solo acepta faseos que el oficio permite y nunca propone Inducción.
     */
    private List<CorreccionInduccion> detectarMina(BaseDatosTareo bd, MapaHistorico hist) {
        boolean etq = bd.isTieneEtiqueta();
        List<RegistroTareo> afect = bd.filtrar(r -> ReglasEtiqueta.esFalsaInduccion(r, etq));
        if (afect.isEmpty()) {
            return List.of();
        }
        Set<String> dnis = afect.stream().map(RegistroTareo::getDniKey).collect(Collectors.toSet());
        List<RegistroTareo> base = bd.filtrar(r -> dnis.contains(r.getDniKey()) && !ReglasEtiqueta.esFalsaInduccion(r, etq)
                && !r.esFaseoVacio() && !Catalogo.INDUCCION.equals(r.faseoTexto()) && r.getIdFaseo() != 116);
        Map<String, List<RegistroTareo>> porDni = Agrupador.agruparEnOrden(base, RegistroTareo::getDniKey);
        List<LocalDate> cortes = bd.cortes();
        Set<LocalDate> ult4 = new HashSet<>(cortes.subList(Math.max(0, cortes.size() - 4), cortes.size()));

        List<CorreccionInduccion> out = new ArrayList<>();
        for (RegistroTareo r : afect) {
            String puesto = r.getPuesto().trim();
            String cat = r.categoria();
            ReglaOficio reg = clasificador.clasificar(puesto, r.getArea(), cat, hist);
            List<String> perm = reg.getPermitidos().stream().filter(f -> !Catalogo.INDUCCION.equals(f)).toList();
            List<RegistroTareo> g = porDni.get(r.getDniKey());
            String fSel = null;
            String criterio = "";
            double conf = 0;
            String mot = "";
            Set<String> descartados = new TreeSet<>();
            if (g != null) {
                for (RegistroTareo x : g) {
                    if (!perm.contains(x.faseoTexto())) {
                        descartados.add(x.faseoTexto());
                    }
                }
                List<RegistroTareo> ok = g.stream().filter(x -> perm.contains(x.faseoTexto())).toList();
                List<RegistroTareo> misma = ok.stream().filter(x -> x.getCorte() != null && x.getCorte().equals(r.getCorte())).toList();
                if (!misma.isEmpty()) {
                    TreeMap<String, long[]> vc = new TreeMap<>();
                    for (RegistroTareo x : misma) {
                        long dist = (x.getFecha() == null || r.getFecha() == null) ? Long.MAX_VALUE
                                : Math.abs(Fechas.diasEntre(r.getFecha(), x.getFecha()));
                        long[] v = vc.computeIfAbsent(x.faseoTexto(), k -> new long[]{0, Long.MAX_VALUE});
                        v[0]++;
                        v[1] = Math.min(v[1], dist);
                    }
                    List<Map.Entry<String, long[]>> l = new ArrayList<>(vc.entrySet());
                    l.sort((a, b) -> a.getValue()[0] != b.getValue()[0] ? Long.compare(b.getValue()[0], a.getValue()[0])
                            : Long.compare(a.getValue()[1], b.getValue()[1]));
                    fSel = l.get(0).getKey();
                    criterio = "Misma semana";
                    conf = 95.0;
                    mot = "En esta semana trabajó " + l.get(0).getValue()[0] + " día(s) en " + Texto.corto(fSel) + "; se mantiene la continuidad.";
                } else if (!ok.isEmpty()) {
                    TreeMap<String, Double> w = new TreeMap<>();
                    for (RegistroTareo x : ok) {
                        w.merge(x.faseoTexto(), ult4.contains(x.getCorte()) ? 2.5 : 1.0, Double::sum);
                    }
                    LinkedHashMap<String, Double> dist = Agrupador.ordenarPorValorDesc(w);
                    fSel = dist.keySet().iterator().next();
                    double pct = dist.get(fSel) / dist.values().stream().mapToDouble(Double::doubleValue).sum();
                    criterio = "Historial propio";
                    conf = Numeros.redondear(65.0 + 30.0 * pct, 1);
                    mot = "Su historial operativo es " + Texto.fijo(pct * 100, 0) + "% " + Texto.corto(fSel) + " (" + ok.size() + " días válidos).";
                }
            }
            if (fSel == null) {
                fSel = Empaquetador.sinInduccion(reg.conPermitidos(perm.isEmpty() ? reg.getPermitidos() : perm));
                if (Catalogo.INDUCCION.equals(fSel)) {
                    fSel = Catalogo.OBRAS_PROVISIONALES;
                }
                criterio = "Oficio";
                conf = 55.0;
                mot = "Sin historial operativo válido: uso el faseo base de " + reg.getFamilia() + ".";
            }
            if (!descartados.isEmpty()) {
                mot += " Descarté " + descartados.stream().map(Texto::corto).collect(Collectors.joining(", ")) + " por no ser válido para su oficio.";
            }
            out.add(new CorreccionInduccion(r.getFilaExcel(), Fechas.corta(r.getFecha()), Fechas.corta(r.getCorte()), r.getDni(),
                    r.getNombre(), puesto, r.getArea(), cat, r.getEtiqueta(), r.getHh(), r.getCosto(), r.faseoTexto(), fSel,
                    Catalogo.idDe(fSel, 102), criterio, conf, mot, Catalogo.REGLA_MINA));
        }
        return out;
    }

    /** aplicar_correcciones_induccion: devuelve la BD corregida y las filas aplicadas. */
    public static Map<Integer, String> aplicar(BaseDatosTareo bd, List<CorreccionInduccion> correcciones) {
        Map<Integer, String> aplicadas = new LinkedHashMap<>();
        for (CorreccionInduccion c : correcciones) {
            RegistroTareo r = bd.porFila(c.filaExcel());
            if (r == null) {
                continue;
            }
            r.setFaseo(c.faseoCorregido());
            r.setIdFaseo(c.idCorregido());
            aplicadas.put(c.filaExcel(), c.faseoCorregido());
        }
        return aplicadas;
    }

    public static Tabla comoTabla(List<CorreccionInduccion> l) {
        List<Map<String, Object>> filas = new ArrayList<>();
        l.forEach(c -> filas.add(c.comoFila()));
        return Tabla.desdeFilas(filas);
    }

    /** {fila: faseo sugerido} de las detecciones pendientes. */
    public static Map<Integer, String> pendientes(List<CorreccionInduccion> l) {
        Map<Integer, String> m = new HashMap<>();
        l.forEach(c -> m.put(c.filaExcel(), c.faseoCorregido()));
        return m;
    }
}
