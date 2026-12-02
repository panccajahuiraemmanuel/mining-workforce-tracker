package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard.Composicion;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;
import java.util.Map;

/** Composición de la cuadrilla por frente: HH de capataz, operario, oficial y peón apiladas en una barra. */
public class BarrasApiladas extends Lamina {

    private static final Map<String, Color> TONOS = Map.of(
            "CAPATAZ", new Color(0x1E1B4B), "OPERARIO", new Color(0x4338CA), "OFICIAL", new Color(0x818CF8),
            "PEON", new Color(0xC7D2FE), "OTROS", new Color(0xCBD5E1));
    private static final List<String> ORDEN = List.of("CAPATAZ", "OPERARIO", "OFICIAL", "PEON", "OTROS");
    private List<Composicion> filas = List.of();

    public BarrasApiladas(String titulo, String subtitulo, Tono tono) {
        super(titulo, subtitulo, tono);
    }

    public void mostrar(List<Composicion> filas) {
        this.filas = filas == null ? List.of() : filas;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !filas.isEmpty();
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        double lx = a.x;
        for (String c : ORDEN) {
            Pincel.caja(g, lx, a.y - 6, 10, 10, 3, TONOS.get(c), null);
            lx += 14 + Pincel.texto(g, c.charAt(0) + c.substring(1).toLowerCase(), lx + 14, a.y + 3, Pincel.Alinear.IZQUIERDA,
                    tono().suave(), Font.PLAIN, 10) + 14;
        }
        int etiqueta = Math.min(150, a.width / 4);
        double alto = (a.height - 20) / (double) filas.size();
        double bw = a.width - etiqueta - 60;
        double max = filas.stream().mapToDouble(Composicion::total).max().orElse(1);
        for (int i = 0; i < filas.size(); i++) {
            Composicion f = filas.get(i);
            double y = a.y + 20 + alto * i;
            double hb = Math.min(20, alto * 0.55);
            double yb = y + (alto - hb) / 2;
            Pincel.textoRecortado(g, Pincel.sinPrefijo(f.faseo()), a.x, y + alto / 2 + 4, etiqueta - 8, Pincel.Alinear.IZQUIERDA,
                    tono().texto(), Font.PLAIN, 11);
            double x = a.x + etiqueta;
            for (String c : ORDEN) {
                double v = f.porCategoria().getOrDefault(c, 0.0);
                if (v <= 0) {
                    continue;
                }
                double w = bw * v / max;
                Pincel.caja(g, x, yb, Math.max(2, w - 2), hb, 6, TONOS.get(c), null);
                if (w > 34) {
                    Pincel.texto(g, Pincel.corto(v), x + w / 2 - 1, yb + hb / 2 + 4, Pincel.Alinear.CENTRO,
                            "PEON".equals(c) || "OTROS".equals(c) ? tono().texto() : Color.WHITE, Font.BOLD, 9.5f);
                }
                x += w;
            }
            Pincel.texto(g, Pincel.corto(f.total()) + " HH", x + 8, yb + hb / 2 + 4, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 10.5f);
        }
    }
}
