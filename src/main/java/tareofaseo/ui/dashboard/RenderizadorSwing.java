package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.RenderizadorDashboard;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/**
 * Implementación Swing de {@link RenderizadorDashboard}: crea las cuatro vistas fuera de pantalla,
 * les pasa los datos y las dibuja como PNG para la hoja «Dashboard_Visual» del Excel.
 */
public class RenderizadorSwing implements RenderizadorDashboard {

    private static final List<String> LETRAS = List.of("A", "B", "C", "D");
    private final List<Supplier<VistaDashboard>> fabricas = List.of(
            VistaCentroControl::new, VistaFrentesApu::new, VistaPersonal::new, VistaReporte::new);

    @Override
    public Map<String, byte[]> renderizar(DatosDashboard datos) {
        Map<String, byte[]> r = new LinkedHashMap<>();
        Runnable tarea = () -> {
            for (int i = 0; i < fabricas.size(); i++) {
                VistaDashboard v = fabricas.get(i).get();
                v.mostrar(datos);
                r.put(LETRAS.get(i) + " · " + v.nombre(), png(v));
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            tarea.run();
        } else {
            try {
                SwingUtilities.invokeAndWait(tarea); // Swing solo se dibuja desde su propio hilo
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (InvocationTargetException e) {
                throw new IllegalStateException("No se pudo dibujar el dashboard: " + e.getCause().getMessage(), e.getCause());
            }
        }
        return r;
    }

    private static byte[] png(VistaDashboard v) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(v.aImagen(), "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
