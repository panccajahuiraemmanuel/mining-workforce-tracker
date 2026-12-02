package tareofaseo.ui;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.ui.dashboard.SelectorVistas;
import tareofaseo.ui.dashboard.VistaCentroControl;
import tareofaseo.ui.dashboard.VistaDashboard;
import tareofaseo.ui.dashboard.VistaFrentesApu;
import tareofaseo.ui.dashboard.VistaPersonal;
import tareofaseo.ui.dashboard.VistaReporte;
import tareofaseo.ui.dashboard.VistaResumen;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Pestaña «Dashboard»: contenedor de las cinco vistas (Resumen, Centro de control, Frentes vs APU,
 * Personal 360° y Reporte). Calcula una sola vez los {@link DatosDashboard} de la sesión y se los pasa
 * a todas; cada vista sabe dibujarse (polimorfismo sobre {@link VistaDashboard}).
 */
public class PanelDashboard extends PanelSeccion {

    private final List<VistaDashboard> vistas = List.of(
            new VistaResumen(), new VistaCentroControl(), new VistaFrentesApu(), new VistaPersonal(), new VistaReporte());
    private final CardLayout tarjetas = new CardLayout();
    private final JPanel contenedor = new JPanel(tarjetas);
    private final SelectorVistas selector = new SelectorVistas(vistas.stream().map(VistaDashboard::nombre).toList());
    private DatosDashboard datos = DatosDashboard.vacio();

    public PanelDashboard(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        for (VistaDashboard vista : vistas) {
            JScrollPane s = new JScrollPane(vista);
            s.setBorder(null);
            s.getVerticalScrollBar().setUnitIncrement(18);
            s.getHorizontalScrollBar().setUnitIncrement(18);
            vista.setMinimumSize(new Dimension(1100, 700));
            contenedor.add(s, vista.nombre());
        }
        selector.alCambiar(i -> tarjetas.show(contenedor, vistas.get(i).nombre()));
        JButton png = new JButton("Guardar vista como PNG");
        png.addActionListener(e -> guardarPng());
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        barra.setBorder(BorderFactory.createEmptyBorder(0, 6, 6, 6));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        izq.setOpaque(false);
        izq.add(selector);
        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        der.setOpaque(false);
        der.add(png);
        barra.add(izq, BorderLayout.CENTER);
        barra.add(der, BorderLayout.EAST);
        add(barra, BorderLayout.NORTH);
        add(contenedor, BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "Dashboard";
    }

    @Override
    public void refrescar() {
        datos = sesion.datosDashboard();
        for (VistaDashboard v : vistas) {
            v.mostrar(datos);
        }
    }

    /** Muestra una vista por su posición (0 = Resumen … 4 = Reporte). */
    public void mostrarVista(int i) {
        selector.seleccionar(i);
    }

    public List<VistaDashboard> getVistas() {
        return vistas;
    }

    private void guardarPng() {
        VistaDashboard v = vistas.get(selector.getSeleccion());
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Imagen PNG", "png"));
        fc.setSelectedFile(new File("Dashboard_" + v.nombre().replaceAll("[^A-Za-z0-9]+", "_") + "_" + datos.getCorteTexto().replace("/", "-") + ".png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".png")) {
            f = new File(f.getParentFile(), f.getName() + ".png");
        }
        File destino = f;
        enSegundoPlano("Dibujando la vista…", () -> {
            ImageIO.write(javax.swing.SwingUtilities.isEventDispatchThread() ? v.aImagen() : capturar(v), "png", destino);
            return destino;
        }, r -> aviso("Vista guardada en " + r));
    }

    private static java.awt.image.BufferedImage capturar(VistaDashboard v) throws Exception {
        java.awt.image.BufferedImage[] im = new java.awt.image.BufferedImage[1];
        javax.swing.SwingUtilities.invokeAndWait(() -> im[0] = v.aImagen());
        return im[0];
    }
}
