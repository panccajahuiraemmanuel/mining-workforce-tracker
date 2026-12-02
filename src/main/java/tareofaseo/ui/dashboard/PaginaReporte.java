package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.FrenteApu;
import tareofaseo.dashboard.ValorEtiquetado;
import tareofaseo.modelo.Mensaje;
import tareofaseo.ui.Tema;
import tareofaseo.util.Texto;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.JComponent;

/**
 * Hoja A4 del reporte ejecutivo del corte. Se dibuja siempre en puntos de una hoja A4 (595 × 842), así
 * la misma rutina sirve para verla en pantalla, imprimirla o guardarla como PDF ({@link Printable})
 * y exportarla como PNG en alta resolución.
 */
public class PaginaReporte extends JComponent implements Printable {

    public static final double ANCHO = 595;
    public static final double ALTO = 842;
    private static final Color INDIGO = new Color(0x4338CA);
    private static final Color TINTA = new Color(0x0F172A);
    private static final Color GRIS = new Color(0x64748B);
    private static final Color LINEA = new Color(0xE2E8F0);
    private DatosDashboard d = DatosDashboard.vacio();

    public PaginaReporte() {
        setOpaque(false);
        setPreferredSize(new Dimension((int) (ANCHO * 1.25) + 60, (int) (ALTO * 1.25) + 60));
    }

    public void mostrar(DatosDashboard datos) {
        this.d = datos;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Pincel.suavizar(g);
        double escala = Math.min((getWidth() - 60) / ANCHO, (getHeight() - 60) / ALTO);
        double x = (getWidth() - ANCHO * escala) / 2;
        g.translate(x, 30);
        g.scale(escala, escala);
        for (int i = 6; i > 0; i--) { // sombra de papel
            g.setColor(new Color(15, 23, 42, 6));
            g.fillRect(-i + 2, -i + 4, (int) ANCHO + 2 * i - 4, (int) ALTO + 2 * i - 4);
        }
        pintar(g);
        g.dispose();
    }

    /** Imagen PNG de la hoja a {@code escala} × su tamaño en puntos. */
    public BufferedImage aImagen(double escala) {
        BufferedImage im = new BufferedImage((int) (ANCHO * escala), (int) (ALTO * escala), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        Pincel.suavizar(g);
        g.scale(escala, escala);
        pintar(g);
        g.dispose();
        return im;
    }

    @Override
    public int print(Graphics g0, PageFormat pf, int pagina) {
        if (pagina > 0) {
            return NO_SUCH_PAGE;
        }
        Graphics2D g = (Graphics2D) g0.create();
        Pincel.suavizar(g);
        g.translate(pf.getImageableX(), pf.getImageableY());
        double esc = Math.min(pf.getImageableWidth() / ANCHO, pf.getImageableHeight() / ALTO);
        g.scale(esc, esc);
        pintar(g);
        g.dispose();
        return PAGE_EXISTS;
    }

    // ------------------------------------------------------------------ dibujo de la hoja (en puntos)

    private void pintar(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, (int) ANCHO, (int) ALTO);
        double m = 36;
        double w = ANCHO - 2 * m;
        // banda superior
        g.setColor(new Color(0x1E1B4B));
        g.fillRect(0, 0, (int) ANCHO, 92);
        g.setColor(INDIGO);
        g.fillRect(0, 88, (int) ANCHO, 4);
        Pincel.caja(g, m, 24, 34, 34, 9, INDIGO, null);
        Pincel.texto(g, Tema.INICIALES, m + 17, 46, Pincel.Alinear.CENTRO, Color.WHITE, Font.BOLD, 14);
        Pincel.texto(g, "Reporte del corte " + d.getCorteTexto(), m + 46, 40, Pincel.Alinear.IZQUIERDA, Color.WHITE, Font.BOLD, 18);
        Pincel.texto(g, Tema.NOMBRE_APP, m + 46, 56, Pincel.Alinear.IZQUIERDA, new Color(0xC7D2FE), Font.PLAIN, 8.5f);
        Pincel.texto(g, d.getPeriodoTexto(), ANCHO - m, 40, Pincel.Alinear.DERECHA, Color.WHITE, Font.BOLD, 11);
        Pincel.texto(g, "Generado " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")), ANCHO - m, 56,
                Pincel.Alinear.DERECHA, new Color(0xC7D2FE), Font.PLAIN, 8);
        if (!d.isConDatos()) {
            Pincel.texto(g, "Carga la base de datos para generar el reporte.", ANCHO / 2, 200, Pincel.Alinear.CENTRO, GRIS, Font.PLAIN, 12);
            return;
        }
        double y = 112;
        y = kpis(g, m, y, w);
        y = titulo(g, "1. Horas-hombre del corte", m, y + 18);
        double mitad = (w - 16) / 2;
        barrasFaseo(g, m, y + 6, mitad, 150);
        columnasDia(g, m + mitad + 16, y + 6, mitad, 150);
        y += 170;
        y = titulo(g, "2. Frentes civiles contra el APU", m, y + 8);
        y = tablaFrentes(g, m, y + 6, w);
        y = titulo(g, "3. Decisiones que conviene revisar", m, y + 14);
        y = tablaRevisar(g, m, y + 6, w);
        y = titulo(g, "4. Conclusiones", m, y + 14);
        conclusiones(g, m, y + 8, w, ALTO - 56 - y);
        // pie
        g.setColor(LINEA);
        g.drawLine((int) m, (int) ALTO - 34, (int) (ANCHO - m), (int) ALTO - 34);
        Pincel.texto(g, Tema.NOMBRE_CORTO + " · " + Tema.SUBTITULO, m, ALTO - 20, Pincel.Alinear.IZQUIERDA, GRIS, Font.PLAIN, 7.5f);
        Pincel.texto(g, "Página 1 de 1", ANCHO - m, ALTO - 20, Pincel.Alinear.DERECHA, GRIS, Font.PLAIN, 7.5f);
    }

    private double kpis(Graphics2D g, double x, double y, double w) {
        String[][] k = {
            {"HH DEL CORTE", Pincel.corto(d.getHhCorte()), d.getTrabajadores() + " trabajadores"},
            {"FILAS FASEADAS", d.getFilasFaseadas() < 0 ? "—" : String.valueOf(d.getFilasFaseadas()), d.getFilasPorFasear() + " por fasear"},
            {"CONFIANZA MEDIA", Pincel.pct(d.getConfianzaMedia(), 0), d.getNPorRevisar() + " por revisar"},
            {"ACIERTO DE LA RED", Pincel.pct(d.getAciertoRed(), 1), d.isRedValidada() ? "en semanas no vistas" : "sin validar"},
        };
        double cw = (w - 3 * 10) / 4;
        for (int i = 0; i < k.length; i++) {
            double cx = x + i * (cw + 10);
            Pincel.caja(g, cx, y, cw, 62, 10, i == 0 ? INDIGO : new Color(0xEEF2FF), null);
            Color t = i == 0 ? Color.WHITE : TINTA;
            Color s = i == 0 ? new Color(0xC7D2FE) : GRIS;
            Pincel.texto(g, k[i][0], cx + 10, y + 16, Pincel.Alinear.IZQUIERDA, s, Font.BOLD, 7);
            Pincel.texto(g, k[i][1], cx + 10, y + 40, Pincel.Alinear.IZQUIERDA, t, Font.BOLD, 19);
            Pincel.texto(g, k[i][2], cx + 10, y + 54, Pincel.Alinear.IZQUIERDA, s, Font.PLAIN, 7.5f);
        }
        return y + 62;
    }

    private static double titulo(Graphics2D g, String s, double x, double y) {
        Pincel.texto(g, s, x, y + 10, Pincel.Alinear.IZQUIERDA, TINTA, Font.BOLD, 11);
        g.setColor(INDIGO);
        g.fillRect((int) x, (int) y + 15, 26, 2);
        return y + 18;
    }

    private void barrasFaseo(Graphics2D g, double x, double y, double w, double h) {
        Pincel.texto(g, "Por faseo", x, y + 8, Pincel.Alinear.IZQUIERDA, GRIS, Font.BOLD, 8);
        List<ValorEtiquetado> v = d.getHhPorFaseo().subList(0, Math.min(7, d.getHhPorFaseo().size()));
        double max = v.stream().mapToDouble(ValorEtiquetado::valor).max().orElse(1);
        double alto = (h - 16) / Math.max(7, v.size());
        for (int i = 0; i < v.size(); i++) {
            double yy = y + 16 + alto * i;
            Pincel.textoRecortado(g, Pincel.sinPrefijo(v.get(i).etiqueta()), x, yy + alto / 2 + 3, 86, Pincel.Alinear.IZQUIERDA, TINTA, Font.PLAIN, 7.5f);
            double bw = (w - 128) * v.get(i).valor() / max;
            Pincel.caja(g, x + 90, yy + alto / 2 - 4, Math.max(2, bw), 8, 4, Pincel.color(v.get(i).color() == null ? "4338CA" : v.get(i).color()), null);
            Pincel.texto(g, Pincel.corto(v.get(i).valor()), x + 94 + bw, yy + alto / 2 + 3, Pincel.Alinear.IZQUIERDA, TINTA, Font.BOLD, 7.5f);
        }
    }

    private void columnasDia(Graphics2D g, double x, double y, double w, double h) {
        Pincel.texto(g, "Por día · actual vs anterior", x, y + 8, Pincel.Alinear.IZQUIERDA, GRIS, Font.BOLD, 8);
        List<Double> a = d.getHhDiaActual();
        List<Double> b = d.getHhDiaAnterior();
        double max = Pincel.techo(Math.max(a.stream().mapToDouble(Double::doubleValue).max().orElse(1),
                b.stream().mapToDouble(Double::doubleValue).max().orElse(0)));
        double base = y + h - 12;
        double alto = h - 40;
        double cw = w / Math.max(1, a.size());
        g.setColor(LINEA);
        g.drawLine((int) x, (int) base, (int) (x + w), (int) base);
        for (int i = 0; i < a.size(); i++) {
            double cx = x + cw * i;
            double bw = Math.min(12, cw * 0.32);
            if (i < b.size()) {
                double hb = alto * b.get(i) / max;
                Pincel.caja(g, cx + cw / 2 - bw - 1, base - hb, bw, hb, 3, new Color(0xC7D2FE), null);
            }
            double ha = alto * a.get(i) / max;
            Pincel.caja(g, cx + cw / 2 + 1, base - ha, bw, ha, 3, INDIGO, null);
            Pincel.texto(g, Pincel.corto(a.get(i)), cx + cw / 2 + 1 + bw / 2, base - ha - 3, Pincel.Alinear.CENTRO, TINTA, Font.BOLD, 6.5f);
            if (i < d.getDias().size()) {
                Pincel.texto(g, d.getDias().get(i), cx + cw / 2, base + 10, Pincel.Alinear.CENTRO, GRIS, Font.PLAIN, 7);
            }
        }
    }

    private double tablaFrentes(Graphics2D g, double x, double y, double w) {
        String[] cab = {"Frente", "Metrado", "HH reales", "Meta APU", "Veces", "Personas", "Estado"};
        double[] ancho = {0.24, 0.16, 0.12, 0.12, 0.10, 0.11, 0.15};
        if (d.getFrentes().isEmpty()) {
            Pincel.texto(g, "Sin faseo con APU todavía: ejecuta la red neuronal.", x, y + 14, Pincel.Alinear.IZQUIERDA, GRIS, Font.PLAIN, 8.5f);
            return y + 20;
        }
        y = cabeceraTabla(g, cab, ancho, x, y, w);
        for (FrenteApu f : d.getFrentes()) {
            FrenteApu.Semaforo s = f.semaforo();
            String[] v = {Pincel.sinPrefijo(f.faseo()), Pincel.corto(f.metrado()) + " " + f.unidad().split(" ")[0], Pincel.corto(f.hhReales()),
                Pincel.corto(f.hhApu()), Double.isNaN(f.veces()) ? "—" : String.format("%.2f×", f.veces()), String.valueOf(f.personas()), ""};
            y = filaTabla(g, v, ancho, x, y, w);
            double xe = x + w * (1 - ancho[6]) + 4;
            Pincel.pildora(g, s == FrenteApu.Semaforo.VERDE ? "En meta" : s == FrenteApu.Semaforo.AMBAR ? "Atención" : "Excedido", xe, y - 8,
                    Pincel.color(s.getColor()), Color.WHITE, 7);
        }
        return y;
    }

    private double tablaRevisar(Graphics2D g, double x, double y, double w) {
        if (d.getRevisar().isEmpty()) {
            Pincel.texto(g, "Sin decisiones todavía: ejecuta la red neuronal.", x, y + 14, Pincel.Alinear.IZQUIERDA, GRIS, Font.PLAIN, 8.5f);
            return y + 20;
        }
        String[] cab = {"Trabajador", "Puesto", "Faseo decidido", "Confianza"};
        double[] ancho = {0.33, 0.27, 0.28, 0.12};
        y = cabeceraTabla(g, cab, ancho, x, y, w);
        for (DatosDashboard.PorRevisar r : d.getRevisar().subList(0, Math.min(5, d.getRevisar().size()))) {
            y = filaTabla(g, new String[]{r.nombre(), r.puesto(), Pincel.sinPrefijo(r.faseo()), Pincel.pct(r.confianza(), 0)}, ancho, x, y, w);
        }
        return y;
    }

    private static double cabeceraTabla(Graphics2D g, String[] cab, double[] ancho, double x, double y, double w) {
        Pincel.caja(g, x, y, w, 16, 4, new Color(0x1E1B4B), null);
        double cx = x;
        for (int i = 0; i < cab.length; i++) {
            Pincel.texto(g, cab[i], cx + 5, y + 11, Pincel.Alinear.IZQUIERDA, Color.WHITE, Font.BOLD, 7);
            cx += w * ancho[i];
        }
        return y + 16;
    }

    private static double filaTabla(Graphics2D g, String[] v, double[] ancho, double x, double y, double w) {
        double cx = x;
        for (int i = 0; i < v.length; i++) {
            Pincel.textoRecortado(g, v[i], cx + 5, y + 12, w * ancho[i] - 8, Pincel.Alinear.IZQUIERDA, TINTA, i == 0 ? Font.BOLD : Font.PLAIN, 7.5f);
            cx += w * ancho[i];
        }
        g.setColor(LINEA);
        g.setStroke(new BasicStroke(0.6f));
        g.drawLine((int) x, (int) (y + 17), (int) (x + w), (int) (y + 17));
        return y + 17;
    }

    private void conclusiones(Graphics2D g, double x, double y, double w, double disponible) {
        double fin = y + disponible;
        for (Mensaje msg : d.getConclusiones()) {
            if (y > fin - 20) {
                break;
            }
            Color c = Pincel.color(msg.nivel().getColor());
            g.setColor(c);
            g.fillOval((int) x, (int) y - 6, 6, 6);
            y = Pincel.parrafo(g, Texto.sinHtml(msg.texto()), x + 12, y, w - 12, TINTA, Font.PLAIN, 8, 2) + 3;
        }
        if (d.getConclusiones().isEmpty()) {
            Pincel.texto(g, "Sin conclusiones.", x, y, Pincel.Alinear.IZQUIERDA, GRIS, Font.PLAIN, 8.5f);
        }
    }
}
