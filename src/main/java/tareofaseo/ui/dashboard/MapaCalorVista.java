package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard.MapaCalor;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Mapa de calor faseo × día: cuanto más intensa la celda, más horas tuvo ese frente ese día. */
public class MapaCalorVista extends Lamina {

    private final Color caliente;
    private MapaCalor mapa = new MapaCalor(java.util.List.of(), java.util.List.of(), new double[0][0]);

    public MapaCalorVista(String titulo, String subtitulo, Color caliente, Tono tono) {
        super(titulo, subtitulo, tono);
        this.caliente = caliente;
    }

    public void mostrar(MapaCalor m) {
        this.mapa = m;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !mapa.filas().isEmpty();
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        int filas = Math.min(mapa.filas().size(), 9);
        int cols = mapa.columnas().size();
        double max = 0;
        for (int i = 0; i < filas; i++) {
            for (double v : mapa.valores()[i]) {
                max = Math.max(max, v);
            }
        }
        int etiqueta = Math.min(170, a.width / 4);
        int total = 56;
        double cw = (a.width - etiqueta - total) / (double) cols;
        double ch = Math.min(30, (a.height - 22) / (double) filas);
        double y0 = a.y + 20;
        for (int j = 0; j < cols; j++) {
            Pincel.texto(g, mapa.columnas().get(j), a.x + etiqueta + cw * j + cw / 2, a.y + 10, Pincel.Alinear.CENTRO, tono().suave(), Font.BOLD, 10);
        }
        Pincel.texto(g, "Total", a.x + a.width - total / 2.0, a.y + 10, Pincel.Alinear.CENTRO, tono().suave(), Font.BOLD, 10);
        for (int i = 0; i < filas; i++) {
            double y = y0 + ch * i;
            Pincel.textoRecortado(g, Pincel.sinPrefijo(mapa.filas().get(i)), a.x, y + ch / 2 + 4, etiqueta - 8, Pincel.Alinear.IZQUIERDA,
                    tono().texto(), Font.PLAIN, 11);
            double tot = 0;
            for (int j = 0; j < cols; j++) {
                double v = mapa.valores()[i][j];
                tot += v;
                double t = max == 0 ? 0 : v / max;
                Color c = v == 0 ? tono().rejilla() : Pincel.mezclar(Pincel.mezclar(tono().rejilla(), caliente, 0.18), caliente, t);
                Pincel.caja(g, a.x + etiqueta + cw * j + 2, y + 2, cw - 4, ch - 4, 6, c, null);
                if (v > 0 && cw > 34) {
                    Pincel.texto(g, Pincel.corto(v), a.x + etiqueta + cw * j + cw / 2, y + ch / 2 + 4, Pincel.Alinear.CENTRO,
                            t > 0.55 ? Color.WHITE : tono().texto(), Font.PLAIN, 10);
                }
            }
            Pincel.texto(g, Pincel.corto(tot), a.x + a.width - 4, y + ch / 2 + 4, Pincel.Alinear.DERECHA, tono().texto(), Font.BOLD, 11);
        }
    }
}
