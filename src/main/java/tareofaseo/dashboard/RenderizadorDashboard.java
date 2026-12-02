package tareofaseo.dashboard;

import java.util.Map;

/**
 * Convierte el dashboard en imágenes PNG (una por vista) para pegarlas en el Excel.
 *
 * <p>Inversión de dependencias: la sesión y el exportador solo conocen esta interfaz; la interfaz
 * gráfica registra su implementación (que dibuja las vistas fuera de pantalla). Sin interfaz gráfica
 * (modo consola) no hay renderizador y el Excel lleva solo las hojas nativas.</p>
 */
@FunctionalInterface
public interface RenderizadorDashboard {

    /** Imágenes PNG en orden, con el título de cada vista como clave. */
    Map<String, byte[]> renderizar(DatosDashboard datos);
}
