package tareofaseo.ui;

import tareofaseo.sesion.SesionTrabajo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;

/**
 * Base de las 12 pestañas (Template Method): cada pestaña sabe su título y cómo redibujarse con el
 * estado de la sesión; esta clase aporta las utilidades comunes (tareas en segundo plano, secciones,
 * controles numéricos y mensajes).
 */
public abstract class PanelSeccion extends JPanel {

    protected final SesionTrabajo sesion;
    protected final VentanaPrincipal ventana;

    protected PanelSeccion(SesionTrabajo sesion, VentanaPrincipal ventana) {
        super(new BorderLayout(6, 6));
        this.sesion = sesion;
        this.ventana = ventana;
        setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
    }

    /** Título de la pestaña. */
    public abstract String titulo();

    /** Vuelve a pintar la pestaña con el estado actual de la sesión. */
    public abstract void refrescar();

    /** Ejecuta una tarea larga sin congelar la ventana y luego actualiza la interfaz. */
    protected <T> void enSegundoPlano(String mensaje, Callable<T> tarea, Consumer<T> alTerminar) {
        ventana.ocupado(mensaje);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return tarea.call();
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                ventana.libre();
                try {
                    T r = get();
                    if (alTerminar != null) {
                        alTerminar.accept(r);
                    }
                } catch (Exception e) {
                    Throwable c = e.getCause() != null ? e.getCause() : e;
                    c.printStackTrace();
                    error("No se pudo completar: " + c.getMessage());
                }
            }
        }.execute();
    }

    protected void error(String txt) {
        JOptionPane.showMessageDialog(this, txt, Tema.NOMBRE_CORTO, JOptionPane.ERROR_MESSAGE);
    }

    protected void aviso(String txt) {
        JOptionPane.showMessageDialog(this, txt, Tema.NOMBRE_CORTO, JOptionPane.INFORMATION_MESSAGE);
    }

    protected static JLabel seccion(String titulo, String subtitulo) {
        JLabel l = new JLabel("<html><div style='font-size:15px;font-weight:bold;color:" + Tema.hex(Tema.TEXTO) + "'>" + titulo + "</div>"
                + (subtitulo == null ? "" : "<div style='color:" + Tema.hex(Tema.TEXTO_SUAVE) + ";margin-top:2px'>" + subtitulo + "</div>") + "</html>");
        l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, Tema.PRIMARIO),
                BorderFactory.createEmptyBorder(4, 10, 6, 0)));
        return l;
    }

    protected static JLabel nota(String txt) {
        JLabel l = new JLabel("<html>" + txt + "</html>");
        l.setForeground(Tema.TEXTO_SUAVE);
        l.setFont(l.getFont().deriveFont(Font.PLAIN, 11f));
        return l;
    }

    protected static JPanel fila(Component... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        for (Component c : cs) {
            p.add(c);
        }
        return p;
    }

    /** Columna vertical de bloques, ya dentro de un scroll. */
    protected static JScrollPane columna(JComponent... bloques) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        for (JComponent b : bloques) {
            b.setAlignmentX(LEFT_ALIGNMENT);
            p.add(b);
        }
        JScrollPane s = new JScrollPane(p);
        s.getVerticalScrollBar().setUnitIncrement(16);
        return s;
    }

    /** Bloque con título y una tabla de alto fijo. */
    protected static JPanel bloqueTabla(String titulo, TablaDatos t, int alto) {
        JPanel p = new JPanel(new BorderLayout());
        JLabel tl = new JLabel("<html><b style='color:" + Tema.hex(Tema.TEXTO) + "'>" + titulo + "</b></html>");
        tl.setBorder(BorderFactory.createEmptyBorder(10, 0, 4, 0));
        p.add(tl, BorderLayout.NORTH);
        JScrollPane s = t.conScroll();
        s.setPreferredSize(new java.awt.Dimension(900, alto));
        p.add(s, BorderLayout.CENTER);
        p.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, alto + 30));
        return p;
    }

    protected static JSpinner numero(double valor, double min, double max, double paso) {
        return new JSpinner(new SpinnerNumberModel(valor, min, max, paso));
    }

    protected static double valor(JSpinner s) {
        return ((Number) s.getValue()).doubleValue();
    }

    protected static JPanel etiquetado(String etiqueta, JComponent c) {
        JPanel p = new JPanel(new BorderLayout(4, 0));
        p.add(new JLabel(etiqueta), BorderLayout.WEST);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    /** Mensaje para pestañas que necesitan archivos cargados. */
    protected void mostrarEspera(String txt) {
        removeAll();
        add(seccion(titulo(), txt), BorderLayout.NORTH);
        revalidate();
        repaint();
    }
}
