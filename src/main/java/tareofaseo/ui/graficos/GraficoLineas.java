package tareofaseo.ui.graficos;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/** Gráfico de líneas con área sombreada para la primera serie (p. ej. la curva de aprendizaje). */
public class GraficoLineas extends Grafico {

    private List<String> etiquetasX = List.of();
    private List<Serie> series = List.of();
    private double maximoFijo = Double.NaN;
    private String sufijo = "";

    public GraficoLineas(String titulo, String subtitulo) {
        super(titulo, subtitulo);
    }

    /** @param maximoFijo máximo del eje Y (NaN = automático) · @param sufijo texto tras los valores (p. ej. "%"). */
    public void mostrar(List<String> etiquetasX, List<Serie> series, double maximoFijo, String sufijo) {
        this.etiquetasX = List.copyOf(etiquetasX);
        this.series = List.copyOf(series);
        this.maximoFijo = maximoFijo;
        this.sufijo = sufijo == null ? "" : sufijo;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !series.isEmpty() && series.get(0).valores().size() > 1;
    }

    @Override
    protected void dibujarContenido(Graphics2D g, Rectangle a) {
        double max = Double.isNaN(maximoFijo) ? techo(series.stream().mapToDouble(Serie::maximo).max().orElse(1)) : maximoFijo;
        int izq = 40;
        int abajo = 34;
        Rectangle p = new Rectangle(a.x + izq, a.y, a.width - izq - 6, a.height - abajo);
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= 4; i++) {
            double v = max * i / 4;
            int y = p.y + p.height - (int) (p.height * i / 4.0);
            g.setColor(REJILLA);
            g.drawLine(p.x, y, p.x + p.width, y);
            texto(g, corto(v) + sufijo, p.x - 6, y, 1, TEXTO_SUAVE, Font.PLAIN, 10);
        }
        int n = series.get(0).valores().size();
        int paso = Math.max(1, (int) Math.ceil(n / 10.0));
        for (int i = 0; i < n; i += paso) {
            texto(g, i < etiquetasX.size() ? etiquetasX.get(i) : String.valueOf(i + 1), x(p, i, n), p.y + p.height + 10, -1,
                    TEXTO_SUAVE, Font.PLAIN, 10);
        }
        for (int s = series.size() - 1; s >= 0; s--) {
            Serie se = series.get(s);
            Path2D linea = new Path2D.Double();
            List<double[]> pts = new ArrayList<>();
            for (int i = 0; i < se.valores().size(); i++) {
                double px = x(p, i, n);
                double py = p.y + p.height - p.height * Math.min(1, se.valores().get(i) / max);
                pts.add(new double[]{px, py});
                if (i == 0) {
                    linea.moveTo(px, py);
                } else {
                    linea.lineTo(px, py);
                }
            }
            if (s == 0) {
                Path2D area = new Path2D.Double(linea);
                area.lineTo(pts.get(pts.size() - 1)[0], p.y + p.height);
                area.lineTo(pts.get(0)[0], p.y + p.height);
                area.closePath();
                Color c = se.color();
                g.setPaint(new GradientPaint(0, p.y, new Color(c.getRed(), c.getGreen(), c.getBlue(), 70), 0, p.y + p.height,
                        new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)));
                g.fill(area);
            }
            g.setColor(se.color());
            g.setStroke(new BasicStroke(s == 0 ? 2.6f : 1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(linea);
            double[] ult = pts.get(pts.size() - 1);
            g.fill(new Ellipse2D.Double(ult[0] - 4, ult[1] - 4, 8, 8));
        }
        // leyenda
        double lx = p.x + 4;
        for (Serie se : series) {
            g.setColor(se.color());
            g.fillRoundRect((int) lx, a.y + a.height - 8, 10, 10, 4, 4);
            texto(g, se.nombre(), lx + 14, a.y + a.height - 3, 0, TEXTO_SUAVE, Font.PLAIN, 11);
            lx += 26 + g.getFontMetrics().stringWidth(se.nombre());
        }
    }

    private static double x(Rectangle p, int i, int n) {
        return p.x + (n <= 1 ? 0 : p.width * (double) i / (n - 1));
    }
}
