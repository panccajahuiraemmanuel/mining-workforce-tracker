package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Ficha del trabajador: avatar con iniciales, datos del puesto y cuatro indicadores de su historial. */
public class PerfilTrabajador extends Lamina {

    private HistorialTrabajador t;

    public PerfilTrabajador() {
        super(null, null, Tono.CLARO);
        setPreferredSize(new Dimension(700, 130));
        setMensajeVacio("Elige un trabajador de la lista");
    }

    public void mostrar(HistorialTrabajador t) {
        this.t = t;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return t != null;
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        Color c = Pincel.color(PaletaFaseos.color(t.getFaseoPrincipal()));
        int d = Math.min(76, a.height - 4);
        double cy = a.y + a.height / 2.0 - 6;
        g.setColor(c);
        g.fillOval(a.x, (int) (cy - d / 2.0), d, d);
        Pincel.texto(g, t.iniciales(), a.x + d / 2.0, cy + d * 0.15, Pincel.Alinear.CENTRO, Color.WHITE, Font.BOLD, d * 0.38f);
        double x = a.x + d + 18;
        double ancho = a.width * 0.42;
        Pincel.textoRecortado(g, t.getNombre(), x, cy - 10, ancho, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 20);
        Pincel.textoRecortado(g, t.getPuesto() + " · " + t.getCategoria(), x, cy + 12, ancho, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 12.5f);
        Pincel.textoRecortado(g, "DNI " + t.getDni() + (t.getArea() == null || t.getArea().isBlank() ? "" : " · " + t.getArea()), x, cy + 32, ancho,
                Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 11.5f);
        String[][] stats = {
            {"DÍAS EN EL HISTORIAL", String.valueOf(t.getDiasTotales()), "días con tareo"},
            {"FASEO HABITUAL", Pincel.sinPrefijo(t.getFaseoPrincipal()), String.format("%.0f%% de sus días", t.getPctPrincipal())},
            {"HH DEL CORTE", Pincel.corto(t.getHhCorte()), "horas-hombre"},
            {"CONFIANZA", Double.isNaN(t.getConfianza()) ? "—" : Pincel.pct(t.getConfianza(), 0),
                t.getFaseoDecidido().isBlank() ? "sin decisión en este corte" : "decisión de la red"},
        };
        double x0 = a.x + d + 18 + ancho + 20;
        double col = (a.x + a.width - x0) / stats.length;
        for (int i = 0; i < stats.length; i++) {
            double xs = x0 + col * i;
            Pincel.caja(g, xs, a.y + 2, col - 10, a.height - 8, 14, new Color(0xF8FAFC), tono().borde());
            Pincel.texto(g, stats[i][0], xs + 12, a.y + 24, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.BOLD, 9);
            Pincel.textoRecortado(g, stats[i][1], xs + 12, a.y + 54, col - 32, Pincel.Alinear.IZQUIERDA,
                    i == 1 ? c : tono().texto(), Font.BOLD, i == 1 ? 15 : 22);
            Pincel.textoRecortado(g, stats[i][2], xs + 12, a.y + 74, col - 32, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 10);
        }
    }
}
