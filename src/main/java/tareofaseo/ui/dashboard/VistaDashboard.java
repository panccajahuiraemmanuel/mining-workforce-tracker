package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.ui.Tema;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Base de las vistas del dashboard (Template Method). Aporta el encabezado con el corte, la grilla
 * donde cada vista acomoda sus tarjetas y la exportación a imagen; cada subclase solo decide qué
 * tarjetas tiene ({@link #actualizar}) y cómo se llama.
 */
public abstract class VistaDashboard extends JPanel {

    protected final Lamina.Tono tono;
    protected final JPanel cuerpo = new JPanel(new GridBagLayout());
    private final JLabel lblTitulo = new JLabel();
    private final JLabel lblDetalle = new JLabel();
    private final JLabel lblCorte = new JLabel();

    protected VistaDashboard(String titulo, String detalle, Lamina.Tono tono) {
        super(new BorderLayout(0, 14));
        this.tono = tono;
        setBackground(tono.lienzo());
        setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));
        lblTitulo.setText(titulo);
        lblTitulo.setFont(Tema.fuente(Font.BOLD, 22));
        lblTitulo.setForeground(tono == Lamina.Tono.OSCURO ? Color.WHITE : tono.texto());
        lblDetalle.setText(detalle);
        lblDetalle.setFont(Tema.fuente(Font.PLAIN, 13));
        lblDetalle.setForeground(tono.suave());
        lblCorte.setFont(Tema.fuente(Font.BOLD, 12));
        lblCorte.setForeground(tono == Lamina.Tono.OSCURO ? new Color(0xC7D2FE) : new Color(0x4338CA));
        lblCorte.setOpaque(true);
        lblCorte.setBackground(tono == Lamina.Tono.OSCURO ? new Color(0x1E1B4B) : new Color(0xEEF2FF));
        lblCorte.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));
        textos.add(lblTitulo);
        textos.add(lblDetalle);
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.add(textos, BorderLayout.CENTER);
        JPanel derecha = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 6));
        derecha.setOpaque(false);
        derecha.add(lblCorte);
        cabecera.add(derecha, BorderLayout.EAST);
        cuerpo.setOpaque(false);
        add(cabecera, BorderLayout.NORTH);
        add(cuerpo, BorderLayout.CENTER);
    }

    /** Nombre corto para el selector de vistas y para el Excel (p. ej. «Centro de control»). */
    public abstract String nombre();

    /** Pinta las tarjetas con los datos (cada vista decide cuáles). */
    protected abstract void actualizar(DatosDashboard d);

    /** Plantilla: actualiza el encabezado con el corte y delega el contenido en la subclase. */
    public final void mostrar(DatosDashboard d) {
        lblCorte.setText(d.isConDatos() ? "Corte " + d.getCorteTexto() + "  ·  " + d.getPeriodoTexto() : "Sin base de datos");
        actualizar(d);
        revalidate();
        repaint();
    }

    /** Agrega una tarjeta a la grilla de la vista. */
    protected void agregar(JComponent c, int x, int y, int ancho, double pesoX, double pesoY) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = x;
        g.gridy = y;
        g.gridwidth = ancho;
        g.weightx = pesoX;
        g.weighty = pesoY;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new Insets(7, 7, 7, 7);
        cuerpo.add(c, g);
    }

    /** Tamaño lógico con que se dibuja la vista al exportarla. */
    protected Dimension tamanioExportacion() {
        return new Dimension(1560, 960);
    }

    /** Dibuja la vista completa fuera de pantalla (para el Excel o un PNG). */
    public BufferedImage aImagen() {
        Dimension anterior = getSize();
        Dimension t = tamanioExportacion();
        setSize(t);
        acomodar(this);
        int escala = 2;
        BufferedImage im = new BufferedImage(t.width * escala, t.height * escala, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        Pincel.suavizar(g);
        g.scale(escala, escala);
        g.setColor(getBackground());
        g.fillRect(0, 0, t.width, t.height);
        printAll(g);
        g.dispose();
        if (anterior.width > 0 && anterior.height > 0) {
            setSize(anterior);
            acomodar(this);
        }
        return im;
    }

    private static void acomodar(Component c) {
        if (c instanceof Container k) {
            k.doLayout();
            for (Component h : k.getComponents()) {
                acomodar(h);
            }
        }
    }
}
