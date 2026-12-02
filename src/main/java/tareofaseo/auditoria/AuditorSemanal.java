package tareofaseo.auditoria;

import tareofaseo.analisis.AnalizadorTareo;
import tareofaseo.analisis.PerfilHistorico;
import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenApu;
import tareofaseo.ia.EntrenadorRed;
import tareofaseo.ia.PaqueteRed;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.Mensaje;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.motor.FuenteDeficit;
import tareofaseo.motor.SelectorFaseoSemanal;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Auditor semanal analítico (sección 7-C): compara cualquier corte contra su propio historial y propone
 * correcciones solo donde hay evidencia (falsas inducciones, celdas vacías, oficios inválidos, saltos,
 * patrones atípicos de la red y categorías faltantes en la cuadrilla).
 */
public class AuditorSemanal {

    /** Resultado de auditar un corte. */
    public record ResultadoCorte(List<PropuestaCorreccion> propuestas, List<Mensaje> hallazgos, MatrizComposicion matriz, int salud) {
    }

    /** Resultado de auditar varios cortes (encadenados o no). */
    public record Resultado(Map<String, ResultadoCorte> cortes, List<PropuestaCorreccion> propuestas) {
    }

    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    /** auditar_cortes: audita en orden cronológico; con «encadenar» aplica en borrador lo seguro antes del siguiente. */
    public Resultado auditarCortes(BaseDatosTareo bd, List<LocalDate> cortes, ResumenApu apu, double jornada, boolean encadenar,
                                   boolean usarRed, int epocasRed, boolean estricto) {
        BaseDatosTareo work = bd.copia();
        List<PropuestaCorreccion> props = new ArrayList<>();
        Map<String, ResultadoCorte> out = new LinkedHashMap<>();
        List<LocalDate> orden = new ArrayList<>(cortes);
        orden.sort(Comparator.naturalOrder());
        for (LocalDate corte : orden) {
            ResultadoTareo tareoC = new AnalizadorTareo().analizar(work, corte);
            PaqueteRed red = usarRed ? new EntrenadorRed().entrenar(work, corte, tareoC.getHistorico(), epocasRed, 64, 12, 60000, false, 7) : null;
            ResultadoCorte rc = auditarCorte(work, corte, tareoC, apu, jornada, red);
            props.addAll(rc.propuestas());
            out.put(Fechas.corta(corte), rc);
            if (encadenar) {
                for (PropuestaCorreccion p : rc.propuestas()) {
                    if (seAplica(p.getConfianza(), p.getTipo(), estricto)) {
                        work.porFila(p.getFilaExcel()).setFaseo(p.getFaseoPropuesto());
                    }
                }
            }
        }
        for (PropuestaCorreccion p : props) {
            p.setAplicar(seAplica(p.getConfianza(), p.getTipo(), estricto));
            p.setClase(Catalogo.TIPOS_OBLIGATORIOS.contains(p.getTipo()) ? "Obligatoria" : "Sugerencia (lo ya cargado)");
        }
        return new Resultado(out, props);
    }

    /** Con política estricta solo se marcan las celdas vacías y las reglas obligatorias de etiqueta. */
    public static boolean seAplica(double conf, String tipo, boolean estricto) {
        if (estricto) {
            return conf >= Catalogo.UMBRAL_CONFIANZA_REVISION && Catalogo.TIPOS_OBLIGATORIOS.contains(tipo);
        }
        return conf >= Catalogo.UMBRAL_CONFIANZA_REVISION && !"Red: patrón atípico".equals(tipo);
    }

    /** aplicar_propuestas: escribe los faseos propuestos en la BD de la sesión. */
    public static Map<Integer, String> aplicar(BaseDatosTareo bd, List<PropuestaCorreccion> propuestas) {
        Map<Integer, String> aplicadas = new LinkedHashMap<>();
        for (PropuestaCorreccion p : propuestas) {
            RegistroTareo r = bd.porFila(p.getFilaExcel());
            if (r != null) {
                r.asignarFaseo(p.getFaseoPropuesto(), true);
                aplicadas.put(p.getFilaExcel(), p.getFaseoPropuesto());
            }
        }
        return aplicadas;
    }

    public ResultadoCorte auditarCorte(BaseDatosTareo work, LocalDate corte, ResultadoTareo tareoC, ResumenApu apu, double jornada,
                                       PaqueteRed red) {
        return new Auditoria(work, corte, tareoC, apu, jornada, red).ejecutar();
    }

    /** Estado de la auditoría de un corte (la función _auditar_un_corte con sus closures). */
    private final class Auditoria {
        private final BaseDatosTareo work;
        private final LocalDate corte;
        private final MapaHistorico hist;
        private final Map<String, PerfilHistorico> perfiles;
        private final ResumenApu apu;
        private final double jornada;
        private final PaqueteRed red;
        private final String corteTxt;
        private final List<RegistroTareo> d;
        private final Map<String, Double> etqFd = new HashMap<>();
        private final Map<String, Double> etqTot = new HashMap<>();
        private final Map<String, String> semanaTxt = new HashMap<>();
        private final LinkedHashMap<Integer, PropuestaCorreccion> propuestas = new LinkedHashMap<>();
        private final List<Mensaje> hallazgos = new ArrayList<>();

        Auditoria(BaseDatosTareo work, LocalDate corte, ResultadoTareo tareoC, ResumenApu apu, double jornada, PaqueteRed red) {
            this.work = work;
            this.corte = corte;
            this.hist = tareoC.getHistorico();
            this.perfiles = tareoC.getPerfiles();
            this.apu = apu;
            this.jornada = jornada;
            this.red = red;
            this.corteTxt = Fechas.corta(corte);
            this.d = work.delCorte(corte);
            if (work.isTieneEtiqueta()) {
                for (RegistroTareo r : work.getRegistros()) {
                    if (r.getCorte() != null && r.getCorte().isBefore(corte) && !r.esFaseoVacio()) {
                        String e = Texto.normalizar(r.getEtiqueta());
                        etqFd.merge(e + "\u0001" + r.faseoTexto(), r.getHh(), Double::sum);
                        etqTot.merge(e, r.getHh(), Double::sum);
                    }
                }
            }
            List<RegistroTareo> orden = new ArrayList<>(d);
            orden.sort(AnalizadorTareo.POR_FECHA);
            Agrupador.agrupar(orden, RegistroTareo::getDniKey).forEach((dk, g) -> semanaTxt.put(dk, g.stream()
                    .map(x -> Fechas.diaMes(x.getFecha()) + " " + (x.esFaseoVacioEstricto() ? "(vacío)" : Texto.corto(x.getFaseo()))
                            + " [" + etiqueta(x) + "]")
                    .collect(Collectors.joining(" · "))));
        }

        private String etiqueta(RegistroTareo r) {
            String v = work.isTieneEtiqueta() ? r.getEtiqueta() : null;
            return v == null || v.trim().isEmpty() || v.trim().equals("nan") ? "—" : v.trim();
        }

        private void proponer(RegistroTareo r, String fNew, String tipo, double conf, String just) {
            if (r.faseoTexto().equals(fNew)) {
                return;
            }
            String etq = etiqueta(r);
            String catN = Texto.normalizar(r.getRecursoPpto());
            ReglaOficio reg = clasificador.clasificar(r.getPuesto(), r.getArea(), catN, hist);
            Map<String, Double> distP = hist.distribucion(Texto.normalizar(r.getPuesto()), catN);
            double pctP = distP.isEmpty() ? Double.NaN : distP.getOrDefault(fNew, 0.0);
            String eN = Texto.normalizar(etq);
            double pctE = (!"—".equals(etq) && etqTot.getOrDefault(eN, 0.0) > 0)
                    ? etqFd.getOrDefault(eN + "\u0001" + fNew, 0.0) / etqTot.get(eN) : Double.NaN;
            boolean esMina = ReglasEtiqueta.PATRON_TURNO_MINA.matcher(eN).find() && !eN.contains("ANTAUTA");
            double pRed = Double.NaN;
            if (red != null) {
                Map<String, Double> pr = red.probabilidadesPermitidas(r.getFilaExcel(), reg, false);
                if (!pr.isEmpty()) {
                    pRed = pr.getOrDefault(fNew, 0.0);
                }
            }
            String valid;
            if (eN.contains("ANTAUTA")) {
                valid = Catalogo.INDUCCION.equals(fNew) ? "✔ Regla obligatoria ANTAUTA" : "⚠ ANTAUTA debe ser Inducción";
            } else if (Catalogo.INDUCCION.equals(fNew) && esMina) {
                valid = "⚠ Inducción en turno de mina";
            } else if (!reg.getPermitidos().contains(fNew)) {
                valid = "⚠ Oficio no lo permite";
            } else if (mayorIgual(pctP, 0.20) || mayorIgual(pctE, 0.20) || mayorIgual(pRed, 0.50)) {
                valid = "✔ Coherente";
            } else if (menorONan(pctP, 0.05) && menorONan(pctE, 0.05) && menorONan(pRed, 0.10)) {
                valid = "⚠ Poco habitual: revisar";
            } else {
                valid = "• Aceptable";
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("Corte", corteTxt);
            m.put("Tipo", tipo);
            m.put("FECHA", Fechas.corta(r.getFecha()));
            m.put("DNI", r.getDni());
            m.put("APELLIDOS Y NOMBRES", r.getNombre());
            m.put("PUESTO", r.getPuesto());
            m.put("RECURSO PPTO", r.getRecursoPpto());
            m.put("ETIQUETA", etq);
            m.put("AREA", r.getArea());
            m.put("FAMILIA OFICIO", reg.getFamilia());
            m.put("MOV. TIERRAS", reg.isBloqueaMovTierras() ? "Bloqueado" : "Permitido");
            m.put("HH", r.getHh());
            m.put("FASEO ACTUAL", r.esFaseoVacioEstricto() ? "(vacío)" : r.getFaseo());
            m.put("FASEO PROPUESTO", fNew);
            m.put("CONFIANZA", Numeros.redondear(conf, 1));
            m.put("% PUESTO EN PROPUESTO", Double.isNaN(pctP) ? Double.NaN : Numeros.redondear(pctP * 100, 1));
            m.put("% ETIQUETA EN PROPUESTO", Double.isNaN(pctE) ? Double.NaN : Numeros.redondear(pctE * 100, 1));
            m.put("% RED EN PROPUESTO", Double.isNaN(pRed) ? Double.NaN : Numeros.redondear(pRed * 100, 1));
            m.put("VALIDACIÓN", valid);
            m.put("JUSTIFICACIÓN", just);
            m.put("SEMANA DEL TRABAJADOR", semanaTxt.getOrDefault(r.getDniKey(), ""));
            m.put("FILA_EXCEL", r.getFilaExcel());
            m.put("DNI_KEY", r.getDniKey());
            propuestas.put(r.getFilaExcel(), new PropuestaCorreccion(m));
        }

        private boolean mayorIgual(double v, double u) {
            return !Double.isNaN(v) && v >= u;
        }

        private boolean menorONan(double v, double u) {
            return Double.isNaN(v) || v < u;
        }

        ResultadoCorte ejecutar() {
            boolean etq = work.isTieneEtiqueta();
            Set<Integer> filasD = d.stream().map(RegistroTareo::getFilaExcel).collect(Collectors.toSet());

            // Etapa 1: falsas inducciones en mina y ANTAUTA fuera de Inducción
            List<CorreccionInduccion> fi = new DetectorInducciones().detectar(work, hist).stream()
                    .filter(x -> filasD.contains(x.filaExcel())).toList();
            for (CorreccionInduccion x : fi) {
                proponer(work.porFila(x.filaExcel()), x.faseoCorregido(),
                        Catalogo.REGLA_ANTAUTA.equals(x.regla()) ? Catalogo.TIPO_ANTAUTA : Catalogo.TIPO_FALSA_INDUCCION, x.confianza(), x.justificacion());
            }
            List<CorreccionInduccion> fiM = fi.stream().filter(x -> Catalogo.REGLA_MINA.equals(x.regla())).toList();
            List<CorreccionInduccion> fiA = fi.stream().filter(x -> Catalogo.REGLA_ANTAUTA.equals(x.regla())).toList();
            if (!fiM.isEmpty()) {
                hallazgos.add(Mensaje.critico("<b>" + fiM.size() + "</b> filas en turno de MINA (T. día / T. noche) faseadas como Inducción.",
                        Texto.miles(fiM.stream().mapToDouble(CorreccionInduccion::hh).sum()) + " HH mal imputadas · regla obligatoria."));
            }
            if (!fiA.isEmpty()) {
                hallazgos.add(Mensaje.critico("<b>" + fiA.size() + "</b> filas con etiqueta ANTAUTA fuera de MO. Induccion personal.",
                        Texto.miles(fiA.stream().mapToDouble(CorreccionInduccion::hh).sum()) + " HH · regla obligatoria: ANTAUTA siempre es Inducción."));
            }
            Map<Integer, Boolean> falsa = new HashMap<>();
            Map<Integer, Boolean> valido = new HashMap<>();
            int nInv = 0;
            int nVac = 0;
            for (RegistroTareo r : d) {
                boolean f = ReglasEtiqueta.esFalsaInduccion(r, etq);
                boolean v = !r.esFaseoVacio()
                        && clasificador.validar(r.getPuesto(), r.getArea(), r.categoriaNormalizada(), r.faseoTexto(), hist).valida();
                falsa.put(r.getFilaExcel(), f);
                valido.put(r.getFilaExcel(), v);
                nInv += (!v && !r.esFaseoVacio() && !f) ? 1 : 0;
                nVac += r.esFaseoVacio() ? 1 : 0;
            }
            etapaVaciasEInvalidas(falsa, valido);
            if (nInv > 0) {
                hallazgos.add(Mensaje.critico("<b>" + nInv + "</b> filas con un faseo que el oficio no permite (p. ej. albañiles en Mov. Tierras).", ""));
            }
            if (nVac > 0) {
                hallazgos.add(Mensaje.alerta("<b>" + nVac + "</b> celdas de faseo vacías.",
                        "Las relleno por continuidad semanal o por el historial de cada persona."));
            }
            etapaSaltos(falsa, valido);
            if (red != null) {
                etapaRed(falsa, valido);
            }
            MatrizComposicion mat = etapaComposicion();
            etapaDiagnostico(mat);
            if (hallazgos.isEmpty()) {
                hallazgos.add(Mensaje.ok("Semana consistente con su historial: composición, oficios y continuidad en orden.", ""));
            }
            long nCrit = hallazgos.stream().filter(h -> h.nivel() == Mensaje.Nivel.CRIT).count();
            long nWarn = hallazgos.stream().filter(h -> h.nivel() == Mensaje.Nivel.WARN).count();
            int salud = (int) Math.max(0, 100 - 12 * nCrit - 4 * nWarn);
            return new ResultadoCorte(new ArrayList<>(propuestas.values()), hallazgos, mat, salud);
        }

        /** Etapa 2: celdas vacías y faseos que el oficio no permite (por persona, bloque semanal). */
        private void etapaVaciasEInvalidas(Map<Integer, Boolean> falsa, Map<Integer, Boolean> valido) {
            Agrupador.agrupar(d, RegistroTareo::getDniKey).forEach((dk, g) -> {
                List<RegistroTareo> malas = g.stream().filter(r -> (!valido.get(r.getFilaExcel()) || r.esFaseoVacio())
                        && !falsa.get(r.getFilaExcel()) && !propuestas.containsKey(r.getFilaExcel())).toList();
                if (malas.isEmpty()) {
                    return;
                }
                RegistroTareo r0 = g.get(0);
                ReglaOficio reg = clasificador.clasificar(r0.getPuesto(), r0.getArea(), r0.categoriaNormalizada(), hist);
                List<String> sinInd = reg.getPermitidos().stream().filter(f -> !Catalogo.INDUCCION.equals(f)).toList();
                reg = reg.conPermitidos(sinInd.isEmpty() ? reg.getPermitidos() : sinInd);
                List<RegistroTareo> validos = g.stream().filter(r -> valido.get(r.getFilaExcel()) && !falsa.get(r.getFilaExcel())
                        && !Catalogo.INDUCCION.equals(r.faseoTexto())).toList();
                String fSel;
                double conf;
                String baseTxt;
                String[] cont = continuidad(validos);
                if (cont != null) {
                    fSel = cont[0];
                    conf = 92.0;
                    baseTxt = "sus otros " + cont[1] + " día(s) válidos de la semana son " + Texto.corto(fSel);
                } else {
                    SelectorFaseoSemanal.Decision dec = new SelectorFaseoSemanal().elegir(r0.categoriaNormalizada(),
                            malas.stream().mapToDouble(RegistroTareo::getHh).sum(), reg,
                            perfiles.getOrDefault(dk, PerfilHistorico.VACIO), FuenteDeficit.sinMetas());
                    fSel = dec.faseo();
                    conf = dec.confianza();
                    baseTxt = dec.motivo();
                }
                for (RegistroTareo r : malas) {
                    boolean esV = r.esFaseoVacio();
                    String pre = esV ? "Sin faseo" : Texto.corto(r.getFaseo()) + " no es válido para " + reg.getFamilia();
                    proponer(r, fSel, esV ? Catalogo.TIPO_VACIA : "Oficio inválido", conf,
                            pre + "; propongo " + Texto.corto(fSel) + " porque " + baseTxt + ".");
                }
            });
        }

        /** _faseo_continuidad: faseo mayoritario de los días válidos (desempate: el más reciente). */
        private String[] continuidad(List<RegistroTareo> validos) {
            if (validos.isEmpty()) {
                return null;
            }
            Map<String, Integer> n = new HashMap<>();
            Map<String, LocalDate> ult = new HashMap<>();
            for (RegistroTareo r : validos) {
                n.merge(r.faseoTexto(), 1, Integer::sum);
                if (r.getFecha() != null && (ult.get(r.faseoTexto()) == null || r.getFecha().isAfter(ult.get(r.faseoTexto())))) {
                    ult.put(r.faseoTexto(), r.getFecha());
                }
            }
            List<String> fs = new ArrayList<>(new TreeMap<>(n).keySet());
            fs.sort((a, b) -> {
                int c = Integer.compare(n.get(b), n.get(a));
                if (c != 0) {
                    return c;
                }
                LocalDate ua = ult.get(a);
                LocalDate ub = ult.get(b);
                return ub == null ? (ua == null ? 0 : -1) : (ua == null ? 1 : ub.compareTo(ua));
            });
            return new String[]{fs.get(0), String.valueOf(n.get(fs.get(0)))};
        }

        /** Etapa 3: saltos atípicos (1–2 días sueltos en un faseo ajeno a su semana y a su historial). */
        private void etapaSaltos(Map<Integer, Boolean> falsa, Map<Integer, Boolean> valido) {
            List<RegistroTareo> base = d.stream().filter(r -> valido.get(r.getFilaExcel()) && !falsa.get(r.getFilaExcel())
                    && !propuestas.containsKey(r.getFilaExcel()) && !Catalogo.INDUCCION.equals(r.faseoTexto())).toList();
            int[] nSaltos = {0};
            Agrupador.agrupar(base, RegistroTareo::getDniKey).forEach((dk, g) -> {
                LinkedHashMap<String, Integer> vc = Agrupador.contar(g.stream().map(RegistroTareo::faseoTexto).toList());
                List<Map.Entry<String, Integer>> l = new ArrayList<>(vc.entrySet());
                if (l.size() < 2 || l.get(0).getValue() < 3) {
                    return;
                }
                String fMaj = l.get(0).getKey();
                Map<String, Double> dist = perfiles.getOrDefault(dk, PerfilHistorico.VACIO).distribucion();
                for (Map.Entry<String, Integer> e : l.subList(1, l.size())) {
                    if (e.getValue() <= 2 && dist.getOrDefault(e.getKey(), 0.0) < 0.05) {
                        nSaltos[0]++;
                        for (RegistroTareo r : g) {
                            if (r.faseoTexto().equals(e.getKey())) {
                                proponer(r, fMaj, "Salto atípico", 66.0, e.getValue() + " día(s) sueltos en " + Texto.corto(e.getKey())
                                        + " (menos del 5% de su historial) dentro de una semana de " + l.get(0).getValue() + " días en "
                                        + Texto.corto(fMaj) + ".");
                            }
                        }
                    }
                }
            });
            if (nSaltos[0] > 0) {
                hallazgos.add(Mensaje.alerta("<b>" + nSaltos[0] + "</b> trabajadores con días sueltos en un faseo que no es el suyo.",
                        "Propuesta con confianza media: revísalos, puede ser un apoyo real."));
            }
        }

        /** Etapa 3-B: la red neuronal revisa las celdas «blancas» que parecen válidas. */
        private void etapaRed(Map<Integer, Boolean> falsa, Map<Integer, Boolean> valido) {
            int nRed = 0;
            for (RegistroTareo r : d) {
                if (!valido.get(r.getFilaExcel()) || falsa.get(r.getFilaExcel()) || propuestas.containsKey(r.getFilaExcel())) {
                    continue;
                }
                ReglaOficio reg = clasificador.clasificar(r.getPuesto(), r.getArea(), r.categoriaNormalizada(), hist);
                Map<String, Double> pr = red.probabilidadesPermitidas(r.getFilaExcel(), reg, false);
                String cur = r.faseoTexto();
                if (pr.isEmpty() || !red.getClases().contains(cur) || Catalogo.INDUCCION.equals(cur) || ReglasEtiqueta.esAntauta(r.getEtiqueta())) {
                    continue;
                }
                String best = null;
                double pb = -1;
                for (Map.Entry<String, Double> e : pr.entrySet()) {
                    if (e.getValue() > pb) {
                        pb = e.getValue();
                        best = e.getKey();
                    }
                }
                double pc = pr.getOrDefault(cur, 0.0);
                if (!cur.equals(best) && pc < 0.05 && pb >= 0.70) {
                    nRed++;
                    proponer(r, best, "Red: patrón atípico", Math.min(80.0, pb * 80.0), "La red da " + Texto.fijo(pc * 100, 1) + "% a "
                            + Texto.corto(cur) + " y " + Texto.fijo(pb * 100, 0) + "% a " + Texto.corto(best)
                            + " para este puesto, etiqueta, día e historial. No es un error seguro: revísalo antes de aplicar.");
                }
            }
            if (nRed > 0) {
                hallazgos.add(Mensaje.alerta("La red neuronal marca <b>" + nRed + "</b> filas «blancas» con un faseo muy improbable para ese trabajador.",
                        "Vienen desmarcadas: son para revisar, no se aplican solas."));
            }
        }

        /** Etapa 4: composición de cuadrilla contra las semanas previas (aplicando lo anterior en un borrador). */
        private MatrizComposicion etapaComposicion() {
            BaseDatosTareo tmp = work.copia();
            for (PropuestaCorreccion p : propuestas.values()) {
                tmp.porFila(p.getFilaExcel()).setFaseo(p.getFaseoPropuesto());
            }
            MatrizComposicion mat = MatrizComposicion.calcular(tmp, corte, Catalogo.N_CORTES_BASE);
            List<RegistroTareo> dt = tmp.filtrar(r -> corte.equals(r.getCorte()) && !r.esFaseoVacio());
            double j = Math.max(1.0, jornada);
            Map<String, Double> hhCatAct = new HashMap<>();
            for (MatrizComposicion.Fila m : mat.getFilas()) {
                hhCatAct.put(m.faseo() + "\u0001" + m.categoria(), m.hhActual());
            }
            Set<String> movidos = new HashSet<>();
            for (MatrizComposicion.Fila m : mat.getFilas()) {
                String f = m.faseo();
                String c = m.categoria();
                if (m.hhFaseoActual() < 2 * j || m.hhActual() > 0) {
                    continue;
                }
                String fuente = null;
                double share = Double.NaN;
                double pres = m.presenciaCat();
                if (m.semanasBase() >= 2 && !Double.isNaN(pres) && pres >= Catalogo.PRESENCIA_MIN_FALTANTE) {
                    fuente = "historial";
                    share = m.pctCatHistorico();
                } else if (m.semanasBase() < 2 && apu != null && apu.tieneFaseo(f) && apu.faseo(f).pctApu(c) >= 0.05) {
                    fuente = "APU";
                    share = apu.faseo(f).pctApu(c);
                }
                if (fuente == null || Double.isNaN(share) || share <= 0) {
                    continue;
                }
                double objetivo = share * m.hhFaseoActual() / Math.max(0.05, 1 - share);
                if (m.hhMedianaCuandoHay() > 0) {
                    objetivo = Math.min(objetivo, 1.5 * m.hhMedianaCuandoHay());
                }
                objetivo = Math.max(j, Numeros.redondearJornada(objetivo, j));
                String refTxt = "historial".equals(fuente)
                        ? "en " + m.semanasBase() + " semanas previas tuvo " + c + " el " + Texto.fijo(pres * 100, 0) + "% de las veces (mediana "
                          + Texto.miles(m.hhMedianaCuandoHay()) + " HH, " + Texto.fijo(share * 100, 0) + "% del frente)"
                        : "el APU asigna " + Texto.fijo(share * 100, 0) + "% de las HH a " + c;

                record Cand(double score, String dk, List<RegistroTareo> g, String donante, double sHist, double exc) {
                }
                List<Cand> cands = new ArrayList<>();
                List<RegistroTareo> pool = dt.stream().filter(r -> r.categoriaNormalizada().equals(c) && !r.faseoTexto().equals(f)
                        && !Catalogo.FASEOS_NO_DONANTES.contains(r.faseoTexto())).toList();
                for (Map.Entry<String, List<RegistroTareo>> e : Agrupador.agrupar(pool, RegistroTareo::getDniKey).entrySet()) {
                    String dk = e.getKey();
                    if (movidos.contains(dk)) {
                        continue;
                    }
                    List<RegistroTareo> g = e.getValue();
                    RegistroTareo r0 = g.get(0);
                    ReglaOficio reg = clasificador.clasificar(r0.getPuesto(), r0.getArea(), c, hist);
                    if (!reg.getPermitidos().contains(f)) {
                        continue;
                    }
                    String donante = Agrupador.moda(g.stream().map(RegistroTareo::faseoTexto).toList());
                    double hhW = g.stream().mapToDouble(RegistroTareo::getHh).sum();
                    double hhDon = hhCatAct.getOrDefault(donante + "\u0001" + c, 0.0);
                    MatrizComposicion.Fila fd = mat.buscar(donante, c);
                    double presDon = fd == null ? Double.NaN : fd.presenciaCat();
                    if (!Double.isNaN(presDon) && presDon >= Catalogo.PRESENCIA_MIN_FALTANTE && hhDon - hhW <= 0) {
                        continue; // no desvestir a un santo para vestir a otro
                    }
                    double medDon = fd == null ? 0.0 : fd.hhMedianaCuandoHay();
                    double exc = medDon > 0 ? hhDon - medDon : hhDon * 0.5;
                    double sHist = perfiles.getOrDefault(dk, PerfilHistorico.VACIO).pesoEn(f);
                    double score = 0.45 * sHist + 0.35 * Numeros.limitar(exc / Math.max(hhW, 1.0), 0, 1) + 0.20 * reg.afinidad(f, 0.45);
                    List<RegistroTareo> gs = new ArrayList<>(g);
                    gs.sort(AnalizadorTareo.POR_FECHA);
                    cands.add(new Cand(score, dk, gs, donante, sHist, exc));
                }
                cands.sort((a, b) -> Double.compare(b.score(), a.score()));
                double movido = 0;
                for (Cand cd : cands) {
                    if (movido >= 0.8 * objetivo) {
                        break;
                    }
                    List<RegistroTareo> filasMov = new ArrayList<>();
                    for (RegistroTareo r : cd.g()) {
                        if (movido >= objetivo) {
                            break;
                        }
                        filasMov.add(r);
                        movido += r.getHh();
                    }
                    double conf = Math.min(90.0, 55.0 + 40.0 * cd.score());
                    boolean parcial = filasMov.size() < cd.g().size();
                    for (RegistroTareo r : filasMov) {
                        proponer(r, f, "Categoría faltante", conf, Texto.corto(f) + " tiene 0 HH de " + c + " esta semana y " + refTxt
                                + ". Muevo " + (parcial ? "parte de " : "") + "la semana de este " + c.toLowerCase() + " desde "
                                + Texto.corto(cd.donante()) + (cd.exc() > 0 ? " (tiene excedente ahí)" : "")
                                + (cd.sHist() > 0 ? "; su historial en " + Texto.corto(f) + " es " + Texto.fijo(cd.sHist() * 100, 0) + "%" : "") + ".");
                    }
                    movidos.add(cd.dk());
                    hhCatAct.merge(cd.donante() + "\u0001" + c, -filasMov.stream().mapToDouble(RegistroTareo::getHh).sum(), Double::sum);
                }
                String tit = "<b>" + Texto.corto(f) + "</b> no tiene HH de <b>" + c + "</b> esta semana, pero " + refTxt + ".";
                if (movido > 0) {
                    hallazgos.add(Mensaje.critico(tit, "Propongo reasignar " + Texto.miles(movido) + " HH de " + c + " (objetivo "
                            + Texto.miles(objetivo) + " HH) desde frentes con excedente."));
                } else {
                    hallazgos.add(Mensaje.critico(tit, "No encontré ningún " + c.toLowerCase()
                            + " compatible que se pueda mover sin dejar otro frente vacío. Revisa si falta tarearlo o si está cargado con otra categoría."));
                }
            }
            return mat;
        }

        /** Etapa 5: solo diagnóstico (no se corrige automáticamente). */
        private void etapaDiagnostico(MatrizComposicion mat) {
            if (mat.estaVacia()) {
                return;
            }
            double j = Math.max(1.0, jornada);
            Map<String, MatrizComposicion.Fila> porF = new TreeMap<>();
            for (MatrizComposicion.Fila m : mat.getFilas()) {
                porF.putIfAbsent(m.faseo(), m);
            }
            porF.forEach((f, m) -> {
                double tot = m.hhFaseoActual();
                double med = m.hhFaseoMediana();
                if (med >= 5 * j && tot > 1.8 * med) {
                    hallazgos.add(Mensaje.alerta("<b>" + Texto.corto(f) + "</b> sube a " + Texto.miles(tot) + " HH, " + Texto.fijo(tot / med, 1)
                            + "× su mediana (" + Texto.miles(med) + " HH).", "Confirma con el avance real (metrado) de la semana."));
                } else if (med >= 5 * j && tot > 0 && tot < 0.45 * med) {
                    hallazgos.add(Mensaje.alerta("<b>" + Texto.corto(f) + "</b> cae a " + Texto.miles(tot) + " HH, apenas "
                            + Texto.fijo(tot / med * 100, 0) + "% de su mediana (" + Texto.miles(med) + " HH).", ""));
                } else if (med >= 5 * j && tot == 0 && m.presenciaFaseo() >= 0.8) {
                    hallazgos.add(Mensaje.alerta("<b>" + Texto.corto(f) + "</b> desaparece esta semana; estuvo activo en "
                            + Texto.fijo(m.presenciaFaseo() * 100, 0) + "% de las semanas previas.", ""));
                }
            });
            for (MatrizComposicion.Fila m : mat.getFilas()) {
                double h = m.pctCatHistorico();
                if (m.hhActual() >= 2 * j && !Double.isNaN(h) && !Double.isNaN(m.pctCatActual()) && m.pctCatActual() > Math.max(2 * h, h + 0.25)) {
                    hallazgos.add(Mensaje.alerta("<b>" + Texto.corto(m.faseo()) + "</b>: " + m.categoria() + " pesa "
                            + Texto.fijo(m.pctCatActual() * 100, 0) + "% del frente (normal " + Texto.fijo(h * 100, 0) + "%).",
                            "Posible exceso o mala categorización."));
                }
            }
        }
    }
}
