package tareofaseo.ia;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Entrena la red con los cortes anteriores al corte objetivo y predice cada fila del corte
 * (entrenar_red_faseo, _preparar_filas_red y _matriz_red del Python).
 * Entradas: puesto, categoría, etiqueta, área, día de la semana, historial previo del DNI, faseo de su corte
 * anterior y lo que hizo en el resto de su semana (con dropout para que también sirva con la semana vacía).
 */
public class EntrenadorRed {

    /** Fila preparada para la red. */
    private record FilaRed(RegistroTareo r, String p, String c, String e, String a, int dia, boolean etiquetada, String faseo) {
        String dni() {
            return r.getDniKey();
        }

        LocalDate corte() {
            return r.getCorte();
        }

        String atributo(int i) {
            return switch (i) {
                case 0 -> p;
                case 1 -> c;
                case 2 -> e;
                default -> a;
            };
        }
    }

    private record ClaveDniCorte(String dni, LocalDate corte) {
    }

    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    // Estado de una corrida de entrenamiento
    private List<String> clases;
    private Map<String, Integer> cidx;
    private List<Map<String, Integer>> vocab;
    private Map<ClaveDniCorte, double[]> prior;
    private Map<String, double[]> total;
    private Map<ClaveDniCorte, String> previo;
    private Map<String, String> ultimo;
    private Map<ClaveDniCorte, double[]> semana;
    private LocalDate corteObj;

    public PaqueteRed entrenar(BaseDatosTareo bd, LocalDate corteObjetivo, MapaHistorico hist, int epocas, int oculta,
                               int maxCortes, int maxFilas, boolean validar, long semilla) {
        this.corteObj = corteObjetivo;
        List<FilaRed> d = preparar(bd, corteObjetivo, hist);
        TreeSet<LocalDate> previos = new TreeSet<>();
        for (FilaRed f : d) {
            if (f.corte().isBefore(corteObjetivo)) {
                previos.add(f.corte());
            }
        }
        if (previos.size() < 2) {
            return null;
        }
        List<LocalDate> lp = new ArrayList<>(previos);
        List<LocalDate> cortesTr = lp.subList(Math.max(0, lp.size() - maxCortes), lp.size());
        List<FilaRed> labAll = d.stream().filter(f -> f.etiquetada() && f.corte().isBefore(corteObjetivo)).toList();
        LinkedHashMap<String, Integer> vc = Agrupador.contar(labAll.stream().filter(f -> cortesTr.contains(f.corte())).map(FilaRed::faseo).toList());
        clases = new ArrayList<>();
        vc.forEach((k, v) -> {
            if (v >= 15) {
                clases.add(k);
            }
        });
        clases.sort((x, y) -> Integer.compare(Catalogo.idDe(x, 999), Catalogo.idDe(y, 999)));
        if (clases.size() < 2) {
            return null;
        }
        cidx = new HashMap<>();
        for (int i = 0; i < clases.size(); i++) {
            cidx.put(clases.get(i), i);
        }
        int k = clases.size();
        List<FilaRed> lab = labAll.stream().filter(f -> cidx.containsKey(f.faseo())).toList();
        construirHistoricos(lab, d.stream().filter(f -> f.etiquetada() && cidx.containsKey(f.faseo())).toList(), k);

        List<FilaRed> tr = new ArrayList<>(lab.stream().filter(f -> cortesTr.contains(f.corte())).toList());
        Random rnd = new Random(semilla);
        if (tr.size() > maxFilas) {
            Collections.shuffle(tr, rnd);
            tr = new ArrayList<>(tr.subList(0, maxFilas));
        }
        vocab = new ArrayList<>();
        for (int col = 0; col < 4; col++) {
            final int cc = col;
            LinkedHashMap<String, Integer> conteo = Agrupador.contar(tr.stream().map(f -> f.atributo(cc)).toList());
            Map<String, Integer> voc = new HashMap<>();
            for (String v : conteo.keySet()) {
                if (voc.size() >= 80) {
                    break;
                }
                voc.put(v, voc.size());
            }
            vocab.add(voc);
        }
        List<String> cortesTxt = cortesTr.stream().map(Fechas::corta).toList();
        MetricasRed met = new MetricasRed(clases, cortesTxt);
        List<RedNeuronalFaseo.Epoca> curva = new ArrayList<>();
        if (validar && cortesTr.size() >= 3) {
            curva = validarRed(tr, lab, cortesTr.get(cortesTr.size() - 1), met, epocas, oculta, semilla, rnd);
        }
        Entrenamiento e = preparar(tr, rnd);
        RedNeuronalFaseo red = new RedNeuronalFaseo(e.x().getColumnas(), k, oculta, semilla);
        List<RedNeuronalFaseo.Epoca> curvaFinal = red.entrenar(e.x(), e.y(), e.w(), epocas, 512, 0, null, null);
        List<FilaRed> obj = d.stream().filter(f -> f.corte().equals(corteObjetivo)).toList();
        double[][] pCtx = red.predecir(matriz(obj, true));
        double[][] pSin = red.predecir(matriz(obj, false));
        Map<Integer, double[]> probs = new HashMap<>();
        Map<Integer, double[]> probsSin = new HashMap<>();
        for (int i = 0; i < obj.size(); i++) {
            probs.put(obj.get(i).r().getFilaExcel(), pCtx[i]);
            probsSin.put(obj.get(i).r().getFilaExcel(), pSin[i]);
        }
        met.registrarEntrenamiento(tr.size(), e.x().getColumnas(), oculta, epocas);
        return new PaqueteRed(corteObjetivo, clases, met, tablaCurva(curva.isEmpty() ? curvaFinal : curva), probs, probsSin);
    }

    /** _preparar_filas_red: solo se aprende de etiquetas limpias. */
    private List<FilaRed> preparar(BaseDatosTareo bd, LocalDate corteObjetivo, MapaHistorico hist) {
        boolean hayEtq = bd.isTieneEtiqueta();
        List<FilaRed> d = new ArrayList<>();
        for (RegistroTareo r : bd.getRegistros()) {
            if (r.getCorte() == null || r.getCorte().isAfter(corteObjetivo)) {
                continue;
            }
            String f = r.faseoTexto().trim();
            boolean valido = !r.esFaseoVacio() && clasificador.validar(r.getPuesto(), r.getArea(), r.categoriaNormalizada(), f, hist).valida();
            boolean lab = !r.esFaseoVacio() && !ReglasEtiqueta.esFalsaInduccion(r, hayEtq)
                    && !ReglasEtiqueta.esAntautaSinInduccion(r, hayEtq, false) && valido && Catalogo.esFaseoConocido(f);
            int dia = r.getFecha() == null ? -1 : r.getFecha().getDayOfWeek().getValue() - 1;
            d.add(new FilaRed(r, Texto.normalizar(r.getPuesto()), r.categoriaNormalizada(),
                    hayEtq ? Texto.normalizar(r.getEtiqueta()) : "—", Texto.normalizar(r.getArea()), dia, lab, f));
        }
        return d;
    }

    /** prior/total/prev/last (conteos por DNI y corte) y wk (semana actual). */
    private void construirHistoricos(List<FilaRed> lab, List<FilaRed> labSemana, int k) {
        Map<String, TreeMap<LocalDate, double[]>> cnt = new HashMap<>();
        for (FilaRed f : lab) {
            cnt.computeIfAbsent(f.dni(), x -> new TreeMap<>()).computeIfAbsent(f.corte(), x -> new double[k])[cidx.get(f.faseo())]++;
        }
        prior = new HashMap<>();
        total = new HashMap<>();
        previo = new HashMap<>();
        ultimo = new HashMap<>();
        cnt.forEach((dni, porCorte) -> {
            double[] acc = new double[k];
            String modoPrev = null;
            for (Map.Entry<LocalDate, double[]> e : porCorte.entrySet()) {
                prior.put(new ClaveDniCorte(dni, e.getKey()), acc.clone());
                if (modoPrev != null) {
                    previo.put(new ClaveDniCorte(dni, e.getKey()), modoPrev);
                }
                for (int i = 0; i < k; i++) {
                    acc[i] += e.getValue()[i];
                }
                modoPrev = clases.get(RedNeuronalFaseo.argmax(e.getValue()));
            }
            total.put(dni, acc);
            ultimo.put(dni, modoPrev);
        });
        semana = new HashMap<>();
        for (FilaRed f : labSemana) {
            semana.computeIfAbsent(new ClaveDniCorte(f.dni(), f.corte()), x -> new double[k])[cidx.get(f.faseo())]++;
        }
    }

    /** _matriz_red: construye la matriz dispersa de características. */
    private MatrizDispersa matriz(List<FilaRed> filas, boolean usarContexto) {
        int k = clases.size();
        int columnas = 0;
        for (Map<String, Integer> v : vocab) {
            columnas += v.size() + 1;
        }
        columnas += 8 + k + 1 + k + 1;
        int iniCtx = columnas;
        columnas += k + 1;
        MatrizDispersa m = new MatrizDispersa(columnas, iniCtx, iniCtx + k + 1);
        for (FilaRed f : filas) {
            MatrizDispersa.ConstructorFila cf = new MatrizDispersa.ConstructorFila();
            int off = 0;
            for (int col = 0; col < 4; col++) {
                Map<String, Integer> voc = vocab.get(col);
                cf.poner(off + voc.getOrDefault(f.atributo(col), voc.size()), 1.0);
                off += voc.size() + 1;
            }
            cf.poner(off + Math.max(-1, Math.min(6, f.dia())) + 1, 1.0);
            off += 8;
            boolean esObj = f.corte().equals(corteObj);
            ClaveDniCorte clave = new ClaveDniCorte(f.dni(), f.corte());
            double[] pr = esObj ? total.get(f.dni()) : prior.get(clave);
            double npr = 0;
            if (pr != null) {
                for (double v : pr) {
                    npr += v;
                }
                for (int i = 0; i < k; i++) {
                    cf.poner(off + i, pr[i] / Math.max(npr, 1.0));
                }
            }
            off += k;
            cf.poner(off, Math.log1p(npr) / 5.0);
            off += 1;
            String pv = esObj ? ultimo.get(f.dni()) : previo.get(clave);
            cf.poner(off + (pv == null ? k : cidx.getOrDefault(pv, k)), 1.0);
            off += k + 1;
            if (usarContexto) {
                double[] ct = semana.get(clave);
                double[] c = ct == null ? new double[k] : ct.clone();
                Integer yo = cidx.get(f.faseo());
                if (f.etiquetada() && yo != null) {
                    c[yo] -= 1.0;
                }
                double sct = 0;
                for (int i = 0; i < k; i++) {
                    c[i] = Math.max(0, c[i]);
                    sct += c[i];
                }
                for (int i = 0; i < k; i++) {
                    cf.poner(off + i, c[i] / Math.max(sct, 1.0));
                }
                cf.poner(off + k, sct > 0 ? 1.0 : 0.0);
            }
            m.agregar(cf.construir());
        }
        return m;
    }

    private record Entrenamiento(MatrizDispersa x, int[] y, float[] w) {
    }

    /** preparar(): matriz con contexto, dropout del 40% y pesos por clase 1/sqrt(frecuencia). */
    private Entrenamiento preparar(List<FilaRed> filas, Random rnd) {
        MatrizDispersa x = matriz(filas, true);
        for (int i = 0; i < x.getFilas(); i++) {
            if (rnd.nextDouble() < 0.40) {
                x.apagarContexto(i);
            }
        }
        int k = clases.size();
        int[] y = new int[filas.size()];
        double[] frec = new double[k];
        for (int i = 0; i < y.length; i++) {
            y[i] = cidx.get(filas.get(i).faseo());
            frec[y[i]]++;
        }
        float[] w = new float[y.length];
        double suma = 0;
        for (int i = 0; i < y.length; i++) {
            w[i] = (float) (1.0 / Math.sqrt(Math.max(frec[y[i]], 1.0)));
            suma += w[i];
        }
        double mediaW = y.length == 0 ? 1 : suma / y.length;
        for (int i = 0; i < y.length; i++) {
            w[i] = (float) (w[i] / mediaW);
        }
        return new Entrenamiento(x, y, w);
    }

    private List<RedNeuronalFaseo.Epoca> validarRed(List<FilaRed> tr, List<FilaRed> lab, LocalDate cVal, MetricasRed met,
                                                    int epocas, int oculta, long semilla, Random rnd) {
        List<FilaRed> trA = tr.stream().filter(f -> !f.corte().equals(cVal)).toList();
        List<FilaRed> va = lab.stream().filter(f -> f.corte().equals(cVal)).toList();
        if (trA.isEmpty() || va.isEmpty()) {
            return List.of();
        }
        Entrenamiento a = preparar(trA, rnd);
        MatrizDispersa xvCtx = matriz(va, true);
        MatrizDispersa xvSin = matriz(va, false);
        int[] yv = new int[va.size()];
        for (int i = 0; i < yv.length; i++) {
            yv[i] = cidx.get(va.get(i).faseo());
        }
        RedNeuronalFaseo redV = new RedNeuronalFaseo(a.x().getColumnas(), clases.size(), oculta, semilla);
        List<RedNeuronalFaseo.Epoca> curva = redV.entrenar(a.x(), a.y(), a.w(), epocas, 512, 0, xvCtx, yv);
        double[][] pCtx = redV.predecir(xvCtx);
        double[][] pSin = redV.predecir(xvSin);
        int k = clases.size();
        int[] frecA = new int[k];
        for (int yi : a.y()) {
            frecA[yi]++;
        }
        int masComun = 0;
        for (int i = 1; i < k; i++) {
            if (frecA[i] > frecA[masComun]) {
                masComun = i;
            }
        }
        int okCtx = 0;
        int okSin = 0;
        int okTop2 = 0;
        int okBase = 0;
        int[] tp = new int[k];
        int[] predN = new int[k];
        int[] realN = new int[k];
        for (int i = 0; i < yv.length; i++) {
            int pc = RedNeuronalFaseo.argmax(pCtx[i]);
            int ps = RedNeuronalFaseo.argmax(pSin[i]);
            okCtx += pc == yv[i] ? 1 : 0;
            okSin += ps == yv[i] ? 1 : 0;
            int segundo = -1;
            for (int c = 0; c < k; c++) {
                if (c != ps && (segundo < 0 || pSin[i][c] > pSin[i][segundo])) {
                    segundo = c;
                }
            }
            okTop2 += (ps == yv[i] || segundo == yv[i]) ? 1 : 0;
            double[] pri = prior.get(new ClaveDniCorte(va.get(i).dni(), va.get(i).corte()));
            double sPri = 0;
            if (pri != null) {
                for (double v : pri) {
                    sPri += v;
                }
            }
            int base = sPri > 0 ? RedNeuronalFaseo.argmax(pri) : masComun;
            okBase += base == yv[i] ? 1 : 0;
            predN[ps]++;
            realN[yv[i]]++;
            if (ps == yv[i]) {
                tp[ps]++;
            }
        }
        Tabla porClase = new Tabla(List.of("FASEO MO", "Filas validación", "Precisión %", "Cobertura (recall) %"));
        for (int c = 0; c < k; c++) {
            porClase.agregarValores(clases.get(c), realN[c], Numeros.redondear(100.0 * tp[c] / Math.max(1, predN[c]), 1),
                    Numeros.redondear(100.0 * tp[c] / Math.max(1, realN[c]), 1));
        }
        double n = yv.length;
        met.registrarValidacion(Fechas.corta(cVal), yv.length, okCtx / n, okSin / n, okTop2 / n, okBase / n, porClase);
        return curva;
    }

    private static Tabla tablaCurva(List<RedNeuronalFaseo.Epoca> curva) {
        Tabla t = new Tabla(List.of("época", "pérdida", "precisión validación"));
        for (RedNeuronalFaseo.Epoca e : curva) {
            t.agregarValores(e.numero(), e.perdida(), e.precisionValidacion());
        }
        return t;
    }
}
