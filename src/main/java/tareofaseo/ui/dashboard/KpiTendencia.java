package tareofaseo.ui.dashboard;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.util.List;

/** Número grande con su etiqueta, una nota y, opcionalmente, una mini tendencia o una barra de avance. */
public class KpiTendencia extends Lamina {

    private final String etiqueta;
    private final Color acento;
    private String valor = "—";
    private String nota = "";
    private List<Double> tendencia = List.of();
    private double progreso = Double.NaN;

    public KpiTendencia(String etiqueta, Color acento, Tono tono) {
        super(null, null, tono);
        this.etiqueta = etiqueta;
        this.acento = acento;
        setPreferredSize(new Dimension(220, 128));
    }

    /** @param progreso fracción 0–1 para la barra de avance, o NaN para no mostrarla */
    public void mostrar(String valor, String nota, List<Double> tendencia, double progreso) {
        this.valor = valor;
        this.nota = nota == null ? "" : nota;
        this.tendencia = tendencia == null ? List.of() : tendencia;
        this.progreso = progreso;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return true;
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        Pincel.caja(g, a.x, a.y - 4, 28, 4, 4, acento, null);
        Pincel.textoRecortado(g, etiqueta.toUpperCase(), a.x, a.y + 14, a.width, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.BOLD, 10.5f);
        Pincel.textoRecortado(g, valor, a.x, a.y + 48, a.width, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 28);
        Pincel.textoRecortado(g, nota, a.x, a.y + 68, a.width, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 11);
        int yb = a.y + a.height;
        if (!Double.isNaN(progreso)) {
            Pincel.caja(g, a.x, yb - 6, a.width, 6, 6, tono().rejilla(), null);
            Pincel.caja(g, a.x, yb - 6, Math.max(6, a.width * Math.min(1, progreso)), 6, 6, acento, null);
        } else if (tendencia.size() > 1) {
            dibujarTendencia(g, new Rectangle(a.x + a.width / 2, a.y + 4, a.width / 2, 34));
        }
    }

    private void dibujarTendencia(Graphics2D g, Rectangle r) {
        double min = tendencia.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        double max = tendencia.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        double rango = Math.max(1e-9, max - min);
        Path2D linea = new Path2D.Double();
        Path2D area = new Path2D.Double();
        int n = tendencia.size();
        for (int i = 0; i < n; i++) {
            double x = r.x + r.width * i / (double) (n - 1);
            double y = r.y + r.height - r.height * (tendencia.get(i) - min) / rango;
            if (i == 0) {
                linea.moveTo(x, y);
                area.moveTo(x, r.y + r.height);
            }
            linea.lineTo(x, y);
            area.lineTo(x, y);
        }
        area.lineTo(r.x + r.width, r.y + r.height);
        area.closePath();
        g.setPaint(new GradientPaint(0, r.y, Pincel.alfa(acento, 90), 0, r.y + r.height, Pincel.alfa(acento, 0)));
        g.fill(area);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(acento);
        g.draw(linea);
        double yu = r.y + r.height - r.height * (tendencia.get(n - 1) - min) / rango;
        g.fillOval(r.x + r.width - 4, (int) yu - 4, 8, 8);
    }
}
