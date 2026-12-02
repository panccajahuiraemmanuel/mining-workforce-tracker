package tareofaseo.reglas;

/**
 * Regla abstracta de una familia de oficio (patrón Cadena de Responsabilidad).
 * El clasificador recorre las familias en orden y usa la primera que aplica.
 */
public abstract class ReglaFamilia {

    /** ¿Este puesto/área/categoría pertenece a la familia? */
    public abstract boolean aplica(ContextoOficio ctx);

    /** Construye las reglas de la familia para ese contexto. */
    public abstract ReglaOficio construir(ContextoOficio ctx);

    /** Nombre descriptivo (para depuración e informes). */
    public abstract String nombre();
}
