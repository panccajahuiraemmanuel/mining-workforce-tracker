package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.FrenteApu;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Un frente civil contra su meta del APU: semáforo, HH reales frente a la meta, metrado y personas. */
public class TarjetaFrente extends Lamina {

    private FrenteApu frente;

    public TarjetaFrente() {
        super(null, null, Tono.CLARO);
        setPreferredSize(new Dimension(360, 230));
        setMensajeVacio("Sin meta del APU para este frente");
    }

    public void mostrar(FrenteApu f) {
        this.frente = f;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return frente != null;
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        Color cf = Pincel.color(PaletaFaseos.color(frente.faseo()));
        FrenteApu.Semaforo s = frente.semaforo();
        Color cs = Pincel.color(s.getColor());
        Pincel.caja(g, a.x - 17, a.y - 21, 6, a.height + 36, 6, cf, null);
        Pincel.texto(g, Pincel.sinPrefijo(frente.faseo()), a.x, a.y + 10, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 17);
        String estado = switch (s) {
            case VERDE -> "EN META";
            case AMBAR -> "ATENCIÓN";
            case ROJO -> "EXCEDIDO";
        };
        g.setFont(tareofaseo.ui.Tema.fuente(Font.BOLD, 10));
        int wp = g.getFontMetrics().stringWidth(estado) + 14;
        Pincel.pildora(g, estado, a.x + a.width - wp, a.y + 5, Pincel.alfa(cs, 40), cs, 10);

        double veces = frente.veces();
        Pincel.texto(g, Pincel.corto(frente.hhReales()), a.x, a.y + 58, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 34);
        g.setFont(tareofaseo.ui.Tema.fuente(Font.BOLD, 34));
        int w = g.getFontMetrics().stringWidth(Pincel.corto(frente.hhReales()));
        Pincel.texto(g, "HH reales", a.x + w + 8, a.y + 58, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 12);
        Pincel.texto(g, Double.isNaN(veces) ? "—" : String.format("%.1f×", veces), a.x + a.width, a.y + 58, Pincel.Alinear.DERECHA, cs, Font.BOLD, 26);
        Pincel.texto(g, "de la meta APU", a.x + a.width, a.y + 74, Pincel.Alinear.DERECHA, tono().suave(), Font.PLAIN, 10.5f);

        // barra real vs meta con marca de la meta
        double y = a.y + 92;
        double max = Math.max(frente.hhReales(), frente.hhApu()) * 1.08;
        double bw = a.width;
        Pincel.caja(g, a.x, y, bw, 12, 12, tono().rejilla(), null);
        Pincel.caja(g, a.x, y, Math.max(12, bw * frente.hhReales() / Math.max(1e-9, max)), 12, 12, cs, null);
        if (frente.hhApu() > 0) {
            double xm = a.x + bw * frente.hhApu() / max;
            g.setColor(tono().texto());
            g.setStroke(new BasicStroke(2f));
            g.drawLine((int) xm, (int) y - 5, (int) xm, (int) y + 17);
            Pincel.texto(g, "meta " + Pincel.corto(frente.hhApu()) + " HH", Math.max(a.x + 40, Math.min(xm, a.x + a.width - 50)), y + 30, Pincel.Alinear.CENTRO,
                    tono().texto(), Font.BOLD, 10);
        }
        // métricas
        double ym = a.y + a.height - 18;
        String[][] m = {
            {"Metrado", Pincel.corto(frente.metrado()) + " " + abreviar(frente.unidad())},
            {"Personas", String.valueOf(frente.personas())},
            {"Corte anterior", Pincel.corto(frente.hhAnterior()) + " HH"},
            {"HH por unidad", frente.metrado() > 0 ? String.format("%.2f", frente.hhReales() / frente.metrado()) : "—"},
        };
        double col = a.width / 4.0;
        g.setColor(tono().rejilla());
        g.drawLine(a.x, (int) ym - 30, a.x + a.width, (int) ym - 30);
        for (int i = 0; i < m.length; i++) {
            Pincel.texto(g, m[i][0].toUpperCase(), a.x + col * i, ym - 12, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.BOLD, 9);
            Pincel.textoRecortado(g, m[i][1], a.x + col * i, ym + 6, col - 6, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 13);
        }
    }

    private static String abreviar(String unidad) {
        if (unidad == null) {
            return "";
        }
        int i = unidad.indexOf(' ');
        return i > 0 ? unidad.substring(0, i) : unidad;
    }
}
