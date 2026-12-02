package tareofaseo.motor;

import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenApu;
import tareofaseo.modelo.Catalogo;
import tareofaseo.util.Numeros;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Calibración APU (calibrar_metas_ingenieria + construir_metas_cuadrilla): convierte metrados en HH objetivo
 * por faseo y las reparte entre Capataz/Operario/Oficial/Peón.
 */
public class CalibradorMetas {

    public Map<String, MetaFaseo> calibrar(ResumenApu apu, ResultadoTareo tareo, ParametrosFaseo p) {
        ResumenApu.Sinapsis sin = apu.getSinapsis();
        double rConc = sin.ratioConcretoEst();
        double rEnc = sin.ratioEncofrado();
        double rAce = sin.ratioAcero();
        double factor = 1.0 + p.colchonPct() / 100.0;
        double j = p.jornadaH();
        Map<String, Double> ant = tareo.getHhAntFaseo();
        Map<String, Double> med = tareo.getMedianaHistFaseo();
        double refC = ant.getOrDefault(Catalogo.CONCRETO, med.getOrDefault(Catalogo.CONCRETO, 1100.0));
        double refE = ant.getOrDefault(Catalogo.ENCOFRADO, med.getOrDefault(Catalogo.ENCOFRADO, 1400.0));
        double refA = ant.getOrDefault(Catalogo.ACERO, med.getOrDefault(Catalogo.ACERO, 600.0));
        double m3 = p.m3Concreto();
        double kg = p.kgAcero();
        double m2 = p.m2Encofrado();

        double hhApuC = 0;
        double hhObjC = 0;
        if (m3 > 0) {
            hhApuC = Numeros.redondear(m3 * rConc, 2);
            hhObjC = Numeros.redondearJornada(Math.max(hhApuC * factor, hhApuC + j), j);
        }
        double metE;
        String undE;
        double hhApuE;
        double hhObjE;
        if (m2 > 0) {
            metE = Numeros.redondear(m2, 2);
            undE = "m² (Ingresado)";
            hhApuE = Numeros.redondear(metE * rEnc, 2);
            hhObjE = Numeros.redondearJornada(hhApuE * factor, j);
        } else if (m3 <= 0) {
            metE = 0;
            undE = "m² (Auto APU)";
            hhApuE = 0;
            hhObjE = 0;
        } else {
            metE = Numeros.redondear(m3 * sin.m2EncPorM3(), 2);
            undE = "m² (Estimado APU)";
            hhApuE = Numeros.redondear(metE * rEnc, 2);
            hhObjE = Numeros.redondearJornada(Math.max(0.60 * hhApuE * factor + 0.40 * refE, hhObjC + 2 * j), j);
        }
        double hhApuA = kg > 0 ? Numeros.redondear(kg * rAce, 2) : 0.0;
        double hhObjA;
        if (kg <= 0) {
            hhObjA = Numeros.redondearJornada(Math.min(refA * 0.25, 120.0), j);
        } else if (hhApuA >= refA * 0.65) {
            hhObjA = Numeros.redondearJornada(hhApuA * factor, j);
        } else {
            double escala = Math.min(1.35, Math.max(0.35, kg / 250.0));
            hhObjA = Numeros.redondearJornada(Math.max(hhApuA * factor, refA * (0.45 + 0.55 * escala)), j);
        }
        Map<String, MetaFaseo> metas = new LinkedHashMap<>();
        metas.put(Catalogo.CONCRETO, new MetaFaseo(Numeros.redondear(m3, 2), "m³", rConc, hhApuC, hhObjC, Numeros.redondear(refC, 1)));
        metas.put(Catalogo.ENCOFRADO, new MetaFaseo(metE, undE, rEnc, hhApuE, hhObjE, Numeros.redondear(refE, 1)));
        metas.put(Catalogo.ACERO, new MetaFaseo(Numeros.redondear(kg, 2), "kg", rAce, hhApuA, hhObjA, Numeros.redondear(refA, 1)));
        return metas;
    }

    /** construir_metas_cuadrilla: HH objetivo por faseo y categoría. */
    public Map<String, Map<String, Double>> metasCuadrilla(ResumenApu apu, ResultadoTareo tareo, Map<String, MetaFaseo> metas, double jornada) {
        Map<String, Map<String, Double>> out = new LinkedHashMap<>();
        for (String f : Catalogo.FASEOS_CIVILES) {
            out.put(f, distribuir(apu, tareo, f, metas.get(f).getHhObjetivoBd(), jornada));
        }
        for (String f : List.of(Catalogo.FISURAS, Catalogo.MISCELANEOS, Catalogo.INSTRUMENTACION, Catalogo.ELECTROMECANICAS,
                Catalogo.OBRAS_PROVISIONALES, Catalogo.PIPING, Catalogo.GEOSINTETICOS)) {
            Map<String, Double> m = new LinkedHashMap<>();
            for (String c : Catalogo.CATEGORIAS) {
                double v = tareo.getMedianaHistCat().getOrDefault(new ResultadoTareo.ClaveFaseoCategoria(f, c), 0.0);
                m.put(c, Numeros.redondearJornada(Math.max(0.0, Double.isNaN(v) ? 0.0 : v), jornada));
            }
            out.put(f, m);
        }
        return out;
    }

    private Map<String, Double> distribuir(ResumenApu apu, ResultadoTareo tareo, String f, double hhTot, double jornada) {
        Map<String, Double> res = new LinkedHashMap<>();
        if (hhTot <= 0) {
            for (String c : Catalogo.CATEGORIAS) {
                res.put(c, 0.0);
            }
            return res;
        }
        ResumenApu.FaseoApu fa = apu.faseo(f);
        Map<String, Double> hc = tareo.getPctHistCat().getOrDefault(f, Map.of());
        Map<String, Double> w = new LinkedHashMap<>();
        for (String c : Catalogo.CATEGORIAS) {
            double pa = fa == null ? 0.0 : fa.pctApu(c);
            double ph = hc.getOrDefault(c, 0.0);
            w.put(c, (pa > 0 && ph > 0) ? 0.50 * pa + 0.50 * ph : Math.max(pa, ph));
        }
        double sw = w.values().stream().mapToDouble(Double::doubleValue).sum();
        if (sw == 0) {
            sw = 1.0;
        }
        double ac = 0;
        for (String c : List.of("CAPATAZ", "OFICIAL", "OPERARIO")) {
            double v = Math.max(0.0, Numeros.redondearJornada(hhTot * (w.get(c) / sw), jornada));
            res.put(c, v);
            ac += v;
        }
        res.put("PEON", Math.max(0.0, Numeros.redondearJornada(hhTot - ac, jornada)));
        return res;
    }
}
