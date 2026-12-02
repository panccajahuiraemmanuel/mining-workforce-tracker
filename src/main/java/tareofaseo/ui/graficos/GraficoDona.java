package tareofaseo.ui.graficos;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.util.List;

/** Gráfico de dona con el total al centro y la leyenda a la derecha (p. ej. HH por categoría). */
public class GraficoDona extends Grafico {

    private List<GraficoBarras.Barra> partes = List.of();
    private String etiquetaTotal = "total";

    public GraficoDona(String titulo, String subtitulo) {
        super(titulo, subtitulo);
    }

    public void mostrar(List<GraficoBarras.Barra> partes, String etiquetaTotal) {
        this.partes = List.copyOf(partes);
        this.etiquetaTotal = etiquetaTotal;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return partes.stream().mapToDouble(GraficoBarras.Barra::valor).sum() > 0;
    }

    @Override
    protected void dibujarContenido(Graphics2D g, Rectangle a) {
        double total = partes.stream().mapToDouble(GraficoBarras.Barra::valor).sum();
        int d = Math.min(a.height - 6, (int) (a.width * 0.48));
        int cx = a.x + d / 2 + 4;
        int cy = a.y + a.height / 2;
        float grosor = Math.max(14, d * 0.2f);
        double inicio = 90;
        g.setStroke(new BasicStroke(grosor, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        for (GraficoBarras.Barra p : partes) {
            double ext = 360 * p.valor() / total;
            g.setColor(p.color());
            double r = (d - grosor) / 2.0;
            g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, inicio, -Math.max(0, ext - 1.5), Arc2D.OPEN));
            inicio -= ext;
        }
        texto(g, corto(total), cx, cy - 6, -1, TEXTO, Font.BOLD, 18);
        texto(g, etiquetaTotal, cx, cy + 14, -1, TEXTO_SUAVE, Font.PLAIN, 10);
        int lx = a.x + d + 26;
        double paso = Math.min(24, a.height / (double) Math.max(1, partes.size()));
        double y = cy - paso * (partes.size() - 1) / 2.0;
        for (GraficoBarras.Barra p : partes) {
            g.setColor(p.color());
            g.fillRoundRect(lx, (int) y - 5, 10, 10, 4, 4);
            texto(g, p.etiqueta(), lx + 16, y, 0, new Color(0x334155), Font.PLAIN, 11);
            texto(g, String.format("%.0f%%", 100 * p.valor() / total), a.x + a.width, y, 1, TEXTO, Font.BOLD, 11);
            y += paso;
        }
    }
}
