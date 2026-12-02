package tareofaseo.motor;

/**
 * Brecha (HH pendientes) de un faseo para una categoría. Devuelve null cuando el faseo no tiene meta,
 * para que no se castigue ni se premie (interfaz funcional: se puede pasar una lambda).
 */
@FunctionalInterface
public interface FuenteDeficit {

    Double deficit(String faseo, String categoria);

    /** Fuente neutra: ningún faseo tiene meta. */
    static FuenteDeficit sinMetas() {
        return (f, c) -> null;
    }
}
