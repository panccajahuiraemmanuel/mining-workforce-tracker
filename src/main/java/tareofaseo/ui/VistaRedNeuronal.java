package tareofaseo.ui;

import tareofaseo.ia.MetricasRed;
import tareofaseo.ia.PaqueteRed;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Dibujo animado (Java2D) de la red neuronal de faseo: capa de entrada, capa oculta ReLU y
 * capa de salida softmax con un nodo por faseo aprendido.
 *
 * <p>Antes de entrenar muestra la arquitectura en gris. Después de entrenar, cada nodo de salida
 * se ilumina según la probabilidad media que la red asigna a ese faseo en el corte, y los pulsos
 * que viajan por las conexiones representan la propagación hacia adelante.</p>
 *
 * <p>Por legibilidad solo se dibuja una muestra de las neuronas ocultas; el número real se indica
 * en la etiqueta de la capa.</p>
 */
public class VistaRedNeuronal extends JPanel {

    /** Grupos de características que la red recibe como entrada (ver EntrenadorRed). */
    private static final String[] ENTRADAS = {
        "Puesto", "Categoría", "Etiqueta", "Área", "Día", "Historial", "Faseo anterior", "Resto de la semana"
    };
    private static final int OCULTAS_DIBUJADAS = 12;
    private static final Color FONDO_A = new Color(0x0B1220);
    private static final Color FONDO_B = new Color(0x111C33);
    private static final Color AZUL = new Color(0x3B82F6);
    private static final Color CIAN = new Color(0x22D3EE);
    private static final Color VERDE = new Color(0x34D399);
    private static final Color APAGADO = new Color(0x334155);
    private static final Color TEXTO = new Color(0xE2E8F0);
    private static final Color TEXTO_SUAVE = new Color(0x94A3B8);

    /** Un pulso viajando por una conexión: de qué capa sale, nodo origen, nodo destino y avance 0..1. */
    private static final class Pulso {
        final int capa;
        final int desde;
        final int hasta;
        double avance;
        final double velocidad;

        Pulso(int capa, int desde, int hasta, double velocidad) {
            this.capa = capa;
            this.desde = desde;
            this.hasta = hasta;
            this.velocidad = velocidad;
        }
    }

    private final Timer reloj = new Timer(33, e -> avanzar());
    private final Random azar = new Random(7);
    private final List<Pulso> pulsos = new ArrayList<>();
    private List<String> clases = PanelRed.faseosDelCatalogo();
    private double[] salida = new double[clases.size()];
    private int nCaracteristicas;
    private int nOcultas = 64;
    private String precision = "";
    private boolean entrenada;
    private boolean entrenando;
    private double tiempo;

    public VistaRedNeuronal() {
        setPreferredSize(new Dimension(900, 330));
        setMinimumSize(new Dimension(500, 260));
        setOpaque(true);
    }

    /** Muestra la red entrenada (o la arquitectura vacía si {@code pk} es null). */
    public void mostrar(PaqueteRed pk, int ocultasConfiguradas) {
        entrenada = pk != null;
        if (pk == null) {
            nOcultas = ocultasConfiguradas;
            nCaracteristicas = 0;
            precision = "";
            clases = PanelRed.faseosDelCatalogo();
            salida = new double[clases.size()];
        } else {
            MetricasRed mt = pk.getMetricas();
            clases = pk.getClases();
            salida = pk.probabilidadMedia();
            nOcultas = mt.getOculta() > 0 ? mt.getOculta() : ocultasConfiguradas;
            nCaracteristicas = mt.getNCaracteristicas();
            double acc = mt.getAccConContexto();
            precision = Double.isNaN(acc) ? "" : String.format("Acierto %.1f%%", acc * 100);
        }
        pulsos.clear();
        repaint();
    }

    /** Acelera la animación mientras la red se entrena en segundo plano. */
    public void setEntrenando(boolean entrenando) {
        this.entrenando = entrenando;
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        reloj.start();
    }

    @Override
    public void removeNotify() {
        reloj.stop();
        super.removeNotify();
    }

    // ------------------------------------------------------------------ animación

    private void avanzar() {
        if (!isShowing()) {
            return;
        }
        tiempo += 0.033;
        int nuevos = entrenando ? 6 : (entrenada ? 2 : 1);
        for (int i = 0; i < nuevos && pulsos.size() < 160; i++) {
            pulsos.add(entrenada || entrenando ? pulsoGuiado() : new Pulso(0, azar.nextInt(ENTRADAS.length),
                    azar.nextInt(OCULTAS_DIBUJADAS), 0.012 + azar.nextDouble() * 0.01));
        }
        double factor = entrenando ? 2.2 : 1;
        pulsos.removeIf(p -> (p.avance += p.velocidad * factor) >= 1);
        repaint();
    }

    /** Pulso cuyo destino en la capa de salida se elige según la probabilidad media de cada faseo. */
    private Pulso pulsoGuiado() {
        int capa = azar.nextInt(2);
        double vel = 0.014 + azar.nextDouble() * 0.012;
        if (capa == 0) {
            return new Pulso(0, azar.nextInt(ENTRADAS.length), azar.nextInt(OCULTAS_DIBUJADAS), vel);
        }
        double r = azar.nextDouble();
        double suma = 0;
        int destino = salida.length - 1;
        for (int i = 0; i < salida.length; i++) {
            suma += salida[i];
            if (r <= suma) {
                destino = i;
                break;
            }
        }
        return new Pulso(1, azar.nextInt(OCULTAS_DIBUJADAS), Math.max(0, destino), vel);
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        g.setPaint(new GradientPaint(0, 0, FONDO_A, w, h, FONDO_B));
        g.fill(new RoundRectangle2D.Double(0, 0, w, h, 16, 16));

        int arriba = 54;
        int abajo = h - 22;
        double xEntrada = w * 0.20;
        double xOculta = w * 0.50;
        double xSalida = w * 0.76;
        Point2D[] pe = columna(xEntrada, ENTRADAS.length, arriba, abajo);
        Point2D[] po = columna(xOculta, OCULTAS_DIBUJADAS, arriba, abajo);
        Point2D[] ps = columna(xSalida, clases.size(), arriba, abajo);
        int ganador = indiceMayor(salida);

        dibujarConexiones(g, pe, po, null);
        dibujarConexiones(g, po, ps, entrenada ? salida : null);
        dibujarPulsos(g, pe, po, ps);

        for (int i = 0; i < pe.length; i++) {
            nodo(g, pe[i], 7, AZUL, 0.55 + 0.45 * Math.abs(Math.sin(tiempo * 1.3 + i)));
            texto(g, ENTRADAS[i], pe[i].getX() - 14, pe[i].getY(), true, TEXTO_SUAVE, Font.PLAIN, 12);
        }
        for (int j = 0; j < po.length; j++) {
            double act = Math.max(0, Math.sin(tiempo * (entrenando ? 4 : 1.6) + j * 1.7)); // ReLU: nunca negativa
            nodo(g, po[j], 6, CIAN, entrenada || entrenando ? 0.35 + 0.65 * act : 0.25);
        }
        int anchoEtiquetas = 0;
        for (String c : clases) {
            anchoEtiquetas = Math.max(anchoEtiquetas, ancho(g, c, true));
        }
        for (int c = 0; c < ps.length; c++) {
            double p = c < salida.length ? salida[c] : 0;
            boolean gana = entrenada && c == ganador;
            Color col = gana ? VERDE : AZUL;
            nodo(g, ps[c], gana ? 10 : 8, entrenada ? col : APAGADO, entrenada ? 0.35 + 0.65 * Math.sqrt(p) : 0.4);
            String etiqueta = clases.get(c);
            texto(g, etiqueta, ps[c].getX() + 16, ps[c].getY(), false, gana ? Color.WHITE : TEXTO, gana ? Font.BOLD : Font.PLAIN, 12);
            if (entrenada) {
                barra(g, ps[c].getX() + 16 + anchoEtiquetas + 12, ps[c].getY(), p, col, w);
            }
        }

        titulo(g, "Entrada", xEntrada, nCaracteristicas > 0 ? nCaracteristicas + " características" : ENTRADAS.length + " grupos de datos");
        titulo(g, "Capa oculta", xOculta, nOcultas + " neuronas · ReLU");
        titulo(g, "Salida", xSalida, entrenada ? clases.size() + " faseos · softmax" : "softmax");
        if (!entrenada) {
            aviso(g, entrenando ? "Entrenando la red…" : "Entrena la red para ver qué faseos predice", w, h);
        } else if (!precision.isEmpty()) {
            texto(g, precision, w - 16, h - 14, true, VERDE, Font.BOLD, 12);
        }
        g.dispose();
    }

    private static Point2D[] columna(double x, int n, int arriba, int abajo) {
        Point2D[] p = new Point2D[n];
        double paso = n > 1 ? (double) (abajo - arriba) / (n - 1) : 0;
        double y0 = n > 1 ? arriba : (arriba + abajo) / 2.0;
        if (n > 1 && paso > 34) { // centra columnas cortas en vez de estirarlas
            paso = 34;
            y0 = (arriba + abajo) / 2.0 - paso * (n - 1) / 2;
        }
        for (int i = 0; i < n; i++) {
            p[i] = new Point2D.Double(x, y0 + i * paso);
        }
        return p;
    }

    private void dibujarConexiones(Graphics2D g, Point2D[] a, Point2D[] b, double[] peso) {
        g.setStroke(new BasicStroke(0.8f));
        for (Point2D pa : a) {
            for (int j = 0; j < b.length; j++) {
                float alfa = peso == null ? 0.10f : (float) Math.min(0.55, 0.06 + peso[j] * 1.2);
                g.setColor(new Color(0.39f, 0.55f, 0.95f, alfa));
                g.drawLine((int) pa.getX(), (int) pa.getY(), (int) b[j].getX(), (int) b[j].getY());
            }
        }
    }

    private void dibujarPulsos(Graphics2D g, Point2D[] pe, Point2D[] po, Point2D[] ps) {
        for (Pulso p : pulsos) {
            Point2D[] origen = p.capa == 0 ? pe : po;
            Point2D[] destino = p.capa == 0 ? po : ps;
            if (p.desde >= origen.length || p.hasta >= destino.length) {
                continue;
            }
            Point2D a = origen[p.desde];
            Point2D b = destino[p.hasta];
            double x = a.getX() + (b.getX() - a.getX()) * p.avance;
            double y = a.getY() + (b.getY() - a.getY()) * p.avance;
            float alfa = (float) Math.sin(Math.PI * p.avance);
            g.setColor(new Color(0.4f, 0.85f, 1f, 0.85f * alfa));
            g.fill(new Ellipse2D.Double(x - 2.5, y - 2.5, 5, 5));
        }
    }

    private static void nodo(Graphics2D g, Point2D c, double r, Color color, double intensidad) {
        double halo = r * 2.6;
        Color fuerte = new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (110 * intensidad));
        g.setPaint(new RadialGradientPaint(c, (float) halo, new float[]{0f, 1f}, new Color[]{fuerte, new Color(0, 0, 0, 0)}));
        g.fill(new Ellipse2D.Double(c.getX() - halo, c.getY() - halo, halo * 2, halo * 2));
        g.setColor(mezclar(APAGADO, color, intensidad));
        g.fill(new Ellipse2D.Double(c.getX() - r, c.getY() - r, r * 2, r * 2));
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Ellipse2D.Double(c.getX() - r, c.getY() - r, r * 2, r * 2));
    }

    private static Color mezclar(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private static void texto(Graphics2D g, String s, double x, double y, boolean alinearDerecha, Color c, int estilo, int tam) {
        g.setFont(Tema.fuente(estilo, tam));
        FontMetrics fm = g.getFontMetrics();
        int px = (int) (alinearDerecha ? x - fm.stringWidth(s) : x);
        g.setColor(c);
        g.drawString(s, px, (int) (y + fm.getAscent() / 2.0 - 2));
    }

    private static int ancho(Graphics2D g, String s, boolean negrita) {
        return g.getFontMetrics(Tema.fuente(negrita ? Font.BOLD : Font.PLAIN, 12)).stringWidth(s);
    }

    private static void barra(Graphics2D g, double x, double y, double p, Color c, int limite) {
        double max = Math.max(30, Math.min(120, limite - x - 60));
        g.setColor(new Color(255, 255, 255, 25));
        g.fill(new RoundRectangle2D.Double(x, y - 4, max, 8, 8, 8));
        g.setColor(c);
        g.fill(new RoundRectangle2D.Double(x, y - 4, Math.max(3, max * p), 8, 8, 8));
        texto(g, String.format("%.0f%%", p * 100), x + max + 8, y, false, TEXTO_SUAVE, Font.PLAIN, 11);
    }

    private static void titulo(Graphics2D g, String nombre, double x, String detalle) {
        g.setFont(Tema.fuente(Font.BOLD, 13));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(TEXTO);
        g.drawString(nombre, (int) (x - fm.stringWidth(nombre) / 2.0), 20);
        g.setFont(Tema.fuente(Font.PLAIN, 11));
        fm = g.getFontMetrics();
        g.setColor(TEXTO_SUAVE);
        g.drawString(detalle, (int) (x - fm.stringWidth(detalle) / 2.0), 36);
    }

    private static void aviso(Graphics2D g, String s, int w, int h) {
        g.setFont(Tema.fuente(Font.BOLD, 12));
        FontMetrics fm = g.getFontMetrics();
        int ancho = fm.stringWidth(s) + 28;
        int x = w - ancho - 14;
        int y = h - 38;
        g.setColor(new Color(0x1E293B));
        g.fill(new RoundRectangle2D.Double(x, y, ancho, 26, 26, 26));
        g.setColor(CIAN);
        g.drawString(s, x + 14, y + 17);
    }

    private static int indiceMayor(double[] v) {
        int m = 0;
        for (int i = 1; i < v.length; i++) {
            if (v[i] > v[m]) {
                m = i;
            }
        }
        return m;
    }
}
