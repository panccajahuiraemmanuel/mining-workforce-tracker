package tareofaseo.ui.dashboard;

import tareofaseo.ui.Tema;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JComponent;

/** Control segmentado (tipo «pastillas») para cambiar de vista dentro del dashboard. */
public class SelectorVistas extends JComponent {

    private static final int ALTO = 38;
    private static final int RELLENO = 18;
    private final List<String> opciones;
    private final List<IntConsumer> oyentes = new ArrayList<>();
    private int seleccion;
    private int encima = -1;

    public SelectorVistas(List<String> opciones) {
        this.opciones = List.copyOf(opciones);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(Tema.fuente(Font.BOLD, 12.5f));
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = indiceEn(e.getX());
                if (i >= 0) {
                    seleccionar(i);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                encima = indiceEn(e.getX());
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                encima = -1;
                repaint();
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    public void alCambiar(IntConsumer oyente) {
        oyentes.add(oyente);
    }

    public int getSeleccion() {
        return seleccion;
    }

    public void seleccionar(int i) {
        if (i < 0 || i >= opciones.size()) {
            return;
        }
        seleccion = i;
        repaint();
        oyentes.forEach(o -> o.accept(i));
    }

    private int ancho(int i) {
        FontMetrics fm = getFontMetrics(getFont());
        return fm.stringWidth(opciones.get(i)) + 2 * RELLENO;
    }

    private int indiceEn(int x) {
        int acc = 4;
        for (int i = 0; i < opciones.size(); i++) {
            int w = ancho(i);
            if (x >= acc && x < acc + w) {
                return i;
            }
            acc += w + 2;
        }
        return -1;
    }

    @Override
    public Dimension getPreferredSize() {
        int w = 8;
        for (int i = 0; i < opciones.size(); i++) {
            w += ancho(i) + 2;
        }
        return new Dimension(w, ALTO + 8);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Pincel.suavizar(g);
        Dimension p = getPreferredSize();
        Pincel.caja(g, 0, 4, p.width - 2, ALTO, ALTO, new Color(0xE2E8F0), null);
        int x = 4;
        for (int i = 0; i < opciones.size(); i++) {
            int w = ancho(i);
            boolean sel = i == seleccion;
            if (sel) {
                Pincel.caja(g, x, 8, w, ALTO - 8, ALTO - 8, new Color(0x4338CA), null);
            } else if (i == encima) {
                Pincel.caja(g, x, 8, w, ALTO - 8, ALTO - 8, new Color(0xF8FAFC), null);
            }
            Pincel.texto(g, opciones.get(i), x + w / 2.0, 4 + ALTO / 2.0 + 5, Pincel.Alinear.CENTRO,
                    sel ? Color.WHITE : new Color(0x334155), Font.BOLD, 12.5f);
            x += w + 2;
        }
        g.dispose();
    }
}
