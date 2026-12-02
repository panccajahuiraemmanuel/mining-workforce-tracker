package tareofaseo.ui.dashboard;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.util.ArrayList;
import java.util.List;

/** Uno o más medidores semicirculares (fracciones 0–1), por ejemplo confianza media y acierto de la red. */
public class Medidor extends Lamina {

    /** Un indicador del medidor. */
    public record Indicador(String etiqueta, double fraccion, String nota, Color color) {
    }

    private final List<Indicador> indicadores = new ArrayList<>();

    public Medidor(String titulo, String subtitulo, Tono tono) {
        super(titulo, subtitulo, tono);
    }

    public void mostrar(List<Indicador> lista) {
        indicadores.clear();
        lista.stream().filter(i -> !Double.isNaN(i.fraccion())).forEach(indicadores::add);
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !indicadores.isEmpty();
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        int n = indicadores.size();
        double ancho = a.width / (double) n;
        for (int i = 0; i < n; i++) {
            Indicador ind = indicadores.get(i);
            double cx = a.x + ancho * i + ancho / 2;
            double radio = Math.min(ancho * 0.40, a.height * 0.55);
            double cy = a.y + a.height * 0.20 + radio;
            float grosor = (float) Math.max(10, radio * 0.20);
            g.setStroke(new BasicStroke(grosor, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(tono().rejilla());
            g.draw(new Arc2D.Double(cx - radio, cy - radio, radio * 2, radio * 2, 180, -180, Arc2D.OPEN));
            g.setColor(ind.color());
            g.draw(new Arc2D.Double(cx - radio, cy - radio, radio * 2, radio * 2, 180, -180 * Math.min(1, ind.fraccion()), Arc2D.OPEN));
            Pincel.texto(g, Pincel.pct(ind.fraccion(), 0), cx, cy - 6, Pincel.Alinear.CENTRO, tono().texto(), Font.BOLD, (float) Math.max(18, radio * 0.42));
            Pincel.texto(g, ind.etiqueta(), cx, cy + 22, Pincel.Alinear.CENTRO, tono().texto(), Font.BOLD, 12);
            Pincel.textoRecortado(g, ind.nota(), cx, cy + 40, ancho - 10, Pincel.Alinear.CENTRO, tono().suave(), Font.PLAIN, 10.5f);
        }
    }
}
