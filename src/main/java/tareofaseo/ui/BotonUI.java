package tareofaseo.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;

/** Botón plano con esquinas redondeadas: azul para acciones principales y blanco con borde para el resto. */
public class BotonUI extends BasicButtonUI {

    public static ComponentUI createUI(JComponent c) {
        return new BotonUI();
    }

    @Override
    public void installDefaults(AbstractButton b) {
        super.installDefaults(b);
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setRolloverEnabled(true);
        b.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        b.setFont(Tema.fuente(Font.BOLD, 13));
        b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
    }

    private static boolean esPrimario(AbstractButton b) {
        return Boolean.TRUE.equals(b.getClientProperty(Tema.PRIMARIO_KEY));
    }

    @Override
    public void paint(Graphics g, JComponent c) {
        AbstractButton b = (AbstractButton) c;
        ButtonModel m = b.getModel();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        boolean prim = esPrimario(b);
        Color fondo;
        Color texto;
        Color borde = null;
        if (!b.isEnabled()) {
            fondo = new Color(0xE2E8F0);
            texto = new Color(0x94A3B8);
        } else if (prim) {
            fondo = m.isPressed() ? Tema.PRIMARIO_OSCURO.darker() : m.isRollover() ? Tema.PRIMARIO_OSCURO : Tema.PRIMARIO;
            texto = Color.WHITE;
        } else {
            fondo = m.isPressed() ? new Color(0xE2E8F0) : m.isRollover() ? new Color(0xF1F5F9) : Color.WHITE;
            texto = Tema.TEXTO;
            borde = new Color(0xCBD5E1);
        }
        g2.setColor(fondo);
        g2.fillRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, 10, 10);
        if (borde != null) {
            g2.setColor(borde);
            g2.drawRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, 10, 10);
        }
        g2.setColor(texto);
        g2.setFont(b.getFont());
        FontMetrics fm = g2.getFontMetrics();
        String t = b.getText() == null ? "" : b.getText();
        int tw = fm.stringWidth(t);
        int disp = c.getWidth() - 24;
        if (tw > disp && disp > 20) {
            while (t.length() > 1 && fm.stringWidth(t + "…") > disp) {
                t = t.substring(0, t.length() - 1);
            }
            t = t + "…";
            tw = fm.stringWidth(t);
        }
        Rectangle r = new Rectangle(0, 0, c.getWidth(), c.getHeight());
        g2.drawString(t, (r.width - tw) / 2, (r.height - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        AbstractButton b = (AbstractButton) c;
        FontMetrics fm = c.getFontMetrics(b.getFont());
        int w = fm.stringWidth(b.getText() == null ? "" : b.getText()) + 34;
        return new Dimension(w, Math.max(32, fm.getHeight() + 14));
    }
}
