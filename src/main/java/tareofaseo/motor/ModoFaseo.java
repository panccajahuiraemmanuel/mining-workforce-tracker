package tareofaseo.motor;

import tareofaseo.analisis.AnalizadorTareo;
import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenApu;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.ReglaOficio;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Agrupador;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Plantilla común de los modos de faseo (patrón Template Method). Cada modo solo define qué filas fasea
 * ({@link #seleccionarObjetivo}) y cómo decide ({@link #asignar}); el resto (metas APU, contabilidad,
 * reglas de etiqueta, balanceo y empaquetado) es igual para todos.
 */
public abstract class ModoFaseo {

    protected final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();
    protected final SelectorFaseoSemanal selector = new SelectorFaseoSemanal();

    /** Datos que comparten los pasos de una corrida. */
    protected record Contexto(BaseDatosTareo df, ResultadoTareo tareo, ContabilidadHH contabilidad, EstadoDecisiones estado,
                              List<RegistroTareo> fijos) {
    }

    /** Nombre del modo que se muestra al usuario. */
    public abstract String nombre();

    /** Filas (número de fila Excel) del corte que este modo va a fasear. */
    protected abstract Set<Integer> seleccionarObjetivo(BaseDatosTareo df, ResultadoTareo tareo, LocalDate corte);

    /** Decide el faseo de los bloques semanales (ya ordenados por prioridad). */
    protected abstract void asignar(List<BloqueSemanal> bloques, Contexto ctx);

    /** Algoritmo completo del modo. */
    public final ResultadoFaseo ejecutar(BaseDatosTareo bdSesion, ResumenApu apu, ResultadoTareo tareo, ParametrosFaseo p) {
        BaseDatosTareo df = bdSesion.copia();
        LocalDate ult = tareo.getUltimoCorte();
        Set<Integer> objetivo = seleccionarObjetivo(df, tareo, ult);
        List<RegistroTareo> obj = new ArrayList<>();
        List<RegistroTareo> fijos = new ArrayList<>();
        for (RegistroTareo r : df.getRegistros()) {
            if (objetivo.contains(r.getFilaExcel())) {
                obj.add(r);
            } else if (ult != null && ult.equals(r.getCorte())) {
                fijos.add(r);
            }
        }
        CalibradorMetas calibrador = new CalibradorMetas();
        Map<String, MetaFaseo> metas = calibrador.calibrar(apu, tareo, p);
        Map<String, Map<String, Double>> cuadrillas = calibrador.metasCuadrilla(apu, tareo, metas, p.jornadaH());
        ContabilidadHH cont = new ContabilidadHH(cuadrillas);
        for (RegistroTareo r : fijos) {
            if (r.getFaseo() != null) {
                cont.sumar(r.getFaseo(), r.categoria(), r.getHh());
            }
        }
        EstadoDecisiones est = new EstadoDecisiones();
        obj = preasignarReglasEtiqueta(obj, est, df.isTieneEtiqueta());
        Contexto ctx = new Contexto(df, tareo, cont, est, fijos);
        asignar(armarBloques(obj, tareo), ctx);

        BalanceadorCuadrilla.Resultado bal = p.balancear()
                ? new BalanceadorCuadrilla().balancear(df, ult, est, tareo.getHistorico(), tareo.getPerfiles(), p.jornadaH())
                : new BalanceadorCuadrilla.Resultado(tareofaseo.util.Tabla.vacia(), 0);
        ResultadoFaseo res = new Empaquetador().empaquetar(df, ult, est, metas, tareo, nombre(), cuadrillas);
        res.setBalance(bal.tabla(), bal.movimientos());
        return res;
    }

    /** Las filas con etiqueta ANTAUTA van directo a Inducción y salen del faseo semanal. */
    private List<RegistroTareo> preasignarReglasEtiqueta(List<RegistroTareo> obj, EstadoDecisiones est, boolean hayEtiqueta) {
        if (!hayEtiqueta) {
            return obj;
        }
        List<RegistroTareo> resto = new ArrayList<>();
        for (RegistroTareo r : obj) {
            if (ReglasEtiqueta.esAntauta(r.getEtiqueta())) {
                est.decidir(r.getFilaExcel(), Catalogo.INDUCCION, "Regla obligatoria · etiqueta ANTAUTA → MO. Induccion personal", 99.0);
            } else {
                resto.add(r);
            }
        }
        return resto;
    }

    /** Agrupa por DNI (filas ordenadas por fecha) y ordena por prioridad de oficio y HH. */
    protected List<BloqueSemanal> armarBloques(List<RegistroTareo> obj, ResultadoTareo tareo) {
        List<RegistroTareo> orden = new ArrayList<>(obj);
        orden.sort(AnalizadorTareo.POR_FECHA);
        List<BloqueSemanal> bloques = new ArrayList<>();
        Agrupador.agrupar(orden, RegistroTareo::getDniKey).forEach((dk, g) -> {
            RegistroTareo r0 = g.get(0);
            ReglaOficio reg = clasificador.clasificar(primeroNoVacio(g, true), r0.getArea(), r0.categoria(), tareo.getHistorico());
            bloques.add(new BloqueSemanal(dk, g, reg));
        });
        bloques.sort(BloqueSemanal.ORDEN);
        return bloques;
    }

    private static String primeroNoVacio(List<RegistroTareo> g, boolean puesto) {
        for (RegistroTareo r : g) {
            if (!r.getPuesto().isEmpty()) {
                return r.getPuesto();
            }
        }
        return g.get(0).getPuesto();
    }

    /** Asigna el mismo faseo a todas las filas de un bloque y lo suma a la contabilidad. */
    protected void asignarBloque(BloqueSemanal b, String faseo, String razon, double score, Contexto ctx) {
        for (RegistroTareo r : b.filas()) {
            ctx.estado().decidir(r.getFilaExcel(), faseo, razon, score);
            ctx.contabilidad().sumar(faseo, b.categoria(), r.getHh());
        }
    }
}
