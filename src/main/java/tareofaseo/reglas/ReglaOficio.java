package tareofaseo.reglas;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resultado de clasificar un oficio: qué faseos puede tener, cuáles tiene prohibidos y su afinidad con cada uno.
 * Objeto inmutable (en Python era un dict).
 */
public final class ReglaOficio {

    private final String familia;
    private final List<String> permitidos;
    private final Set<String> prohibidos;
    private final String defecto;
    private final Map<String, Double> afinidades;
    private final boolean bloqueaMovTierras;
    private final boolean exclusivo;

    public ReglaOficio(String familia, List<String> permitidos, Set<String> prohibidos, String defecto,
                       Map<String, Double> afinidades, boolean bloqueaMovTierras, boolean exclusivo) {
        this.familia = familia;
        this.permitidos = List.copyOf(permitidos);
        this.prohibidos = Set.copyOf(prohibidos);
        this.defecto = defecto;
        this.afinidades = Collections.unmodifiableMap(new LinkedHashMap<>(afinidades));
        this.bloqueaMovTierras = bloqueaMovTierras;
        this.exclusivo = exclusivo;
    }

    /** Copia con otra lista de permitidos (el auditor quita Inducción). */
    public ReglaOficio conPermitidos(List<String> nuevos) {
        return new ReglaOficio(familia, nuevos, prohibidos, defecto, afinidades, bloqueaMovTierras, exclusivo);
    }

    public boolean permite(String faseo) {
        return permitidos.contains(faseo) && !prohibidos.contains(faseo);
    }

    public double afinidad(String faseo, double porDefecto) {
        return afinidades.getOrDefault(faseo, porDefecto);
    }

    public String getFamilia() {
        return familia;
    }

    public List<String> getPermitidos() {
        return permitidos;
    }

    public Set<String> getProhibidos() {
        return prohibidos;
    }

    public String getDefecto() {
        return defecto;
    }

    public Map<String, Double> getAfinidades() {
        return afinidades;
    }

    public boolean isBloqueaMovTierras() {
        return bloqueaMovTierras;
    }

    public boolean isExclusivo() {
        return exclusivo;
    }
}
