package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Decisión del faseo para el trabajador en este corte, con su confianza y el razonamiento en palabras. */
public class RazonamientoTrabajador extends Lamina {

    private HistorialTrabajador t;

    public RazonamientoTrabajador() {
        super("Decisión en este corte", "Qué faseo eligió la red y por qué", Tono.CLARO);
        setMensajeVacio("Este trabajador no tuvo filas por fasear en el corte");
    }

    public void mostrar(HistorialTrabajador t) {
        this.t = t;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return t != null && !t.getFaseoDecidido().isBlank() && !"null".equals(t.getFaseoDecidido());
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        Color c = Pincel.color(PaletaFaseos.color(t.getFaseoDecidido()));
        Pincel.caja(g, a.x, a.y, a.width, 58, 14, Pincel.alfa(c, 26), null);
        Pincel.pildora(g, PaletaFaseos.codigo(t.getFaseoDecidido()), a.x + 12, a.y + 29, c, Color.WHITE, 11);
        Pincel.textoRecortado(g, t.getFaseoDecidido(), a.x + 62, a.y + 26, a.width - 160, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 15);
        Pincel.texto(g, "faseo decidido", a.x + 62, a.y + 44, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 10.5f);
        double conf = t.getConfianza();
        Color cc = conf < 0.6 ? new Color(0xE11D48) : conf < 0.8 ? new Color(0xD97706) : new Color(0x059669);
        Pincel.texto(g, Pincel.pct(conf, 0), a.x + a.width - 12, a.y + 30, Pincel.Alinear.DERECHA, cc, Font.BOLD, 22);
        Pincel.texto(g, "confianza", a.x + a.width - 12, a.y + 46, Pincel.Alinear.DERECHA, tono().suave(), Font.PLAIN, 10);
        String r = tareofaseo.util.Texto.sinHtml(t.getRazonamiento());
        Pincel.parrafo(g, r, a.x + 2, a.y + 84, a.width - 4, tono().texto(), Font.PLAIN, 12, Math.max(2, (a.height - 80) / 17));
    }
}
