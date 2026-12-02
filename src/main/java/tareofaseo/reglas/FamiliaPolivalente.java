package tareofaseo.reglas;

import static tareofaseo.modelo.Catalogo.ACERO;
import static tareofaseo.modelo.Catalogo.CONCRETO;
import static tareofaseo.modelo.Catalogo.ELECTROMECANICAS;
import static tareofaseo.modelo.Catalogo.ENCOFRADO;
import static tareofaseo.modelo.Catalogo.FISURAS;
import static tareofaseo.modelo.Catalogo.INSTRUMENTACION;
import static tareofaseo.modelo.Catalogo.MISCELANEOS;
import static tareofaseo.modelo.Catalogo.MOV_TIERRAS;
import static tareofaseo.modelo.Catalogo.OBRAS_PROVISIONALES;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Familias polivalentes que pueden ir a Mov. Tierras: Capataz (supervisión), Ayudante SS.GG./EE.SS.
 * y Peón civil (la familia por defecto, siempre aplica).
 */
public class FamiliaPolivalente extends ReglaFamilia {

    /** Tipo de familia polivalente. */
    public enum Tipo { CAPATAZ, AYUDANTE_SERVICIOS, PEON }

    private final Tipo tipo;

    public FamiliaPolivalente(Tipo tipo) {
        this.tipo = tipo;
    }

    @Override
    public boolean aplica(ContextoOficio ctx) {
        return switch (tipo) {
            case CAPATAZ -> "CAPATAZ".equals(ctx.categoria());
            case AYUDANTE_SERVICIOS -> ctx.puestoContieneAlguna("SS.GG", "SSGG", "EE.SS", "EESS", "SERVICIOS GENERALES");
            case PEON -> true;
        };
    }

    @Override
    public ReglaOficio construir(ContextoOficio ctx) {
        switch (tipo) {
            case CAPATAZ: {
                List<String> perm = ContextoOficio.unirSinDuplicados(ctx.ordenHistorico(), List.of(CONCRETO, ENCOFRADO, ACERO, FISURAS,
                        OBRAS_PROVISIONALES, MOV_TIERRAS, INSTRUMENTACION, ELECTROMECANICAS));
                return new ReglaOficio("SUPERVISIÓN / CAPATAZ", perm, Set.of(), perm.get(0), afinidades(ctx, perm, 0.45, 0.55), false, false);
            }
            case AYUDANTE_SERVICIOS: {
                List<String> base = List.of(OBRAS_PROVISIONALES, CONCRETO, ENCOFRADO, ACERO, FISURAS, MISCELANEOS, INSTRUMENTACION, MOV_TIERRAS);
                List<String> perm = ContextoOficio.unirSinDuplicados(filtrar(ctx.ordenHistorico(), base), base);
                Map<String, Double> afin = afinidades(ctx, perm, 0.55, 0.55);
                afin.put(MOV_TIERRAS, Math.max(0.18, ctx.historico(MOV_TIERRAS, 0.18)));
                return new ReglaOficio("AYUDANTE CIVIL / SS.GG.", perm, Set.of(), perm.get(0), afin, false, false);
            }
            default: {
                List<String> base = List.of(CONCRETO, ENCOFRADO, ACERO, OBRAS_PROVISIONALES, FISURAS, MISCELANEOS, INSTRUMENTACION,
                        ELECTROMECANICAS, MOV_TIERRAS);
                List<String> perm = ContextoOficio.unirSinDuplicados(filtrar(ctx.ordenHistorico(), base), base);
                return new ReglaOficio("PEÓN CIVIL POLIVALENTE", perm, Set.of(), perm.get(0), afinidades(ctx, perm, 0.55, 0.60), false, false);
            }
        }
    }

    private static List<String> filtrar(List<String> orden, List<String> permitidos) {
        List<String> out = new ArrayList<>();
        for (String f : orden) {
            if (permitidos.contains(f)) {
                out.add(f);
            }
        }
        return out;
    }

    private static Map<String, Double> afinidades(ContextoOficio ctx, List<String> perm, double minimo, double siNoHay) {
        Map<String, Double> afin = new LinkedHashMap<>();
        for (String f : perm) {
            afin.put(f, Math.max(minimo, ctx.historico(f, siNoHay)));
        }
        return afin;
    }

    @Override
    public String nombre() {
        return tipo.name();
    }
}
