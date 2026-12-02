package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard.PorRevisar;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/** Decisiones de menor confianza: quién es, qué decidió la red y cuán segura estaba. */
public class ListaRevisar extends Lamina {

    private static final Color ROJO = new Color(0xFB7185);
    private static final Color AMBAR = new Color(0xFBBF24);
    private static final Color VERDE = new Color(0x34D399);
    private List<PorRevisar> filas = List.of();

    public ListaRevisar(String titulo, String subtitulo, Tono tono) {
        super(titulo, subtitulo, tono);
        setMensajeVacio("Ejecuta la red neuronal para ver qué conviene revisar");
    }

    public void mostrar(List<PorRevisar> filas) {
        this.filas = filas == null ? List.of() : filas;
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return !filas.isEmpty();
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        int n = Math.min(filas.size(), Math.max(1, a.height / 40));
        double alto = a.height / (double) Math.max(n, 5);
        for (int i = 0; i < n; i++) {
            PorRevisar p = filas.get(i);
            double y = a.y + alto * i;
            Color c = p.confianza() < 0.6 ? ROJO : p.confianza() < 0.8 ? AMBAR : VERDE;
            if (i > 0) {
                g.setColor(tono().rejilla());
                g.drawLine(a.x, (int) y, a.x + a.width, (int) y);
            }
            double cy = y + alto / 2;
            Pincel.textoRecortado(g, p.nombre(), a.x, cy - 2, a.width * 0.42, Pincel.Alinear.IZQUIERDA, tono().texto(), Font.BOLD, 11.5f);
            Pincel.textoRecortado(g, p.puesto(), a.x, cy + 13, a.width * 0.42, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 10);
            Pincel.pildora(g, PaletaFaseos.codigo(p.faseo()), a.x + a.width * 0.45, cy, Pincel.color(PaletaFaseos.color(p.faseo())), Color.WHITE, 9.5f);
            Pincel.textoRecortado(g, Pincel.sinPrefijo(p.faseo()), a.x + a.width * 0.45 + 40, cy + 4, a.width * 0.22,
                    Pincel.Alinear.IZQUIERDA, tono().texto(), Font.PLAIN, 11);
            double bx = a.x + a.width * 0.72;
            double bw = a.width * 0.18;
            Pincel.caja(g, bx, cy - 3, bw, 6, 6, tono().rejilla(), null);
            Pincel.caja(g, bx, cy - 3, Math.max(6, bw * p.confianza()), 6, 6, c, null);
            Pincel.texto(g, Pincel.pct(p.confianza(), 0), a.x + a.width, cy + 4, Pincel.Alinear.DERECHA, c, Font.BOLD, 11.5f);
        }
    }
}
