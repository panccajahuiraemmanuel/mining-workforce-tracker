package tareofaseo.ui.dashboard;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import javax.swing.JComponent;

/**
 * Base de todas las tarjetas dibujadas del dashboard (Template Method): pinta el fondo, el borde, el
 * título y el mensaje de «sin datos» con el tono de la vista (claro u oscuro). Cada subclase solo
 * decide si tiene datos y dibuja su contenido en el área libre.
 */
public abstract class Lamina extends JComponent {

    /** Paleta de una vista: el centro de control es oscuro y el resto claro. */
    public enum Tono {
        CLARO(Color.WHITE, new Color(0xE2E8F0), new Color(0x0F172A), new Color(0x64748B), new Color(0xEEF2F7), new Color(0x4338CA)),
        OSCURO(new Color(0x111C33), new Color(0x22304D), new Color(0xE2E8F0), new Color(0x8B9BB8), new Color(0x1B2742), new Color(0x818CF8));

        private final Color fondo;
        private final Color borde;
        private final Color texto;
        private final Color suave;
        private final Color rejilla;
        private final Color acento;

        Tono(Color fondo, Color borde, Color texto, Color suave, Color rejilla, Color acento) {
            this.fondo = fondo;
            this.borde = borde;
            this.texto = texto;
            this.suave = suave;
            this.rejilla = rejilla;
            this.acento = acento;
        }

        public Color fondo() {
            return fondo;
        }

        public Color borde() {
            return borde;
        }

        public Color texto() {
            return texto;
        }

        public Color suave() {
            return suave;
        }

        public Color rejilla() {
            return rejilla;
        }

        public Color acento() {
            return acento;
        }

        /** Color de fondo de la vista que contiene las tarjetas. */
        public Color lienzo() {
            return this == OSCURO ? new Color(0x0B1220) : new Color(0xF1F5F9);
        }
    }

    private final String titulo;
    private String subtitulo;
    private final Tono tono;
    private String mensajeVacio = "Sin datos todavía";

    protected Lamina(String titulo, String subtitulo, Tono tono) {
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        this.tono = tono;
        setOpaque(false);
        setPreferredSize(new Dimension(360, 240));
        setMinimumSize(new Dimension(200, 120));
    }

    protected Tono tono() {
        return tono;
    }

    public void setSubtitulo(String s) {
        this.subtitulo = s;
        repaint();
    }

    public void setMensajeVacio(String m) {
        this.mensajeVacio = m;
        repaint();
    }

    /** ¿Hay algo que dibujar? */
    protected abstract boolean tieneDatos();

    /** Dibuja el contenido dentro de {@code area} (ya debajo del título). */
    protected abstract void dibujar(Graphics2D g, Rectangle area);

    @Override
    protected final void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Pincel.suavizar(g);
        int w = getWidth();
        int h = getHeight();
        if (tono == Tono.CLARO) {
            Pincel.caja(g, 1, 3, w - 3, h - 4, 18, new Color(15, 23, 42, 12), null); // sombra
        }
        g.setStroke(new BasicStroke(1f));
        Pincel.caja(g, 1, 1, w - 3, h - 4, 18, tono.fondo(), tono.borde());
        int y = 16;
        if (titulo != null && !titulo.isEmpty()) {
            Pincel.textoRecortado(g, titulo, 18, 30, w - 36, Pincel.Alinear.IZQUIERDA, tono.texto(), Font.BOLD, 14);
            y = 38;
            if (subtitulo != null && !subtitulo.isEmpty()) {
                Pincel.textoRecortado(g, subtitulo, 18, 48, w - 36, Pincel.Alinear.IZQUIERDA, tono.suave(), Font.PLAIN, 11);
                y = 56;
            }
        }
        Rectangle area = new Rectangle(18, y + 6, w - 36, h - y - 22);
        if (tieneDatos()) {
            dibujar(g, area);
        } else {
            Pincel.texto(g, mensajeVacio, area.getCenterX(), area.getCenterY(), Pincel.Alinear.CENTRO, tono.suave(), Font.PLAIN, 12);
        }
        g.dispose();
    }
}
