package tareofaseo.analisis;

import tareofaseo.modelo.Catalogo;
import tareofaseo.util.Numeros;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Motor analítico del APU (analizar_apu_completo): detecta columnas, agrupa partidas y calcula ratios. */
public class AnalizadorApu {

    private static final List<String> CATS = Catalogo.CATEGORIAS;

    /** Una fila válida del APU (con etiqueta de faseo numérica). */
    private record FilaApu(int etq, String faseo, String cat, String cod, String part, double cuad, double cant,
                           double met, double hht, double jorn) {
    }

    /** Partida agrupada. */
    private record Partida(int etq, String faseo, String cod, String part, double metrado, double jornada, double ratio,
                           double hh, double cuadrilla, String categorias) {
    }

    private Object[][] raw;
    private int nCols;
    private List<String> headers;
    private List<Object[]> datos;

    public ResumenApu analizar(Object[][] grilla) {
        this.raw = grilla;
        this.nCols = grilla.length == 0 ? 0 : grilla[0].length;
        detectarEncabezado();

        int colEtq = buscarCol(List.of("ID FASEO", "FASEO", "ETIQUETA", "COD FASE"), 3);
        int validasEtq = 0;
        for (Object[] f : datos) {
            double v = Numeros.aNumero(at(f, colEtq));
            if (!Double.isNaN(v) && v == Math.rint(v) && Catalogo.FASEO_POR_ID.containsKey((int) v)) {
                validasEtq++;
            }
        }
        if (validasEtq < 3 && nCols > 3) {
            colEtq = 3;
        }
        int colCod = buscarCol(List.of("COD PPTO", "ITEM", "CODIGO PARTIDA"), 5);
        int colPart = buscarCol(List.of("PARTIDA", "DESCRIPCION PARTIDA"), 6);
        int colJorn = buscarCol(List.of("JORNADA"), 7);
        int colCat = buscarCol(List.of("RECURSO"), 11);
        int colCuad = corregirNumerica(buscarCol(List.of("CUAD"), 19), 19);
        int colCant = corregirNumerica(buscarCol(List.of("CANT."), 20), 20);
        int colMet = corregirNumerica(buscarCol(List.of("METRADO"), 24), 24);
        int colHht = corregirNumerica(buscarCol(List.of("HH TOTAL", "CANTIDAD HH", "TOTAL HH"), 26), 26);
        boolean hayCategoria = false;
        for (Object[] f : datos) {
            if (CATS.contains(Texto.aTexto(at(f, colCat)).trim().toUpperCase(Locale.ROOT))) {
                hayCategoria = true;
                break;
            }
        }
        if (!hayCategoria && nCols > 11) {
            colCat = 11;
        }

        List<FilaApu> filas = new ArrayList<>();
        for (Object[] f : datos) {
            double e = Numeros.aNumero(at(f, colEtq));
            if (Double.isNaN(e)) {
                continue;
            }
            int etq = (int) e;
            double cant = Numeros.aNumeroOCero(at(f, colCant));
            double met = Numeros.aNumeroOCero(at(f, colMet));
            double hht = Numeros.aNumeroOCero(at(f, colHht));
            if (hht <= 0 && cant > 0 && met > 0) {
                hht = cant * met;
            }
            filas.add(new FilaApu(etq, Catalogo.nombreDe(etq), str(at(f, colCat)).trim().toUpperCase(Locale.ROOT),
                    str(at(f, colCod)).trim(), str(at(f, colPart)).trim(), Numeros.aNumeroOCero(at(f, colCuad)), cant, met, hht,
                    Numeros.aNumeroOCero(at(f, colJorn))));
        }
        List<Partida> partidas = agruparPartidas(filas);

        Map<String, ResumenApu.FaseoApu> resumen = new LinkedHashMap<>();
        Tabla tablaFaseos = new Tabla(List.of("ID FASEO", "FASEO MO", "Partidas", "Metrado PPTO", "HH PPTO Total", "Ratio HH/Und",
                "% CAPATAZ", "% OPERARIO", "% OFICIAL", "% PEON"));
        TreeSet<Integer> etiquetas = new TreeSet<>();
        filas.forEach(f -> etiquetas.add(f.etq()));
        for (int etq : etiquetas) {
            String fNom = Catalogo.nombreDe(etq);
            List<FilaApu> sub = filas.stream().filter(f -> f.etq() == etq).toList();
            List<Partida> subP = partidas.stream().filter(p -> p.etq() == etq).toList();
            double metTot = subP.stream().mapToDouble(Partida::metrado).sum();
            double hhTot = sub.stream().mapToDouble(FilaApu::hht).sum();
            Map<String, double[]> stats = new LinkedHashMap<>();
            for (String cat : CATS) {
                List<FilaApu> sc = sub.stream().filter(f -> f.cat().equals(cat)).toList();
                double hhU = 0;
                double cuad = 0;
                double hCat = 0;
                if (!sc.isEmpty()) {
                    double ms = sc.stream().mapToDouble(FilaApu::met).sum();
                    hhU = ms > 0 ? sc.stream().mapToDouble(f -> f.cant() * f.met()).sum() / ms : sc.stream().mapToDouble(FilaApu::cant).average().orElse(0);
                    cuad = ms > 0 ? sc.stream().mapToDouble(f -> f.cuad() * f.met()).sum() / ms : sc.stream().mapToDouble(FilaApu::cuad).average().orElse(0);
                    hCat = sc.stream().mapToDouble(FilaApu::hht).sum();
                }
                stats.put(cat, new double[]{Numeros.redondear(cuad, 3), Numeros.redondear(hhU, 4), Numeros.redondear(hCat, 2)});
            }
            double rSum = stats.values().stream().mapToDouble(v -> v[1]).sum();
            double hSum = stats.values().stream().mapToDouble(v -> v[2]).sum();
            Map<String, ResumenApu.CategoriaApu> cats = new LinkedHashMap<>();
            for (String cat : CATS) {
                double[] v = stats.get(cat);
                double pct = hSum > 0 ? v[2] / hSum : (rSum > 0 ? v[1] / rSum : 0.0);
                cats.put(cat, new ResumenApu.CategoriaApu(v[0], v[1], v[2], Numeros.redondear(pct, 4)));
            }
            double rReal = metTot > 0 ? hhTot / metTot : rSum;
            double ratio = Numeros.redondear(rReal > 0 ? rReal : rSum, 4);
            resumen.put(fNom, new ResumenApu.FaseoApu(etq, subP.size(), cats, ratio, Numeros.redondear(metTot, 2), Numeros.redondear(hhTot, 2)));
            tablaFaseos.agregarValores(etq, fNom, subP.size(), Numeros.redondear(metTot, 2), Numeros.redondear(hhTot, 2), ratio,
                    Numeros.redondear(cats.get("CAPATAZ").pctApu() * 100, 1), Numeros.redondear(cats.get("OPERARIO").pctApu() * 100, 1),
                    Numeros.redondear(cats.get("OFICIAL").pctApu() * 100, 1), Numeros.redondear(cats.get("PEON").pctApu() * 100, 1));
        }
        Object[][] porDefecto = {{Catalogo.CONCRETO, 107, 6.45}, {Catalogo.ENCOFRADO, 109, 2.00}, {Catalogo.ACERO, 110, 0.108}};
        for (Object[] d : porDefecto) {
            if (!resumen.containsKey((String) d[0])) {
                Map<String, ResumenApu.CategoriaApu> cats = new LinkedHashMap<>();
                for (String c : CATS) {
                    cats.put(c, new ResumenApu.CategoriaApu(0, 0, 0, 0.25));
                }
                resumen.put((String) d[0], new ResumenApu.FaseoApu((Integer) d[1], 0, cats, (Double) d[2], 0, 0));
            }
        }
        ResumenApu.Sinapsis sin = calcularSinapsis(resumen, partidas, filas);
        return new ResumenApu(resumen, sin, tablaFaseos, tablaPartidas(partidas));
    }

    private void detectarEncabezado() {
        Integer filaHdr = null;
        for (int idx = 0; idx < Math.min(15, raw.length); idx++) {
            List<String> valores = new ArrayList<>();
            for (Object v : raw[idx]) {
                valores.add(Texto.normalizar(v));
            }
            int n = 0;
            for (String k : List.of("RECURSO", "PARTIDA", "CUAD", "METRADO", "JORNADA", "CANT")) {
                if (valores.stream().anyMatch(v -> v.contains(k))) {
                    n++;
                }
            }
            if (n >= 3) {
                filaHdr = idx;
                break;
            }
        }
        headers = new ArrayList<>();
        datos = new ArrayList<>();
        int desde;
        if (filaHdr != null) {
            for (Object v : raw[filaHdr]) {
                headers.add(Texto.normalizar(v));
            }
            desde = filaHdr + 1;
        } else {
            for (int i = 0; i < nCols; i++) {
                headers.add("");
            }
            desde = raw.length > 5 ? 5 : 0;
        }
        for (int i = desde; i < raw.length; i++) {
            datos.add(raw[i]);
        }
    }

    private int buscarCol(List<String> palabras, int fb) {
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i);
            for (String p : palabras) {
                if (h.contains(p)) {
                    return i;
                }
            }
        }
        return fb < nCols ? fb : nCols - 1;
    }

    private int corregirNumerica(int col, int fb) {
        int n = 0;
        for (Object[] f : datos) {
            if (!Double.isNaN(Numeros.aNumero(at(f, col)))) {
                n++;
            }
        }
        return (n < 3 && nCols > fb) ? fb : col;
    }

    private static Object at(Object[] f, int c) {
        return c >= 0 && c < f.length ? f[c] : null;
    }

    private static String str(Object v) {
        return v == null ? "nan" : Texto.aTexto(v);
    }

    private List<Partida> agruparPartidas(List<FilaApu> filas) {
        Comparator<FilaApu> cmp = Comparator.comparingInt(FilaApu::etq).thenComparing(FilaApu::faseo)
                .thenComparing(FilaApu::cod).thenComparing(FilaApu::part);
        TreeMap<FilaApu, List<FilaApu>> grupos = new TreeMap<>(cmp);
        for (FilaApu f : filas) {
            grupos.computeIfAbsent(f, k -> new ArrayList<>()).add(f);
        }
        List<Partida> out = new ArrayList<>();
        for (Map.Entry<FilaApu, List<FilaApu>> e : grupos.entrySet()) {
            List<FilaApu> g = e.getValue();
            Set<String> cats = new TreeSet<>();
            for (FilaApu f : g) {
                if (!f.cat().isEmpty() && !f.cat().equals("NAN")) {
                    cats.add(f.cat());
                }
            }
            FilaApu k = e.getKey();
            out.add(new Partida(k.etq(), k.faseo(), k.cod(), k.part(), g.get(0).met(),
                    g.stream().mapToDouble(FilaApu::jorn).max().orElse(0), g.stream().mapToDouble(FilaApu::cant).sum(),
                    g.stream().mapToDouble(FilaApu::hht).sum(), g.stream().mapToDouble(FilaApu::cuad).sum(), String.join(", ", cats)));
        }
        out.sort(Comparator.comparingInt(Partida::etq).thenComparing(Partida::cod));
        return out;
    }

    private ResumenApu.Sinapsis calcularSinapsis(Map<String, ResumenApu.FaseoApu> resumen, List<Partida> partidas, List<FilaApu> filas) {
        double hhEst = 0;
        double metEst = 0;
        boolean hay = false;
        for (Partida p : partidas) {
            String part = p.part().toUpperCase(Locale.ROOT);
            if (p.etq() == 107 && (part.contains("28") || part.contains("210") || part.contains("20") || part.contains("ESTRUCT"))) {
                hay = true;
                hhEst += p.hh();
                metEst += p.metrado();
            }
        }
        double ratioConcEst;
        double metConcEst;
        if (hay && metEst > 0) {
            ratioConcEst = hhEst / metEst;
            metConcEst = metEst;
        } else {
            ratioConcEst = resumen.get(Catalogo.CONCRETO).ratioHhUnd();
            metConcEst = resumen.get(Catalogo.CONCRETO).metradoPpto();
        }
        double metEnc = resumen.get(Catalogo.ENCOFRADO).metradoPpto();
        double metAce = resumen.get(Catalogo.ACERO).metradoPpto();
        List<Double> jornadas = new ArrayList<>();
        for (FilaApu f : filas) {
            if (f.jorn() != 0) {
                jornadas.add(f.jorn());
            }
        }
        double jornada = Numeros.mediana(jornadas);
        if (Double.isNaN(jornada) || jornada == 0) {
            jornada = 10.0;
        }
        return new ResumenApu.Sinapsis(
                Numeros.redondear(ratioConcEst, 4),
                Numeros.redondear(resumen.get(Catalogo.ENCOFRADO).ratioHhUnd(), 4),
                Numeros.redondear(resumen.get(Catalogo.ACERO).ratioHhUnd(), 4),
                Numeros.redondear(metConcEst > 0 && metEnc > 0 ? metEnc / metConcEst : 2.4551, 4),
                Numeros.redondear(metConcEst > 0 && metAce > 0 ? metAce / metConcEst : 76.8017, 2),
                Numeros.redondear(jornada, 1),
                partidas.size(),
                Numeros.redondear(partidas.stream().mapToDouble(Partida::hh).sum(), 2));
    }

    private Tabla tablaPartidas(List<Partida> partidas) {
        Tabla t = new Tabla(List.of("ID FASEO", "FASEO MO", "Cod PPTO", "Partida PPTO", "Metrado PPTO", "Jornada", "Ratio HH/Und",
                "HH PPTO Total", "Cuadrilla Total", "Categorías"));
        for (Partida p : partidas) {
            t.agregarValores(p.etq(), p.faseo(), p.cod(), p.part(), p.metrado(), p.jornada(), p.ratio(), p.hh(), p.cuadrilla(), p.categorias());
        }
        return t;
    }
}
