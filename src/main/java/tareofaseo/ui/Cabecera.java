package tareofaseo.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Barra superior oscura con el logotipo, el nombre del sistema y las acciones de carga a la derecha. */
public class Cabecera extends JPanel {

    public Cabecera(String titulo, String subtitulo, JComponent... acciones) {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        JLabel logo = new JLabel(Tema.INICIALES) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(0x3B82F6), getWidth(), getHeight(), new Color(0x06B6D4)));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        logo.setHorizontalAlignment(JLabel.CENTER);
        logo.setForeground(Color.WHITE);
        logo.setFont(Tema.fuente(Font.BOLD, Tema.INICIALES.length() > 1 ? 17 : 22));
        logo.setPreferredSize(new java.awt.Dimension(42, 42));
        JLabel textos = new JLabel("<html><div style='font-size:17px;font-weight:bold;color:white'>" + titulo + "</div>"
                + "<div style='color:#94a3b8'>" + subtitulo + "</div></html>");
        textos.setFont(Tema.fuente(Font.PLAIN, 13));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        izq.setOpaque(false);
        izq.add(logo);
        izq.add(textos);
        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        der.setOpaque(false);
        for (JComponent a : acciones) {
            der.add(a);
        }
        add(izq, BorderLayout.WEST);
        add(der, BorderLayout.EAST);
    }

    /** Etiqueta clara para mostrar el archivo cargado sobre el fondo oscuro. */
    public static JLabel chip(JLabel l) {
        l.setForeground(new Color(0xCBD5E1));
        l.setFont(Tema.fuente(Font.PLAIN, 12));
        return l;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setPaint(new GradientPaint(0, 0, Tema.NAVY, getWidth(), 0, new Color(0x1E3A8A)));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }
}
