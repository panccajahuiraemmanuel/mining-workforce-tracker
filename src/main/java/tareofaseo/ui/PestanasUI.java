package tareofaseo.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/** Pestañas planas: texto gris, la pestaña activa en azul con una línea inferior de acento. */
public class PestanasUI extends BasicTabbedPaneUI {

    public static ComponentUI createUI(JComponent c) {
        return new PestanasUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        tabPane.setFont(Tema.fuente(Font.BOLD, 13));
        tabPane.setBackground(Tema.SUPERFICIE);
        tabInsets = new Insets(10, 14, 10, 14);
        selectedTabPadInsets = new Insets(0, 0, 0, 0);
        tabAreaInsets = new Insets(0, 8, 0, 8);
        contentBorderInsets = new Insets(1, 0, 0, 0);
    }

    @Override
    protected void paintTabArea(Graphics g, int tabPlacement, int selectedIndex) {
        Rectangle b = tabPane.getBounds();
        int alto = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
        g.setColor(Tema.SUPERFICIE);
        g.fillRect(0, 0, b.width, alto);
        super.paintTabArea(g, tabPlacement, selectedIndex);
    }

    @Override
    protected void paintTabBackground(Graphics g, int placement, int index, int x, int y, int w, int h, boolean sel) {
        g.setColor(sel ? new Color(0xEFF6FF) : Tema.SUPERFICIE);
        g.fillRect(x, y, w, h);
    }

    @Override
    protected void paintTabBorder(Graphics g, int placement, int index, int x, int y, int w, int h, boolean sel) {
        if (sel) {
            g.setColor(Tema.PRIMARIO);
            g.fillRect(x + 4, y + h - 3, w - 8, 3);
        }
    }

    @Override
    protected void paintText(Graphics g, int placement, Font font, FontMetrics metrics, int index, String title, Rectangle textRect,
                             boolean sel) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(font);
        g2.setColor(sel ? Tema.PRIMARIO : Tema.TEXTO_SUAVE);
        g2.drawString(title, textRect.x, textRect.y + metrics.getAscent());
    }

    @Override
    protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rects, int index, Rectangle iconRect, Rectangle textRect,
                                       boolean sel) {
        // sin rectángulo de foco
    }

    @Override
    protected void paintContentBorder(Graphics g, int placement, int selectedIndex) {
        int alto = calculateTabAreaHeight(placement, runCount, maxTabHeight);
        g.setColor(Tema.BORDE);
        g.fillRect(0, alto, tabPane.getWidth(), 1);
    }
}
