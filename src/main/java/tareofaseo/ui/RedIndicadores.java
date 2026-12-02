package tareofaseo.ui;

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
 * Indicadores del asistente dibujados como una red neuronal (Java2D, animada).
 *
 * <p>Las neuronas de entrada son las fuentes de datos (BD, APU, historial, reglas, red entrenada);
 * pasan por dos capas ocultas y terminan en las neuronas de salida, que son los indicadores del
 * corte con su valor. Los pulsos que recorren las conexiones se aceleran cuando el asistente
 * está "pensando" una respuesta.</p>
 */
public class RedIndicadores extends JPanel {

    /** Neurona de entrada: nombre de la fuente de datos y si ya está disponible. */
    private static final class Entrada {
        final String nombre;
        boolean activa;

        Entrada(String nombre) {
            this.nombre = nombre;
        }
    }

    /** Neurona de salida: un indicador con su valor, su pista y su color. */
    private static final class Salida {
        final String nombre;
        String valor = "—";
        String pista = "";
        Color color;

        Salida(String nombre, Color color) {
            this.nombre = nombre;
            this.color = color;
        }
    }

    /** Pulso viajando entre dos capas (0: entrada→oculta1, 1: oculta1→oculta2, 2: oculta2→salida). */
    private static final class Pulso {
        final int tramo;
        final int desde;
        final int hasta;
        final double velocidad;
        double avance;

        Pulso(int tramo, int desde, int hasta, double velocidad) {
            this.tramo = tramo;
            this.desde = desde;
            this.hasta = hasta;
            this.velocidad = velocidad;
        }
    }

    private static final int OCULTA1 = 7;
    private static final int OCULTA2 = 6;
    private static final Color FONDO_A = new Color(0x0B1220);
    private static final Color FONDO_B = new Color(0x13213D);
    private static final Color AZUL = new Color(0x3B82F6);
    private static final Color CIAN = new Color(0x22D3EE);
    private static final Color APAGADO = new Color(0x334155);
    private static final Color TEXTO = new Color(0xE2E8F0);
    private static final Color TEXTO_SUAVE = new Color(0x94A3B8);

    private final List<Entrada> entradas = new ArrayList<>();
    private final List<Salida> salidas = new ArrayList<>();
    private final List<Pulso> pulsos = new ArrayList<>();
    private final Random azar = new Random(11);
    private final Timer reloj = new Timer(33, e -> avanzar());
    private boolean pensando;
    private double tiempo;

    public RedIndicadores() {
        setPreferredSize(new Dimension(900, 148));
        setMinimumSize(new Dimension(500, 150));
    }

    /** Agrega una neurona de entrada (fuente de datos). Devuelve su índice. */
    public int agregarEntrada(String nombre) {
        entradas.add(new Entrada(nombre));
        return entradas.size() - 1;
    }

    /** Agrega una neurona de salida (indicador). Devuelve su índice. */
    public int agregarSalida(String nombre, Color color) {
        salidas.add(new Salida(nombre, color));
        return salidas.size() - 1;
    }

    public void setEntradaActiva(int i, boolean activa) {
        entradas.get(i).activa = activa;
        repaint();
    }

    /** Valor, pista y color (null = color de acento por defecto) de un indicador. */
    public void setSalida(int i, String valor, String pista, Color color) {
        Salida s = salidas.get(i);
        s.valor = valor;
        s.pista = pista == null ? "" : pista;
        if (color != null) {
            s.color = color;
        }
        repaint();
    }

    /** Acelera los pulsos mientras el asistente calcula una respuesta. */
    public void setPensando(boolean pensando) {
        this.pensando = pensando;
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

    private boolean hayActivas() {
        return entradas.stream().anyMatch(e -> e.activa);
    }

    private void avanzar() {
        if (!isShowing()) {
            return;
        }
        tiempo += 0.033;
        int nuevos = pensando ? 5 : hayActivas() ? 2 : 0;
        for (int k = 0; k < nuevos && pulsos.size() < 140; k++) {
            int tramo = azar.nextInt(3);
            double v = 0.015 + azar.nextDouble() * 0.015;
            if (tramo == 0) {
                List<Integer> act = new ArrayList<>();
                for (int i = 0; i < entradas.size(); i++) {
                    if (entradas.get(i).activa) {
                        act.add(i);
                    }
                }
                if (act.isEmpty()) {
                    continue;
                }
                pulsos.add(new Pulso(0, act.get(azar.nextInt(act.size())), azar.nextInt(OCULTA1), v));
            } else if (tramo == 1) {
                pulsos.add(new Pulso(1, azar.nextInt(OCULTA1), azar.nextInt(OCULTA2), v));
            } else if (!salidas.isEmpty()) {
                pulsos.add(new Pulso(2, azar.nextInt(OCULTA2), azar.nextInt(salidas.size()), v));
            }
        }
        double f = pensando ? 2.3 : 1;
        pulsos.removeIf(p -> (p.avance += p.velocidad * f) >= 1);
        repaint();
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

        int arriba = 28;
        int abajo = h - 12;
        Point2D[] pe = columna(w * 0.13, entradas.size(), arriba, abajo, 24);
        Point2D[] p1 = columna(w * 0.30, OCULTA1, arriba, abajo, 18);
        Point2D[] p2 = columna(w * 0.44, OCULTA2, arriba, abajo, 18);
        Point2D[] ps = columna(w * 0.58, salidas.size(), arriba, abajo, 24);
        boolean viva = hayActivas();

        conexiones(g, pe, p1, viva);
        conexiones(g, p1, p2, viva);
        conexiones(g, p2, ps, viva);
        for (Pulso p : pulsos) {
            Point2D[] a = p.tramo == 0 ? pe : p.tramo == 1 ? p1 : p2;
            Point2D[] b = p.tramo == 0 ? p1 : p.tramo == 1 ? p2 : ps;
            if (p.desde >= a.length || p.hasta >= b.length) {
                continue;
            }
            double x = a[p.desde].getX() + (b[p.hasta].getX() - a[p.desde].getX()) * p.avance;
            double y = a[p.desde].getY() + (b[p.hasta].getY() - a[p.desde].getY()) * p.avance;
            g.setColor(new Color(0.4f, 0.85f, 1f, (float) (0.9 * Math.sin(Math.PI * p.avance))));
            g.fill(new Ellipse2D.Double(x - 2.5, y - 2.5, 5, 5));
        }

        for (int i = 0; i < pe.length; i++) {
            Entrada e = entradas.get(i);
            nodo(g, pe[i], 7, e.activa ? AZUL : APAGADO, e.activa ? 0.6 + 0.4 * Math.abs(Math.sin(tiempo * 1.4 + i)) : 0.3);
            texto(g, e.nombre, pe[i].getX() - 14, pe[i].getY(), true, e.activa ? TEXTO : TEXTO_SUAVE, Font.PLAIN, 12);
        }
        double rapidez = pensando ? 5 : 1.8;
        for (int j = 0; j < p1.length; j++) {
            nodo(g, p1[j], 5, CIAN, viva ? 0.3 + 0.7 * Math.max(0, Math.sin(tiempo * rapidez + j * 1.9)) : 0.2);
        }
        for (int j = 0; j < p2.length; j++) {
            nodo(g, p2[j], 5, CIAN, viva ? 0.3 + 0.7 * Math.max(0, Math.sin(tiempo * rapidez + j * 2.3 + 1)) : 0.2);
        }
        FontMetrics fmValor = g.getFontMetrics(Tema.fuente(Font.BOLD, 15));
        int anchoValor = 0;
        for (Salida s : salidas) {
            anchoValor = Math.max(anchoValor, fmValor.stringWidth(s.valor));
        }
        for (int c = 0; c < ps.length; c++) {
            Salida s = salidas.get(c);
            boolean conDato = !"—".equals(s.valor);
            nodo(g, ps[c], 9, conDato ? s.color : APAGADO, conDato ? 0.75 + 0.25 * Math.sin(tiempo * 2 + c) : 0.35);
            double x = ps[c].getX() + 20;
            texto(g, s.valor, x, ps[c].getY(), false, conDato ? brillo(s.color) : TEXTO_SUAVE, Font.BOLD, 15);
            x += anchoValor + 14;
            texto(g, s.nombre, x, ps[c].getY(), false, TEXTO, Font.BOLD, 12);
            int an = g.getFontMetrics(Tema.fuente(Font.BOLD, 12)).stringWidth(s.nombre);
            texto(g, s.pista, x + an + 10, ps[c].getY(), false, TEXTO_SUAVE, Font.PLAIN, 11);
        }
        cabecera(g, "Entradas", pe.length > 0 ? pe[0].getX() : 0);
        cabecera(g, "Capas ocultas", (p1.length > 0 ? p1[0].getX() + p2[0].getX() : 0) / 2);
        cabecera(g, "Salidas del asistente", ps.length > 0 ? ps[0].getX() + 60 : 0);
        if (pensando) {
            texto(g, "Pensando…", w - 16, 14, true, CIAN, Font.BOLD, 11);
        }
        g.dispose();
    }

    private static Point2D[] columna(double x, int n, int arriba, int abajo, double pasoMax) {
        Point2D[] p = new Point2D[n];
        double paso = n > 1 ? Math.min(pasoMax, (double) (abajo - arriba) / (n - 1)) : 0;
        double y0 = (arriba + abajo) / 2.0 - paso * (n - 1) / 2;
        for (int i = 0; i < n; i++) {
            p[i] = new Point2D.Double(x, y0 + i * paso);
        }
        return p;
    }

    private static void conexiones(Graphics2D g, Point2D[] a, Point2D[] b, boolean viva) {
        g.setStroke(new BasicStroke(0.8f));
        g.setColor(new Color(0.39f, 0.55f, 0.95f, viva ? 0.16f : 0.07f));
        for (Point2D pa : a) {
            for (Point2D pb : b) {
                g.drawLine((int) pa.getX(), (int) pa.getY(), (int) pb.getX(), (int) pb.getY());
            }
        }
    }

    private static void nodo(Graphics2D g, Point2D c, double r, Color color, double intensidad) {
        double halo = r * 2.6;
        g.setPaint(new RadialGradientPaint(c, (float) halo, new float[]{0f, 1f},
                new Color[]{new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (120 * intensidad)), new Color(0, 0, 0, 0)}));
        g.fill(new Ellipse2D.Double(c.getX() - halo, c.getY() - halo, halo * 2, halo * 2));
        g.setColor(mezclar(APAGADO, color, intensidad));
        g.fill(new Ellipse2D.Double(c.getX() - r, c.getY() - r, r * 2, r * 2));
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Ellipse2D.Double(c.getX() - r, c.getY() - r, r * 2, r * 2));
    }

    /** Versión más clara del color, para que el texto se lea sobre el fondo oscuro. */
    private static Color brillo(Color c) {
        return mezclar(c, Color.WHITE, 0.35);
    }

    private static Color mezclar(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private static void texto(Graphics2D g, String s, double x, double y, boolean derecha, Color c, int estilo, int tam) {
        g.setFont(Tema.fuente(estilo, tam));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(c);
        g.drawString(s, (int) (derecha ? x - fm.stringWidth(s) : x), (int) (y + fm.getAscent() / 2.0 - 2));
    }

    private static void cabecera(Graphics2D g, String s, double x) {
        g.setFont(Tema.fuente(Font.BOLD, 10));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(TEXTO_SUAVE);
        g.drawString(s.toUpperCase(), (int) (x - fm.stringWidth(s.toUpperCase()) / 2.0), 16);
    }
}
