package tareofaseo.reglas;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Familia de oficio fija definida por palabras clave del puesto (operadores, piping, electromecánica,
 * instrumentación, carpintería, fierrería, geosintéticos). Sus reglas no dependen del historial.
 */
public class FamiliaEspecialista extends ReglaFamilia {

    private final List<String> clavesPuesto;
    private final List<String> clavesCategoria;
    private final ReglaOficio regla;

    public FamiliaEspecialista(List<String> clavesPuesto, List<String> clavesCategoria, String familia,
                               List<String> permitidos, Set<String> prohibidos, String defecto,
                               Map<String, Double> afinidades, boolean exclusivo) {
        this.clavesPuesto = clavesPuesto;
        this.clavesCategoria = clavesCategoria;
        this.regla = new ReglaOficio(familia, permitidos, prohibidos, defecto, afinidades, true, exclusivo);
    }

    @Override
    public boolean aplica(ContextoOficio ctx) {
        for (String k : clavesPuesto) {
            if (ctx.puesto().contains(k)) {
                return true;
            }
        }
        for (String k : clavesCategoria) {
            if (ctx.categoria().contains(k)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ReglaOficio construir(ContextoOficio ctx) {
        return regla;
    }

    @Override
    public String nombre() {
        return regla.getFamilia();
    }
}
