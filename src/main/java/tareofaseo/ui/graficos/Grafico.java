package tareofaseo.ui.graficos;

import tareofaseo.ui.Tema;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;

/**
 * Base de todos los gráficos del dashboard (Template Method): dibuja la tarjeta blanca, el título,
 * el subtítulo y el mensaje de "sin datos"; cada subclase solo implementa {@link #dibujarContenido}.
 */
public abstract class Grafico extends JPanel {

    /** Paleta de la presentación: índigo principal, índigo suave, rojo de acento y verde. */
    public static final Color INDIGO = new Color(0x4338CA);
    public static final Color INDIGO_CLARO = new Color(0x818CF8);
    public static final Color INDIGO_SUAVE = new Color(0xEEF2FF);
    public static final Color ROJO = new Color(0xE11D48);
    public static final Color VERDE = new Color(0x059669);
    protected static final Color REJILLA = new Color(0xE2E8F0);
    protected static final Color TEXTO = new Color(0x0F172A);
    protected static final Color TEXTO_SUAVE = new Color(0x64748B);

    private final String titulo;
    private String subtitulo;
    private String mensajeVacio = "Sin datos todavía";

    protected Grafico(String titulo, String subtitulo) {
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        setOpaque(false);
        setPreferredSize(new Dimension(380, 260));
        setMinimumSize(new Dimension(240, 200));
    }

    public void setSubtitulo(String subtitulo) {
        this.subtitulo = subtitulo;
        repaint();
    }

    /** Texto que se muestra cuando {@link #tieneDatos()} es falso. */
    public void setMensajeVacio(String mensaje) {
        this.mensajeVacio = mensaje;
        repaint();
    }

    /** ¿Hay algo que dibujar? */
    protected abstract boolean tieneDatos();

    /** Dibuja el gráfico dentro del área libre bajo el título. */
    protected abstract void dibujarContenido(Graphics2D g, Rectangle area);

    @Override
    protected final void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D tarjeta = new RoundRectangle2D.Double(1, 1, w - 3, h - 3, 16, 16);
        g.setColor(new Color(15, 23, 42, 10));
        g.fill(new RoundRectangle2D.Double(1, 3, w - 3, h - 3, 16, 16)); // sombra suave
        g.setColor(Color.WHITE);
        g.fill(tarjeta);
        g.setColor(REJILLA);
        g.setStroke(new BasicStroke(1f));
        g.draw(tarjeta);

        g.setFont(Tema.fuente(Font.BOLD, 14));
        g.setColor(TEXTO);
        g.drawString(titulo, 18, 28);
        int y = 34;
        if (subtitulo != null && !subtitulo.isEmpty()) {
            g.setFont(Tema.fuente(Font.PLAIN, 11));
            g.setColor(TEXTO_SUAVE);
            g.drawString(recortar(g, subtitulo, w - 36), 18, 46);
            y = 52;
        }
        Rectangle area = new Rectangle(18, y + 10, w - 36, h - y - 26);
        if (tieneDatos()) {
            dibujarContenido(g, area);
        } else {
            g.setFont(Tema.fuente(Font.PLAIN, 12));
            g.setColor(TEXTO_SUAVE);
            FontMetrics fm = g.getFontMetrics();
            String m = recortar(g, mensajeVacio, area.width);
            g.drawString(m, area.x + (area.width - fm.stringWidth(m)) / 2, area.y + area.height / 2);
        }
        g.dispose();
    }

    // ------------------------------------------------------------------ utilidades para las subclases

    protected static String recortar(Graphics2D g, String s, int ancho) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) <= ancho) {
            return s;
        }
        String t = s;
        while (t.length() > 1 && fm.stringWidth(t + "…") > ancho) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "…";
    }

    protected static void texto(Graphics2D g, String s, double x, double y, int alineacion, Color c, int estilo, float tam) {
        g.setFont(Tema.fuente(estilo, tam));
        FontMetrics fm = g.getFontMetrics();
        double px = alineacion == 0 ? x : alineacion > 0 ? x - fm.stringWidth(s) : x - fm.stringWidth(s) / 2.0;
        g.setColor(c);
        g.drawString(s, (float) px, (float) (y + fm.getAscent() / 2.0 - 2));
    }

    /** Formato corto para ejes y etiquetas: 1,234 · 12.5k · 0.94. */
    protected static String corto(double v) {
        if (Math.abs(v) >= 10000) {
            return String.format("%.1fk", v / 1000);
        }
        if (v == Math.rint(v)) {
            return String.format("%,d", (long) v);
        }
        return String.format("%.1f", v);
    }

    /** Valor "redondo" para el máximo de un eje. */
    protected static double techo(double max) {
        if (max <= 0) {
            return 1;
        }
        double p = Math.pow(10, Math.floor(Math.log10(max)));
        for (double m : new double[]{1, 2, 2.5, 5, 10}) {
            if (m * p >= max) {
                return m * p;
            }
        }
        return 10 * p;
    }
}
