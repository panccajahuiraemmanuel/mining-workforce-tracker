package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.ValorEtiquetado;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;
import java.util.Map;

/** Barras horizontales del corte actual contra el anterior, con la variación en %. */
public class BarrasComparadas extends Lamina {

    private static final Color SUBE = new Color(0xE11D48);
    private static final Color BAJA = new Color(0x059669);
    private List<ValorEtiquetado> actual = List.of();
    private Map<String, Double> anterior = Map.of();
    private int maxFilas = 8;

    public BarrasComparadas(String titulo, String subtitulo, Tono tono) {
        super(titulo, subtitulo, tono);
    }

    public void setMaxFilas(int n) {
        this.maxFilas = n;
    }

    public void mostrar(List<ValorEtiquetado> actual, Map<String, Double> anterior) {
        this.actual = actual == null ? List.of() : actual;
        this.anterior = anterior == null ? Map.of() : anterior;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !actual.isEmpty();
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        int n = Math.min(maxFilas, actual.size());
        double max = 0;
        for (int i = 0; i < n; i++) {
            max = Math.max(max, Math.max(actual.get(i).valor(), anterior.getOrDefault(actual.get(i).etiqueta(), 0.0)));
        }
        int etiqueta = Math.min(150, a.width / 4);
        int derecha = 110;
        double alto = (a.height - 16) / (double) n;
        double bw = a.width - etiqueta - derecha;
        Pincel.caja(g, a.x + a.width - 210, a.y - 8, 10, 10, 3, tono().acento(), null);
        Pincel.texto(g, "Corte actual", a.x + a.width - 196, a.y + 1, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 10);
        Pincel.caja(g, a.x + a.width - 120, a.y - 8, 10, 10, 3, new Color(0xCBD5E1), null);
        Pincel.texto(g, "Anterior", a.x + a.width - 106, a.y + 1, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 10);
        for (int i = 0; i < n; i++) {
            ValorEtiquetado v = actual.get(i);
            double y = a.y + 16 + alto * i;
            double hb = Math.min(12, alto * 0.30);
            Pincel.textoRecortado(g, Pincel.sinPrefijo(v.etiqueta()), a.x, y + alto / 2 + 4, etiqueta - 8, Pincel.Alinear.IZQUIERDA,
                    tono().texto(), Font.PLAIN, 11);
            double x0 = a.x + etiqueta;
            Color c = v.color() == null ? tono().acento() : Pincel.color(v.color());
            Pincel.caja(g, x0, y + alto / 2 - hb - 1, Math.max(3, bw * v.valor() / max), hb, hb, c, null);
            Double ant = anterior.get(v.etiqueta());
            if (ant != null) {
                Pincel.caja(g, x0, y + alto / 2 + 1, Math.max(3, bw * ant / max), hb, hb, new Color(0xCBD5E1), null);
            }
            Pincel.texto(g, Pincel.corto(v.valor()), a.x + a.width - derecha + 8, y + alto / 2 + 4, Pincel.Alinear.IZQUIERDA,
                    tono().texto(), Font.BOLD, 11);
            if (ant != null && ant > 0) {
                double var = (v.valor() - ant) / ant;
                Pincel.texto(g, String.format("%+.0f%%", var * 100), a.x + a.width, y + alto / 2 + 4, Pincel.Alinear.DERECHA,
                        Math.abs(var) < 0.05 ? tono().suave() : var > 0 ? SUBE : BAJA, Font.BOLD, 11);
            } else {
                Pincel.texto(g, "nuevo", a.x + a.width, y + alto / 2 + 4, Pincel.Alinear.DERECHA, tono().suave(), Font.PLAIN, 10);
            }
        }
    }
}
