package tareofaseo.modelo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Catálogo de dominio y parámetros del motor (sección 1 del Python: COLOR_FASEO, MAPEO_ID_FASEO, umbrales...).
 */
public final class Catalogo {

    public static final String CONCRETO = "MO. Concreto";
    public static final String ACERO = "MO. Acero";
    public static final String ENCOFRADO = "MO. Encofrado";
    public static final String FISURAS = "MO. Fisuras";
    public static final String OBRAS_PROVISIONALES = "MO. Obras provisionales";
    public static final String MISCELANEOS = "MO. Miscelaneos";
    public static final String INSTRUMENTACION = "MO. Instrumentación";
    public static final String ELECTROMECANICAS = "MO. Electromecanicas";
    public static final String MOV_TIERRAS = "MO. Mov. Tierrras";
    public static final String INDUCCION = "MO. Induccion personal";
    public static final String OPERADORES = "Operadores de Equipo";
    public static final String PIPING = "MO. Piping";
    public static final String GEOSINTETICOS = "MO. Geosintéticos";

    public static final Map<String, Integer> ID_FASEO;
    public static final Map<Integer, String> FASEO_POR_ID;
    public static final Map<String, String> COLOR_FASEO;
    public static final Map<String, String> COLOR_FASEO_TABLA;

    public static final List<String> FASEOS_CIVILES = List.of(CONCRETO, ENCOFRADO, ACERO);
    public static final List<String> CATEGORIAS = List.of("CAPATAZ", "OPERARIO", "OFICIAL", "PEON");
    public static final Set<String> FASEOS_NO_DONANTES = Set.of(OPERADORES, INDUCCION);

    // Parámetros del motor de razonamiento
    public static final double UMBRAL_CONFIANZA_REVISION = 60.0;
    public static final double DIAS_HIST_FIABLE = 15;
    public static final double COBERTURA_MIN = 0.85;
    public static final double COBERTURA_MAX = 1.15;
    public static final int N_CORTES_BASE = 6;
    public static final double PRESENCIA_MIN_FALTANTE = 0.60;
    public static final double TOLERANCIA_CUADRILLA = 0.10;
    public static final int DIAS_PERIODO = 7;

    // Reglas de etiqueta y colores de exportación
    public static final String REGLA_MINA = "MINA → nunca Inducción";
    public static final String REGLA_ANTAUTA = "ANTAUTA → siempre Inducción";
    public static final String TIPO_VACIA = "Celda vacía";
    public static final String TIPO_FALSA_INDUCCION = "🟧 Falsa inducción";
    public static final String TIPO_ANTAUTA = "🟧 ANTAUTA → Inducción";
    public static final Set<String> TIPOS_OBLIGATORIOS = Set.of(TIPO_VACIA, TIPO_FALSA_INDUCCION, TIPO_ANTAUTA);
    public static final String NARANJA_EXCEL = "FFC000";
    public static final String NARANJA_SUAVE_EXCEL = "FCD5B4";
    public static final String AMARILLO_EXCEL = "FFFF00";
    public static final List<String> DIAS_ES = List.of("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom");

    static {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put(OPERADORES, 101);
        m.put(OBRAS_PROVISIONALES, 102);
        m.put(MOV_TIERRAS, 103);
        m.put(GEOSINTETICOS, 104);
        m.put(PIPING, 106);
        m.put(CONCRETO, 107);
        m.put(FISURAS, 108);
        m.put(ENCOFRADO, 109);
        m.put(ACERO, 110);
        m.put(MISCELANEOS, 111);
        m.put(INSTRUMENTACION, 112);
        m.put(ELECTROMECANICAS, 113);
        m.put(INDUCCION, 116);
        ID_FASEO = Collections.unmodifiableMap(m);
        Map<Integer, String> inv = new LinkedHashMap<>();
        m.forEach((k, v) -> inv.put(v, k));
        FASEO_POR_ID = Collections.unmodifiableMap(inv);

        Map<String, String> c = new LinkedHashMap<>();
        c.put(CONCRETO, "#9db0c6");
        c.put(ACERO, "#5aa9ff");
        c.put(ENCOFRADO, "#e8b04a");
        COLOR_FASEO = Collections.unmodifiableMap(c);

        Map<String, String> ct = new LinkedHashMap<>();
        ct.put(CONCRETO, "#475569");
        ct.put(ACERO, "#1d5fb0");
        ct.put(ENCOFRADO, "#a86a0c");
        ct.put(FISURAS, "#7c3aed");
        ct.put(OBRAS_PROVISIONALES, "#0f766e");
        ct.put(MISCELANEOS, "#6b7280");
        ct.put(INSTRUMENTACION, "#0369a1");
        ct.put(ELECTROMECANICAS, "#b91c1c");
        ct.put(MOV_TIERRAS, "#92400e");
        ct.put(INDUCCION, "#dc2626");
        ct.put(OPERADORES, "#15803d");
        ct.put(PIPING, "#0284c7");
        ct.put(GEOSINTETICOS, "#0d9488");
        COLOR_FASEO_TABLA = Collections.unmodifiableMap(ct);
    }

    private Catalogo() {
    }

    /** MAPEO_ID_FASEO.get(f, porDefecto) */
    public static int idDe(String faseo, int porDefecto) {
        Integer id = faseo == null ? null : ID_FASEO.get(faseo);
        return id == null ? porDefecto : id;
    }

    /** ID_A_FASEO.get(id, f"Faseo {id}") */
    public static String nombreDe(int id) {
        return FASEO_POR_ID.getOrDefault(id, "Faseo " + id);
    }

    public static boolean esFaseoConocido(String faseo) {
        return faseo != null && ID_FASEO.containsKey(faseo);
    }
}
