package tareofaseo.analisis;

import tareofaseo.util.Tabla;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Resultado del análisis del APU: ratios por faseo, % por categoría y la "sinapsis" Concreto/Encofrado/Acero. */
public class ResumenApu {

    /** Datos de una categoría (CAPATAZ, OPERARIO, OFICIAL, PEON) dentro de un faseo. */
    public record CategoriaApu(double cuadrillaApu, double hhPorUnd, double hhPptoTotal, double pctApu) {
    }

    /** Resumen de un faseo del APU. */
    public record FaseoApu(int etiqueta, int nPartidas, Map<String, CategoriaApu> categorias, double ratioHhUnd,
                           double metradoPpto, double hhPptoTotal) {
        public double pctApu(String categoria) {
            CategoriaApu c = categorias.get(categoria);
            return c == null ? 0.0 : c.pctApu();
        }
    }

    /** Ratios clave para calibrar metas (resumen["sinapsis"]). */
    public record Sinapsis(double ratioConcretoEst, double ratioEncofrado, double ratioAcero, double m2EncPorM3,
                           double kgAcePorM3, double jornadaApu, int totalPartidas, double totalHhPpto) {
    }

    private final Map<String, FaseoApu> faseos;
    private final Sinapsis sinapsis;
    private final Tabla tablaFaseos;
    private final Tabla tablaPartidas;

    public ResumenApu(Map<String, FaseoApu> faseos, Sinapsis sinapsis, Tabla tablaFaseos, Tabla tablaPartidas) {
        this.faseos = Collections.unmodifiableMap(new LinkedHashMap<>(faseos));
        this.sinapsis = sinapsis;
        this.tablaFaseos = tablaFaseos;
        this.tablaPartidas = tablaPartidas;
    }

    public FaseoApu faseo(String nombre) {
        return faseos.get(nombre);
    }

    public boolean tieneFaseo(String nombre) {
        return faseos.containsKey(nombre);
    }

    public Map<String, FaseoApu> getFaseos() {
        return faseos;
    }

    public Sinapsis getSinapsis() {
        return sinapsis;
    }

    public Tabla getTablaFaseos() {
        return tablaFaseos;
    }

    public Tabla getTablaPartidas() {
        return tablaPartidas;
    }
}
