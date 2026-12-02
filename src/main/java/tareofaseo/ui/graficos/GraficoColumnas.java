package tareofaseo.ui.graficos;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/** Columnas agrupadas por categoría (p. ej. HH por día: corte actual frente al anterior). */
public class GraficoColumnas extends Grafico {

    private List<String> categorias = List.of();
    private List<Serie> series = List.of();

    public GraficoColumnas(String titulo, String subtitulo) {
        super(titulo, subtitulo);
    }

    public void mostrar(List<String> categorias, List<Serie> series) {
        this.categorias = List.copyOf(categorias);
        this.series = List.copyOf(series);
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !categorias.isEmpty() && !series.isEmpty();
    }

    @Override
    protected void dibujarContenido(Graphics2D g, Rectangle a) {
        double max = techo(series.stream().mapToDouble(Serie::maximo).max().orElse(1));
        int izq = 40;
        Rectangle p = new Rectangle(a.x + izq, a.y, a.width - izq, a.height - 36);
        for (int i = 0; i <= 4; i++) {
            int y = p.y + p.height - (int) (p.height * i / 4.0);
            g.setColor(REJILLA);
            g.drawLine(p.x, y, p.x + p.width, y);
            texto(g, corto(max * i / 4), p.x - 6, y, 1, TEXTO_SUAVE, Font.PLAIN, 10);
        }
        int n = categorias.size();
        double grupo = p.width / (double) n;
        double ancho = Math.min(22, grupo * 0.7 / series.size());
        for (int c = 0; c < n; c++) {
            double cx = p.x + grupo * c + grupo / 2;
            double x0 = cx - ancho * series.size() / 2;
            for (int s = 0; s < series.size(); s++) {
                List<Double> v = series.get(s).valores();
                double val = c < v.size() ? v.get(c) : 0;
                int h = (int) (p.height * Math.min(1, val / max));
                g.setColor(series.get(s).color());
                g.fillRoundRect((int) (x0 + s * ancho) + 1, p.y + p.height - h, (int) ancho - 2, h + 4, 6, 6);
            }
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(p.x, p.y + p.height + 1, p.width, 4);
            texto(g, categorias.get(c), cx, p.y + p.height + 12, -1, TEXTO_SUAVE, Font.PLAIN, 10);
        }
        double lx = p.x;
        for (Serie se : series) {
            g.setColor(se.color());
            g.fillRoundRect((int) lx, a.y + a.height - 8, 10, 10, 4, 4);
            texto(g, se.nombre(), lx + 14, a.y + a.height - 3, 0, TEXTO_SUAVE, Font.PLAIN, 11);
            lx += 26 + g.getFontMetrics().stringWidth(se.nombre());
        }
    }
}
