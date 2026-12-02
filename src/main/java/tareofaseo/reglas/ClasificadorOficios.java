package tareofaseo.reglas;

import static tareofaseo.modelo.Catalogo.ACERO;
import static tareofaseo.modelo.Catalogo.CONCRETO;
import static tareofaseo.modelo.Catalogo.ELECTROMECANICAS;
import static tareofaseo.modelo.Catalogo.ENCOFRADO;
import static tareofaseo.modelo.Catalogo.GEOSINTETICOS;
import static tareofaseo.modelo.Catalogo.INDUCCION;
import static tareofaseo.modelo.Catalogo.INSTRUMENTACION;
import static tareofaseo.modelo.Catalogo.MISCELANEOS;
import static tareofaseo.modelo.Catalogo.MOV_TIERRAS;
import static tareofaseo.modelo.Catalogo.OBRAS_PROVISIONALES;
import static tareofaseo.modelo.Catalogo.OPERADORES;
import static tareofaseo.modelo.Catalogo.PIPING;

import tareofaseo.util.Texto;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Reglas duras de oficio (sección 4 del Python): "cero albañiles/carpinteros en Mov. Tierras".
 * Recorre la cadena de familias y guarda en caché el resultado (lru_cache del original).
 */
public final class ClasificadorOficios {

    /** Resultado de validar una asignación faseo ↔ oficio. */
    public record Validacion(boolean valida, ReglaOficio regla) {
    }

    private static final ClasificadorOficios INSTANCIA = new ClasificadorOficios();
    private static final int TAMANIO_CACHE = 16384;

    private final List<ReglaFamilia> cadena;
    private final Map<String, ReglaOficio> cache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ReglaOficio> eldest) {
            return size() > TAMANIO_CACHE;
        }
    };

    private ClasificadorOficios() {
        cadena = List.of(
                new FamiliaEspecialista(List.of("OPERADOR", "CONDUCTOR", "CHOFER"), List.of("OPERADOR"), "OPERACIÓN DE EQUIPOS",
                        List.of(OPERADORES, INDUCCION), Set.of(MOV_TIERRAS, CONCRETO, ENCOFRADO, ACERO), OPERADORES,
                        mapa(OPERADORES, 1.0, INDUCCION, 0.4), true),
                new FamiliaEspecialista(List.of("GEOSINT", "TERMOFUS"), List.of("GEOSINT"), "GEOSINTÉTICOS",
                        List.of(GEOSINTETICOS, INDUCCION), Set.of(MOV_TIERRAS), GEOSINTETICOS, mapa(GEOSINTETICOS, 1.0), true),
                new FamiliaEspecialista(List.of("PIPING", "TUBER", "GASFIT", "HDPE"), List.of(), "PIPING / TUBERÍAS",
                        List.of(PIPING, ELECTROMECANICAS, OBRAS_PROVISIONALES), Set.of(MOV_TIERRAS), PIPING,
                        mapa(PIPING, 1.0, ELECTROMECANICAS, 0.45, OBRAS_PROVISIONALES, 0.30), true),
                new FamiliaEspecialista(List.of("ELECTR", "MECANIC", "SOLDAD", "MONTAJ", "CALDER"), List.of(), "ELECTROMECÁNICA",
                        List.of(ELECTROMECANICAS, INSTRUMENTACION, PIPING, MISCELANEOS), Set.of(MOV_TIERRAS), ELECTROMECANICAS,
                        mapa(ELECTROMECANICAS, 1.0, INSTRUMENTACION, 0.50, PIPING, 0.40, MISCELANEOS, 0.25), true),
                new FamiliaEspecialista(List.of("INSTRUMENT", "TOPOGRAF", "NIVELAD"), List.of(), "INSTRUMENTACIÓN",
                        List.of(INSTRUMENTACION, OBRAS_PROVISIONALES, MISCELANEOS), Set.of(MOV_TIERRAS), INSTRUMENTACION,
                        mapa(INSTRUMENTACION, 1.0, OBRAS_PROVISIONALES, 0.35, MISCELANEOS, 0.25), true),
                new FamiliaEspecialista(List.of("CARPINT", "ENCOFR"), List.of(), "CARPINTERÍA / ENCOFRADO",
                        List.of(ENCOFRADO, CONCRETO, ACERO, OBRAS_PROVISIONALES, MISCELANEOS), Set.of(MOV_TIERRAS), ENCOFRADO,
                        mapa(ENCOFRADO, 1.0, CONCRETO, 0.45, ACERO, 0.30, OBRAS_PROVISIONALES, 0.35, MISCELANEOS, 0.25), false),
                new FamiliaEspecialista(List.of("FIERR", "ACERO", "ARMADOR"), List.of(), "FIERRERÍA / ACERO",
                        List.of(ACERO, CONCRETO, ENCOFRADO), Set.of(MOV_TIERRAS), ACERO,
                        mapa(ACERO, 1.0, CONCRETO, 0.40, ENCOFRADO, 0.35), false),
                new FamiliaObraCivil(FamiliaObraCivil.Variante.ALBANILERIA),
                new FamiliaObraCivil(FamiliaObraCivil.Variante.OBRAS_CIVILES),
                new FamiliaOficialOperario(),
                new FamiliaPolivalente(FamiliaPolivalente.Tipo.CAPATAZ),
                new FamiliaPolivalente(FamiliaPolivalente.Tipo.AYUDANTE_SERVICIOS),
                new FamiliaPolivalente(FamiliaPolivalente.Tipo.PEON));
    }

    public static ClasificadorOficios getInstancia() {
        return INSTANCIA;
    }

    private static Map<String, Double> mapa(Object... kv) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], (Double) kv[i + 1]);
        }
        return m;
    }

    /** clasificar_oficio_y_reglas(puesto, area, categoria, hist_map). */
    public ReglaOficio clasificar(String puesto, String area, String categoria, MapaHistorico historico) {
        String p = Texto.normalizar(puesto);
        String a = Texto.normalizar(area);
        String c = Texto.normalizar(categoria);
        Map<String, Double> dist = historico == null ? Map.of() : historico.distribucion(p, c);
        TreeMap<String, Double> ordenada = new TreeMap<>(dist);
        String clave = p + "\u0001" + a + "\u0001" + c + "\u0001" + ordenada;
        synchronized (cache) {
            ReglaOficio r = cache.get(clave);
            if (r != null) {
                return r;
            }
        }
        ContextoOficio ctx = ContextoOficio.de(p, a, c, ordenada);
        ReglaOficio r = null;
        for (ReglaFamilia f : cadena) {
            if (f.aplica(ctx)) {
                r = f.construir(ctx);
                break;
            }
        }
        synchronized (cache) {
            cache.put(clave, r);
        }
        return r;
    }

    /** es_asignacion_valida: la inducción siempre es válida por oficio (la gobierna la etiqueta). */
    public Validacion validar(String puesto, String area, String categoria, String faseo, MapaHistorico historico) {
        ReglaOficio regla = clasificar(puesto, area, categoria, historico);
        if (INDUCCION.equals(faseo)) {
            return new Validacion(true, regla);
        }
        boolean ok = !regla.getProhibidos().contains(faseo) && regla.getPermitidos().contains(faseo);
        return new Validacion(ok, regla);
    }
}
