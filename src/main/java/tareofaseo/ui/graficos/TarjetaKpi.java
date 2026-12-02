package tareofaseo.ui.graficos;

import tareofaseo.ui.Tema;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;

/** Tarjeta de número grande (como en la presentación): valor, etiqueta y una nota opcional. */
public class TarjetaKpi extends JPanel {

    private String etiqueta;
    private final boolean destacada;
    private String valor = "—";
    private String nota = "";

    /** @param destacada fondo índigo con texto blanco (la primera tarjeta, como en la PPT). */
    public TarjetaKpi(String etiqueta, boolean destacada) {
        this.etiqueta = etiqueta;
        this.destacada = destacada;
        setOpaque(false);
        setPreferredSize(new Dimension(200, 104));
        setMinimumSize(new Dimension(140, 96));
    }

    public void setEtiqueta(String etiqueta) {
        this.etiqueta = etiqueta;
        repaint();
    }

    public void mostrar(String valor, String nota) {
        this.valor = valor;
        this.nota = nota == null ? "" : nota;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        RoundRectangle2D r = new RoundRectangle2D.Double(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
        g.setColor(destacada ? Grafico.INDIGO : Grafico.INDIGO_SUAVE);
        g.fill(r);
        Color principal = destacada ? Color.WHITE : Grafico.INDIGO;
        Color secundario = destacada ? new Color(0xC7D2FE) : new Color(0x475569);
        g.setFont(Tema.fuente(Font.BOLD, 30));
        g.setColor(principal);
        g.drawString(valor, 20, 46);
        g.setFont(Tema.fuente(Font.PLAIN, 12));
        g.setColor(secundario);
        g.drawString(Grafico.recortar(g, etiqueta, getWidth() - 36), 20, 70);
        if (!nota.isEmpty()) {
            g.setFont(Tema.fuente(Font.PLAIN, 10));
            g.drawString(Grafico.recortar(g, nota, getWidth() - 36), 20, 88);
        }
        g.dispose();
    }
}
