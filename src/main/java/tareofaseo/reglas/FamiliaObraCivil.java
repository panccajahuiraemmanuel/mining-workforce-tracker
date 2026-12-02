package tareofaseo.reglas;

import static tareofaseo.modelo.Catalogo.ACERO;
import static tareofaseo.modelo.Catalogo.CONCRETO;
import static tareofaseo.modelo.Catalogo.ENCOFRADO;
import static tareofaseo.modelo.Catalogo.FISURAS;
import static tareofaseo.modelo.Catalogo.MISCELANEOS;
import static tareofaseo.modelo.Catalogo.MOV_TIERRAS;
import static tareofaseo.modelo.Catalogo.OBRAS_PROVISIONALES;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Familias civiles cuyo faseo por defecto sale del historial: Albañilería y Obras Civiles explícitas.
 * Ambas bloquean Mov. Tierras.
 */
public class FamiliaObraCivil extends ReglaFamilia {

    /** Variante de la familia civil. */
    public enum Variante { ALBANILERIA, OBRAS_CIVILES }

    static final List<String> PERMITIDOS = List.of(CONCRETO, ENCOFRADO, ACERO, FISURAS, OBRAS_PROVISIONALES, MISCELANEOS);
    private static final List<String> CATS_OBRAS_CIVILES = List.of("CAPATAZ", "OPERARIO", "OFICIAL");

    private final Variante variante;

    public FamiliaObraCivil(Variante variante) {
        this.variante = variante;
    }

    @Override
    public boolean aplica(ContextoOficio ctx) {
        if (variante == Variante.ALBANILERIA) {
            // "ALBA" captura incluso Ñ dañadas de codificación
            return ctx.puestoContieneAlguna("ALBA", "CONCRETO", "MAMPOS", "TARRAJ", "PISO");
        }
        String p = ctx.puesto();
        String c = ctx.categoria();
        boolean civil = p.contains("OBRAS CIVILES") || ctx.area().contains("OBRAS CIVILES") || (p.contains("CIVIL") && !"PEON".equals(c));
        return civil && CATS_OBRAS_CIVILES.contains(c);
    }

    @Override
    public ReglaOficio construir(ContextoOficio ctx) {
        Map<String, Double> afin = new LinkedHashMap<>();
        if (variante == Variante.ALBANILERIA) {
            afin.put(CONCRETO, 1.00);
            afin.put(ENCOFRADO, 0.85);
            afin.put(ACERO, 0.78);
            afin.put(FISURAS, 0.70);
            afin.put(OBRAS_PROVISIONALES, 0.55);
            afin.put(MISCELANEOS, 0.45);
        } else {
            afin.put(CONCRETO, 0.94);
            afin.put(ENCOFRADO, 0.94);
            afin.put(ACERO, 0.90);
            afin.put(FISURAS, 0.70);
            afin.put(OBRAS_PROVISIONALES, 0.62);
            afin.put(MISCELANEOS, 0.52);
        }
        String defecto = CONCRETO;
        for (String f : ctx.ordenHistorico()) {
            if (PERMITIDOS.contains(f)) {
                defecto = f;
                break;
            }
        }
        String familia = variante == Variante.ALBANILERIA ? "ALBAÑILERÍA / OBRA CIVIL" : "OBRAS CIVILES (" + ctx.categoria() + ")";
        return new ReglaOficio(familia, PERMITIDOS, Set.of(MOV_TIERRAS), defecto, afin, true, false);
    }

    @Override
    public String nombre() {
        return variante == Variante.ALBANILERIA ? "Albañilería" : "Obras civiles";
    }
}
