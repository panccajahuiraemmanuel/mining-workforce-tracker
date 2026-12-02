package tareofaseo.motor;

import tareofaseo.analisis.AnalizadorTareo;
import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenOficial;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Compuerta final de calidad y armado de resultados (empaquetar_y_auditar): garantiza 0 oficios en faseos
 * prohibidos, aplica las reglas de etiqueta y construye las tablas de resumen, auditoría y cobertura.
 */
public class Empaquetador {

    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    public ResultadoFaseo empaquetar(BaseDatosTareo bd, LocalDate ult, EstadoDecisiones est, Map<String, MetaFaseo> metas,
                                     ResultadoTareo tareo, String modo, Map<String, Map<String, Double>> cuadrillasObj) {
        BaseDatosTareo comp = bd.copia();
        int violaciones = aplicarCompuertaQa(comp, est, tareo);

        List<RegistroTareo> corteAct = comp.delCorte(ult);
        Tabla anomaliasPost = anomaliasPosteriores(corteAct, tareo);
        List<FilaResumen> resTodos = ResumenOficial.generar(comp);
        Tabla resUlt = ResumenOficial.comoTabla(ResumenOficial.delCorte(resTodos, ult), true);

        for (String f : Catalogo.FASEOS_CIVILES) {
            double hh = 0;
            java.util.Set<String> personas = new java.util.HashSet<>();
            for (RegistroTareo r : corteAct) {
                if (f.equals(r.getFaseo())) {
                    hh += r.getHh();
                    personas.add(r.getDniKey());
                }
            }
            metas.get(f).registrarAsignacion(hh, personas.size());
        }
        ResultadoFaseo res = new ResultadoFaseo(modo, comp, resTodos, resUlt, auditoria(corteAct, tareo), anomaliasPost,
                comparativa(resTodos, tareo, ult), razonamiento(corteAct, est), cobertura(corteAct, cuadrillasObj),
                new LinkedHashMap<>(est.getDecisiones()), metas, new LinkedHashMap<>(est.getTrazas()), violaciones);
        return res;
    }

    private int aplicarCompuertaQa(BaseDatosTareo comp, EstadoDecisiones est, ResultadoTareo tareo) {
        int violaciones = 0;
        for (Map.Entry<Integer, String> e : new ArrayList<>(est.getDecisiones().entrySet())) {
            int fila = e.getKey();
            String f = e.getValue();
            RegistroTareo r = comp.porFila(fila);
            if (r == null) {
                continue;
            }
            ClasificadorOficios.Validacion v = clasificador.validar(r.getPuesto(), r.getArea(), r.categoria(), f, tareo.getHistorico());
            ReglaOficio reg = v.regla();
            if (!v.valida()) {
                f = reg.getDefecto();
                est.cambiar(fila, f, "QA Hard-Block → reubicado a " + f + " (" + reg.getFamilia() + ")");
                violaciones++;
                Traza t = est.traza(r.getDniKey());
                if (t != null) {
                    t.corregir(f, "Corregido por QA: el faseo propuesto no es válido para " + reg.getFamilia() + "; se usa " + Texto.corto(f) + ".");
                }
            }
            String etq = comp.isTieneEtiqueta() ? r.getEtiqueta() : "";
            if (ReglasEtiqueta.esAntauta(etq) && !Catalogo.INDUCCION.equals(f)) {
                f = Catalogo.INDUCCION;
                est.decidir(fila, f, "Regla obligatoria · etiqueta ANTAUTA → MO. Induccion personal", 99.0);
            } else if (ReglasEtiqueta.esMina(etq) && Catalogo.INDUCCION.equals(f)) {
                f = sinInduccion(reg);
                est.cambiar(fila, f, "Regla obligatoria · turno de MINA nunca va en Inducción → " + Texto.corto(f) + " (" + reg.getFamilia() + ")");
                violaciones++;
            }
            r.asignarFaseo(f, false);
            r.marcarCompletada(est.razon(fila), est.score(fila, 100.0));
        }
        return violaciones;
    }

    /** Faseo por defecto del oficio que no sea Inducción. */
    public static String sinInduccion(ReglaOficio reg) {
        if (!Catalogo.INDUCCION.equals(reg.getDefecto())) {
            return reg.getDefecto();
        }
        for (String x : reg.getPermitidos()) {
            if (!Catalogo.INDUCCION.equals(x)) {
                return x;
            }
        }
        return Catalogo.OBRAS_PROVISIONALES;
    }

    private Tabla anomaliasPosteriores(List<RegistroTareo> corteAct, ResultadoTareo tareo) {
        List<Map<String, Object>> filas = new ArrayList<>();
        for (RegistroTareo r : corteAct) {
            ClasificadorOficios.Validacion v = clasificador.validar(r.getPuesto(), r.getArea(), r.categoria(), r.faseoTexto(), tareo.getHistorico());
            if (!v.valida()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("FILA_EXCEL", r.getFilaExcel());
                m.put("Origen", r.isCeldaCompletada() ? "Asignada" : "Celda blanca original");
                m.put("DNI", r.getDni());
                m.put("APELLIDOS Y NOMBRES", r.getNombre());
                m.put("PUESTO", r.getPuesto());
                m.put("AREA", r.getArea());
                m.put("FASEO MO", r.getFaseo());
                m.put("HH", r.getHh());
                m.put("Sugerido", v.regla().getDefecto());
                filas.add(m);
            }
        }
        return Tabla.desdeFilas(filas);
    }

    private Tabla auditoria(List<RegistroTareo> corteAct, ResultadoTareo tareo) {
        List<RegistroTareo> mod = new ArrayList<>(corteAct.stream().filter(RegistroTareo::isCeldaCompletada).toList());
        if (mod.isEmpty()) {
            return Tabla.vacia();
        }
        mod.sort(Agrupador.<RegistroTareo>porTexto(RegistroTareo::getNombre).thenComparing(AnalizadorTareo.POR_FECHA));
        Map<List<String>, List<RegistroTareo>> grupos = new LinkedHashMap<>();
        for (RegistroTareo r : mod) {
            String fam = clasificador.clasificar(r.getPuesto(), r.getArea(), r.categoria(), tareo.getHistorico()).getFamilia();
            List<String> k = List.of(Texto.aTexto(r.getDni()), r.getNombre(), r.getPuesto(), r.getArea(), Texto.aTexto(r.getRecursoPpto()),
                    fam, tareo.perfil(r.getDniKey()).resumenTxt(), r.faseoTexto(), r.getExplicacion());
            grupos.computeIfAbsent(k, x -> new ArrayList<>()).add(r);
        }
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Map.Entry<List<String>, List<RegistroTareo>> e : grupos.entrySet()) {
            List<String> k = e.getKey();
            List<RegistroTareo> g = e.getValue();
            double conf = Numeros.redondear(Numeros.media(g.stream().map(RegistroTareo::getScoreAnalitico).toList()), 1);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("DNI", k.get(0));
            m.put("APELLIDOS Y NOMBRES", k.get(1));
            m.put("PUESTO", k.get(2));
            m.put("AREA", k.get(3));
            m.put("RECURSO PPTO", k.get(4));
            m.put("FAMILIA_OFICIO", k.get(5));
            m.put("HISTORIAL_REAL_DNI", k.get(6));
            m.put("FASEO MO", k.get(7));
            m.put("EXPLICACION_NEURONA", k.get(8));
            m.put("Dias", g.size());
            m.put("HH", g.stream().mapToDouble(RegistroTareo::getHh).sum());
            m.put("Confianza", conf);
            m.put("Desde", Fechas.larga(g.get(0).getFecha()));
            m.put("Hasta", Fechas.larga(g.get(g.size() - 1).getFecha()));
            m.put("Estado", conf < Catalogo.UMBRAL_CONFIANZA_REVISION ? "Revisar" : "OK");
            filas.add(m);
        }
        return Tabla.desdeFilas(filas).ordenar(Tabla.por("FASEO MO").thenComparing(Tabla.por("RECURSO PPTO"))
                .thenComparing(Tabla.por("APELLIDOS Y NOMBRES")));
    }

    private Tabla comparativa(List<FilaResumen> resTodos, ResultadoTareo tareo, LocalDate ult) {
        LocalDate ant = tareo.getCorteAnterior();
        if (ant == null) {
            return Tabla.vacia();
        }
        String cAnt = "HH (" + tareo.getCorteAnteriorTexto() + ")";
        String cAct = "HH (" + tareo.getUltimoCorteTexto() + ")";
        TreeMap<Integer, TreeMap<String, double[]>> g = new TreeMap<>();
        for (FilaResumen f : resTodos) {
            int pos = f.corte().equals(ant) ? 0 : (f.corte().equals(ult) ? 1 : -1);
            if (pos >= 0) {
                g.computeIfAbsent(f.idFaseo(), k -> new TreeMap<>()).computeIfAbsent(f.faseo(), k -> new double[2])[pos] += f.hh();
            }
        }
        Tabla t = new Tabla(List.of("ID FASEO MO", "FASEO MO", cAnt, cAct, "Δ HH", "% Var"));
        g.forEach((id, porF) -> porF.forEach((f, v) -> {
            double delta = v[1] - v[0];
            t.agregarValores(id, f, v[0], v[1], delta, v[0] > 0 ? delta / v[0] * 100.0 : 0.0);
        }));
        return t;
    }

    private Tabla razonamiento(List<RegistroTareo> corteAct, EstadoDecisiones est) {
        if (est.getTrazas().isEmpty()) {
            return Tabla.vacia();
        }
        List<RegistroTareo> orden = new ArrayList<>(corteAct);
        orden.sort(AnalizadorTareo.POR_FECHA);
        Map<String, List<RegistroTareo>> porDni = Agrupador.agruparEnOrden(orden, RegistroTareo::getDniKey);
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Map.Entry<String, Traza> e : est.getTrazas().entrySet()) {
            List<RegistroTareo> g = porDni.getOrDefault(e.getKey(), List.of());
            RegistroTareo r0 = g.isEmpty() ? null : g.get(0);
            Traza tz = e.getValue();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("DNI", r0 == null ? e.getKey() : r0.getDni());
            m.put("APELLIDOS Y NOMBRES", r0 == null ? "" : r0.getNombre());
            m.put("PUESTO", r0 == null ? "" : r0.getPuesto());
            m.put("RECURSO PPTO", r0 == null ? "" : r0.getRecursoPpto());
            m.put("HH Semana", g.stream().mapToDouble(RegistroTareo::getHh).sum());
            m.put("Nivel", tz.getNivel());
            m.put("Faseo decidido", tz.getFaseo());
            m.put("Confianza", tz.getConfianza());
            m.put("Alternativa", tz.getCandidatos().size() > 1 ? tz.getCandidatos().get(1).faseo() : "—");
            m.put("Días historial", tz.getDiasHist());
            m.put("Razonamiento", tz.getMotivo());
            m.put("Estado", tz.getConfianza() < Catalogo.UMBRAL_CONFIANZA_REVISION ? "Revisar" : "OK");
            filas.add(m);
        }
        return Tabla.desdeFilas(filas).ordenar(Tabla.por("Confianza").thenComparing(Tabla.por("APELLIDOS Y NOMBRES")));
    }

    private Tabla cobertura(List<RegistroTareo> corteAct, Map<String, Map<String, Double>> cuadrillasObj) {
        Map<String, Double> hhPorFaseo = new HashMap<>();
        for (RegistroTareo r : corteAct) {
            if (r.getFaseo() != null) {
                hhPorFaseo.merge(r.getFaseo(), r.getHh(), Double::sum);
            }
        }
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Map.Entry<String, Map<String, Double>> e : cuadrillasObj.entrySet()) {
            String f = e.getKey();
            double meta = e.getValue().values().stream().mapToDouble(Double::doubleValue).sum();
            double asig = hhPorFaseo.getOrDefault(f, 0.0);
            if (meta <= 0 && asig <= 0) {
                continue;
            }
            double ratio = meta > 0 ? asig / meta : Double.NaN;
            String estado;
            if (meta <= 0) {
                estado = "Sin meta";
            } else if (ratio < Catalogo.COBERTURA_MIN) {
                estado = "Déficit";
            } else if (ratio > Catalogo.COBERTURA_MAX) {
                estado = "Exceso";
            } else {
                estado = "En rango";
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ID FASEO", Catalogo.idDe(f, 0));
            m.put("FASEO MO", f);
            m.put("Fuente meta", Catalogo.FASEOS_CIVILES.contains(f) ? "APU" : "Mediana histórica");
            m.put("HH Objetivo", Numeros.redondear(meta, 1));
            m.put("HH Asignadas", Numeros.redondear(asig, 1));
            m.put("Brecha HH", Numeros.redondear(asig - meta, 1));
            m.put("Cobertura %", Double.isNaN(ratio) ? Double.NaN : Numeros.redondear(ratio * 100, 1));
            m.put("Estado", estado);
            filas.add(m);
        }
        return Tabla.desdeFilas(filas).ordenar(Tabla.por("ID FASEO"));
    }
}
