package tareofaseo.ui.graficos;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** Barras horizontales con etiqueta y valor (p. ej. HH por faseo o probabilidad por faseo). */
public class GraficoBarras extends Grafico {

    /** Una barra: etiqueta, valor y color (null = índigo). */
    public record Barra(String etiqueta, double valor, Color color) {
    }

    private List<Barra> barras = List.of();
    private String sufijo = "";
    private double maximoFijo = Double.NaN;
    private boolean resaltarMayor;

    public GraficoBarras(String titulo, String subtitulo) {
        super(titulo, subtitulo);
    }

    /** @param resaltarMayor pinta en verde la barra mayor y la marca como ganadora. */
    public void mostrar(List<Barra> barras, String sufijo, double maximoFijo, boolean resaltarMayor) {
        this.barras = new ArrayList<>(barras);
        this.sufijo = sufijo == null ? "" : sufijo;
        this.maximoFijo = maximoFijo;
        this.resaltarMayor = resaltarMayor;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !barras.isEmpty();
    }

    @Override
    protected void dibujarContenido(Graphics2D g, Rectangle a) {
        int n = barras.size();
        double paso = Math.min(30, a.height / (double) n);
        double alto = Math.max(6, Math.min(12, paso * 0.45));
        int anchoEtiqueta = Math.min(150, (int) (a.width * 0.36));
        int anchoValor = 56;
        double max = Double.isNaN(maximoFijo) ? barras.stream().mapToDouble(Barra::valor).max().orElse(1) : maximoFijo;
        if (max <= 0) {
            max = 1;
        }
        int mayor = 0;
        for (int i = 1; i < n; i++) {
            if (barras.get(i).valor() > barras.get(mayor).valor()) {
                mayor = i;
            }
        }
        double y0 = a.y + (a.height - paso * n) / 2 + paso / 2;
        double xb = a.x + anchoEtiqueta + 8;
        double anchoBarra = a.width - anchoEtiqueta - anchoValor - 12;
        for (int i = 0; i < n; i++) {
            Barra b = barras.get(i);
            double y = y0 + i * paso;
            boolean gana = resaltarMayor && i == mayor;
            g.setFont(tareofaseo.ui.Tema.fuente(gana ? Font.BOLD : Font.PLAIN, 11));
            texto(g, recortar(g, b.etiqueta(), anchoEtiqueta), a.x, y, 0, gana ? TEXTO : new Color(0x334155), gana ? Font.BOLD : Font.PLAIN, 11);
            g.setColor(INDIGO_SUAVE);
            g.fillRoundRect((int) xb, (int) (y - alto / 2), (int) anchoBarra, (int) alto, (int) alto, (int) alto);
            Color c = gana ? VERDE : b.color() == null ? INDIGO : b.color();
            g.setColor(c);
            int largo = (int) Math.max(alto, anchoBarra * Math.min(1, b.valor() / max));
            g.fillRoundRect((int) xb, (int) (y - alto / 2), largo, (int) alto, (int) alto, (int) alto);
            texto(g, corto(b.valor()) + sufijo, a.x + a.width, y, 1, gana ? VERDE : TEXTO, Font.BOLD, 11);
        }
    }
}
