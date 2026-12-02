package tareofaseo.reglas;

import static tareofaseo.modelo.Catalogo.MOV_TIERRAS;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cualquier otro OFICIAL / OPERARIO: Mov. Tierras bloqueado salvo que su historial tenga ≥ 60% en Tierras.
 */
public class FamiliaOficialOperario extends ReglaFamilia {

    @Override
    public boolean aplica(ContextoOficio ctx) {
        return "OFICIAL".equals(ctx.categoria()) || "OPERARIO".equals(ctx.categoria());
    }

    @Override
    public ReglaOficio construir(ContextoOficio ctx) {
        String c = ctx.categoria();
        List<String> baseCivil = FamiliaObraCivil.PERMITIDOS;
        double pctMt = ctx.historico(MOV_TIERRAS, 0.0);
        if (pctMt >= 0.60) {
            List<String> perm = ContextoOficio.unirSinDuplicados(ctx.ordenHistorico(), List.of(MOV_TIERRAS), baseCivil);
            Map<String, Double> afin = new LinkedHashMap<>();
            for (String f : perm) {
                afin.put(f, Math.max(0.35, ctx.historico(f, 0.35)));
            }
            return new ReglaOficio(c + " TIERRAS (HISTÓRICO)", perm, Set.of(), perm.get(0), afin, false, false);
        }
        List<String> perm = new ArrayList<>();
        for (String f : ctx.ordenHistorico()) {
            if (!MOV_TIERRAS.equals(f)) {
                perm.add(f);
            }
        }
        for (String f : baseCivil) {
            if (!perm.contains(f)) {
                perm.add(f);
            }
        }
        Map<String, Double> afin = new LinkedHashMap<>();
        for (String f : perm) {
            afin.put(f, Math.max(0.45, ctx.historico(f, 0.55)));
        }
        return new ReglaOficio(c + " TÉCNICO / CIVIL", perm, Set.of(MOV_TIERRAS), perm.get(0), afin, true, false);
    }

    @Override
    public String nombre() {
        return "Oficial / Operario";
    }
}
