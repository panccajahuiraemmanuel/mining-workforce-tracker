package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.ValorEtiquetado;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.util.List;

/** Área con degradado para una serie en el tiempo (HH por corte); resalta el último punto. */
public class GraficoArea extends Lamina {

    private final Color color;
    private List<ValorEtiquetado> puntos = List.of();
    private String sufijo = "";

    public GraficoArea(String titulo, String subtitulo, Color color, Tono tono) {
        super(titulo, subtitulo, tono);
        this.color = color;
    }

    public void mostrar(List<ValorEtiquetado> puntos, String sufijo) {
        this.puntos = puntos == null ? List.of() : puntos;
        this.sufijo = sufijo == null ? "" : sufijo;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return puntos.size() > 1;
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        double max = Pincel.techo(puntos.stream().mapToDouble(ValorEtiquetado::valor).max().orElse(1) * 1.1);
        int izq = 44;
        Rectangle r = new Rectangle(a.x + izq, a.y + 10, a.width - izq - 10, a.height - 34);
        for (int i = 0; i <= 4; i++) {
            double y = r.y + r.height - r.height * i / 4.0;
            g.setColor(tono().rejilla());
            g.setStroke(new BasicStroke(1f));
            g.drawLine(r.x, (int) y, r.x + r.width, (int) y);
            Pincel.texto(g, Pincel.corto(max * i / 4), r.x - 8, y + 4, Pincel.Alinear.DERECHA, tono().suave(), Font.PLAIN, 10);
        }
        int n = puntos.size();
        Path2D linea = new Path2D.Double();
        Path2D area = new Path2D.Double();
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = r.x + r.width * i / (double) (n - 1);
            ys[i] = r.y + r.height - r.height * puntos.get(i).valor() / max;
            if (i == 0) {
                linea.moveTo(xs[i], ys[i]);
                area.moveTo(xs[i], r.y + r.height);
            }
            linea.lineTo(xs[i], ys[i]);
            area.lineTo(xs[i], ys[i]);
        }
        area.lineTo(xs[n - 1], r.y + r.height);
        area.closePath();
        g.setPaint(new GradientPaint(0, r.y, Pincel.alfa(color, 110), 0, r.y + r.height, Pincel.alfa(color, 5)));
        g.fill(area);
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);
        g.draw(linea);
        int paso = Math.max(1, n / 10);
        for (int i = 0; i < n; i++) {
            boolean ultimo = i == n - 1;
            g.setColor(ultimo ? color : tono().fondo());
            g.fillOval((int) xs[i] - 4, (int) ys[i] - 4, 8, 8);
            g.setColor(color);
            g.setStroke(new BasicStroke(2f));
            g.drawOval((int) xs[i] - 4, (int) ys[i] - 4, 8, 8);
            if (i % paso == 0 || ultimo) {
                Pincel.texto(g, puntos.get(i).etiqueta(), xs[i], r.y + r.height + 18, Pincel.Alinear.CENTRO,
                        ultimo ? tono().texto() : tono().suave(), ultimo ? Font.BOLD : Font.PLAIN, 10);
            }
        }
        String ult = Pincel.corto(puntos.get(n - 1).valor()) + sufijo;
        double xl = Math.min(xs[n - 1], r.x + r.width - 30);
        Pincel.pildora(g, ult, xl - 40, ys[n - 1] - 20, color, Color.WHITE, 10.5f);
    }
}
