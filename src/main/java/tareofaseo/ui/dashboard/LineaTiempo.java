package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.dashboard.PaletaFaseos;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Calendario de las últimas semanas del trabajador: una fila por semana y una celda por día con su faseo. */
public class LineaTiempo extends Lamina {

    private static final String[] DIAS = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};
    private static final int SEMANAS_VISIBLES = 8;
    private static final Color VACIO = new Color(0xFDE68A);
    private HistorialTrabajador t;
    private List<LocalDate> dias = List.of();

    public LineaTiempo() {
        super("Línea de tiempo", "Faseo de cada día en las últimas 8 semanas (el de más horas si hubo varios). El Excel trae todo el historial", Tono.CLARO);
        setMensajeVacio("Elige un trabajador de la lista");
    }

    public void mostrar(HistorialTrabajador t, List<LocalDate> dias) {
        this.t = t;
        List<LocalDate> todos = dias == null ? List.of() : dias;
        // en pantalla caben las últimas 8 semanas; el Excel (Historial_Personal) trae todas
        this.dias = todos.subList(Math.max(0, todos.size() - 7 * SEMANAS_VISIBLES), todos.size());
        repaint();
    }

    @Override
    protected boolean tieneDatos() {
        return t != null && dias.size() >= 7;
    }

    @Override
    protected void dibujar(Graphics2D g, Rectangle a) {
        int semanas = dias.size() / 7;
        int etiqueta = 92;
        int leyenda = 34;
        double cw = (a.width - etiqueta) / 7.0;
        double ch = Math.min(34, (a.height - 18 - leyenda) / (double) semanas);
        for (int j = 0; j < 7; j++) {
            Pincel.texto(g, DIAS[dias.get(j).getDayOfWeek().getValue() - 1], a.x + etiqueta + cw * j + cw / 2, a.y + 8,
                    Pincel.Alinear.CENTRO, tono().suave(), Font.BOLD, 10);
        }
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM");
        Set<String> usados = new LinkedHashSet<>();
        for (int s = 0; s < semanas; s++) {
            double y = a.y + 16 + ch * s;
            boolean ultima = s == semanas - 1;
            Pincel.texto(g, (ultima ? "Corte " : "Sem. ") + dias.get(s * 7 + 6).format(f), a.x, y + ch / 2 + 4, Pincel.Alinear.IZQUIERDA,
                    ultima ? tono().acento() : tono().suave(), ultima ? Font.BOLD : Font.PLAIN, 10.5f);
            for (int j = 0; j < 7; j++) {
                LocalDate d = dias.get(s * 7 + j);
                String fa = t.getFaseoPorDia().get(d);
                double x = a.x + etiqueta + cw * j;
                if (fa == null) {
                    Pincel.caja(g, x + 2, y + 2, cw - 4, ch - 4, 8, new Color(0xF1F5F9), null);
                    Pincel.texto(g, String.valueOf(d.getDayOfMonth()), x + cw / 2, y + ch / 2 + 4, Pincel.Alinear.CENTRO, new Color(0xCBD5E1), Font.PLAIN, 9.5f);
                } else if ("(sin faseo)".equals(fa)) {
                    Pincel.caja(g, x + 2, y + 2, cw - 4, ch - 4, 8, VACIO, null);
                    Pincel.texto(g, "por fasear", x + cw / 2, y + ch / 2 + 4, Pincel.Alinear.CENTRO, new Color(0x92400E), Font.BOLD, 9.5f);
                } else {
                    usados.add(fa);
                    Pincel.caja(g, x + 2, y + 2, cw - 4, ch - 4, 8, Pincel.color(PaletaFaseos.color(fa)), null);
                    String txt = cw > 110 ? Pincel.sinPrefijo(fa) : PaletaFaseos.codigo(fa);
                    Pincel.textoRecortado(g, txt, x + cw / 2, y + ch / 2 + 4, cw - 10, Pincel.Alinear.CENTRO, Color.WHITE, Font.BOLD, 10);
                }
                if (ultima) {
                    g.setColor(tono().acento());
                    g.drawRoundRect((int) x + 1, (int) y + 1, (int) cw - 2, (int) ch - 2, 9, 9);
                }
            }
        }
        double lx = a.x + etiqueta;
        double ly = a.y + 16 + ch * semanas + 18;
        for (String fa : usados) {
            Pincel.caja(g, lx, ly - 9, 11, 11, 3, Pincel.color(PaletaFaseos.color(fa)), null);
            lx += 16 + Pincel.texto(g, Pincel.sinPrefijo(fa), lx + 16, ly, Pincel.Alinear.IZQUIERDA, tono().suave(), Font.PLAIN, 10.5f) + 16;
        }
    }
}
