package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lo que la red neuronal ve para este trabajador: probabilidad media de cada faseo permitido y, tachados,
 * los faseos que su oficio no permite (la red nunca los elige).
 */
public class ProbabilidadesTrabajador extends Lamina {

    private HistorialTrabajador t;

    public ProbabilidadesTrabajador() {
        super("Cómo lo ve la red neuronal", "Probabilidad media por faseo en sus filas del corte", Tono.CLARO);
        setMensajeVacio("Entrena la red para ver sus probabilidades");
    }

    public void mostrar(HistorialTrabajador t) {
        this.t = t;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return t != null && !t.getProbabilidadesRed().isEmpty();
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        List<Map.Entry<String, Double>> probs = new ArrayList<>(t.getProbabilidadesRed().entrySet());
        List<String> prohibidos = new ArrayList<>(t.getProhibidos());
        int n = Math.min(6, probs.size());
        int filasProh = prohibidos.isEmpty() ? 0 : 1 + (prohibidos.size() + 2) / 3;
        double alto = Math.min(30, (a.height - filasProh * 18) / (double) Math.max(n, 1));
        int etiqueta = Math.min(140, a.width / 3);
        double bw = a.width - etiqueta - 52;
        for (int i = 0; i < n; i++) {
            Map.Entry<String, Double> e = probs.get(i);
            double y = a.y + alto * i;
            Pincel.textoRecortado(g, Pincel.sinPrefijo(e.getKey()), a.x, y + alto / 2 + 4, etiqueta - 8, Pincel.Alinear.IZQUIERDA,
                    tono().texto(), i == 0 ? Font.BOLD : Font.PLAIN, 11.5f);
            Pincel.caja(g, a.x + etiqueta, y + alto / 2 - 6, bw, 12, 12, tono().rejilla(), null);
            Pincel.caja(g, a.x + etiqueta, y + alto / 2 - 6, Math.max(12, bw * e.getValue() / 100), 12, 12,
                    Pincel.color(PaletaFaseos.color(e.getKey())), null);
            Pincel.texto(g, String.format("%.0f%%", e.getValue()), a.x + a.width, y + alto / 2 + 4, Pincel.Alinear.DERECHA,
                    tono().texto(), Font.BOLD, 11.5f);
        }
        if (prohibidos.isEmpty()) {
            return;
        }
        double y = a.y + alto * n + 16;
        Pincel.texto(g, "NO PERMITIDOS POR SU OFICIO", a.x, y, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.BOLD, 9);
        double col = a.width / 3.0;
        for (int i = 0; i < prohibidos.size(); i++) {
            double x = a.x + col * (i % 3);
            double yy = y + 18 + 17 * (i / 3);
            if (yy > a.y + a.height + 10) {
                break;
            }
            String s = Pincel.sinPrefijo(prohibidos.get(i));
            int w = Pincel.texto(g, s, x, yy, Pincel.Alinear.IZQUIERDA, new Color(0x94A3B8), Font.PLAIN, 11);
            g.setColor(new Color(0xE11D48));
            g.setStroke(new BasicStroke(1.4f));
            g.drawLine((int) x - 1, (int) yy - 4, (int) x + w + 1, (int) yy - 4);
        }
    }
}
