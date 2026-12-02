package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.ListCellRenderer;

/** Fila de la lista de personal: avatar con iniciales, nombre, puesto y código de su faseo habitual. */
public class CeldaTrabajador extends JComponent implements ListCellRenderer<HistorialTrabajador> {

    private HistorialTrabajador t;
    private boolean seleccionada;

    public CeldaTrabajador() {
        setPreferredSize(new Dimension(280, 54));
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends HistorialTrabajador> lista, HistorialTrabajador valor, int indice,
                                                  boolean sel, boolean foco) {
        this.t = valor;
        this.seleccionada = sel;
        return this;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (t == null) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        Pincel.suavizar(g);
        int w = getWidth();
        int h = getHeight();
        if (seleccionada) {
            Pincel.caja(g, 4, 2, w - 8, h - 4, 12, new Color(0xEEF2FF), new Color(0xC7D2FE));
        }
        Color c = Pincel.color(PaletaFaseos.color(t.getFaseoPrincipal()));
        g.setColor(c);
        g.fillOval(12, h / 2 - 17, 34, 34);
        Pincel.texto(g, t.iniciales(), 29, h / 2.0 + 5, Pincel.Alinear.CENTRO, Color.WHITE, Font.BOLD, 12);
        Pincel.textoRecortado(g, t.getNombre(), 56, h / 2.0 - 3, w - 120, Pincel.Alinear.IZQUIERDA, new Color(0x0F172A), Font.BOLD, 12);
        Pincel.textoRecortado(g, t.getPuesto(), 56, h / 2.0 + 13, w - 120, Pincel.Alinear.IZQUIERDA, new Color(0x64748B), Font.PLAIN, 10.5f);
        g.setFont(tareofaseo.ui.Tema.fuente(Font.BOLD, 9.5f));
        String cod = PaletaFaseos.codigo(t.getFaseoPrincipal());
        int wp = g.getFontMetrics().stringWidth(cod) + 14;
        Pincel.pildora(g, cod, w - wp - 14, h / 2.0, Pincel.alfa(c, 36), c, 9.5f);
        g.dispose();
    }
}
