package tareofaseo.ui.dashboard;

import tareofaseo.ui.Tema;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Utilidades de dibujo compartidas por las láminas del dashboard: texto alineado, recorte con «…»,
 * párrafos con salto de línea, píldoras, colores y números cortos. Clase de utilidad sin estado.
 */
public final class Pincel {

    /** Alineaciones horizontales del texto. */
    public enum Alinear { IZQUIERDA, CENTRO, DERECHA }

    private Pincel() {
    }

    public static void suavizar(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    /** Escribe {@code s} con la línea base en {@code y}. Devuelve el ancho dibujado. */
    public static int texto(Graphics2D g, String s, double x, double y, Alinear a, Color c, int estilo, float tam) {
        g.setFont(Tema.fuente(estilo, tam));
        FontMetrics fm = g.getFontMetrics();
        int ancho = fm.stringWidth(s);
        double px = switch (a) {
            case IZQUIERDA -> x;
            case CENTRO -> x - ancho / 2.0;
            case DERECHA -> x - ancho;
        };
        g.setColor(c);
        g.drawString(s, (float) px, (float) y);
        return ancho;
    }

    /** Como {@link #texto} pero recortando con «…» para que no pase de {@code max} píxeles. */
    public static void textoRecortado(Graphics2D g, String s, double x, double y, double max, Alinear a, Color c, int estilo, float tam) {
        g.setFont(Tema.fuente(estilo, tam));
        texto(g, recortar(g, s, (int) max), x, y, a, c, estilo, tam);
    }

    public static String recortar(Graphics2D g, String s, int ancho) {
        if (s == null) {
            return "";
        }
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) <= ancho) {
            return s;
        }
        String t = s;
        while (t.length() > 1 && fm.stringWidth(t + "…") > ancho) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "…";
    }

    /** Párrafo con saltos de línea automáticos; devuelve la y de la línea siguiente. */
    public static double parrafo(Graphics2D g, String s, double x, double y, double ancho, Color c, int estilo, float tam, int maxLineas) {
        g.setFont(Tema.fuente(estilo, tam));
        FontMetrics fm = g.getFontMetrics();
        List<String> lineas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String palabra : (s == null ? "" : s).split("\\s+")) {
            String prueba = actual.isEmpty() ? palabra : actual + " " + palabra;
            if (fm.stringWidth(prueba) > ancho && !actual.isEmpty()) {
                lineas.add(actual.toString());
                actual = new StringBuilder(palabra);
            } else {
                actual = new StringBuilder(prueba);
            }
        }
        if (!actual.isEmpty()) {
            lineas.add(actual.toString());
        }
        double alto = fm.getHeight() * 1.05;
        g.setColor(c);
        for (int i = 0; i < Math.min(maxLineas, lineas.size()); i++) {
            String l = lineas.get(i);
            if (i == maxLineas - 1 && lineas.size() > maxLineas) {
                l = recortar(g, l + " …", (int) ancho);
            }
            g.drawString(l, (float) x, (float) y);
            y += alto;
        }
        return y;
    }

    /** Rectángulo redondeado relleno (y con borde si {@code borde} no es null). */
    public static void caja(Graphics2D g, double x, double y, double w, double h, double radio, Color relleno, Color borde) {
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, radio, radio);
        if (relleno != null) {
            g.setColor(relleno);
            g.fill(r);
        }
        if (borde != null) {
            g.setColor(borde);
            g.draw(r);
        }
    }

    /** Píldora con texto centrado (estado, código de faseo, semáforo). Devuelve su ancho. */
    public static int pildora(Graphics2D g, String s, double x, double yCentro, Color fondo, Color texto, float tam) {
        g.setFont(Tema.fuente(java.awt.Font.BOLD, tam));
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(s) + (int) (tam * 1.4);
        int h = (int) (tam * 1.9);
        caja(g, x, yCentro - h / 2.0, w, h, h, fondo, null);
        g.setColor(texto);
        g.drawString(s, (float) (x + (w - fm.stringWidth(s)) / 2.0), (float) (yCentro + fm.getAscent() / 2.0 - 1.5));
        return w;
    }

    /** Color desde un RGB hexadecimal sin «#». */
    public static Color color(String rgb) {
        try {
            return new Color(Integer.parseInt(rgb.replace("#", ""), 16));
        } catch (RuntimeException e) {
            return new Color(0x94A3B8);
        }
    }

    public static Color alfa(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    /** Mezcla lineal: t=0 devuelve {@code a}, t=1 devuelve {@code b}. */
    public static Color mezclar(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** 1,234 · 12.5k · 0.9 */
    public static String corto(double v) {
        if (Double.isNaN(v)) {
            return "—";
        }
        if (Math.abs(v) >= 10000) {
            return String.format("%.1fk", v / 1000);
        }
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.format("%,d", (long) Math.rint(v));
        }
        return String.format("%,.1f", v);
    }

    public static String pct(double fraccion, int decimales) {
        return Double.isNaN(fraccion) ? "—" : String.format("%." + decimales + "f%%", fraccion * 100);
    }

    /** Valor «redondo» para el máximo de un eje. */
    public static double techo(double max) {
        if (max <= 0) {
            return 1;
        }
        double p = Math.pow(10, Math.floor(Math.log10(max)));
        for (double m : new double[]{1, 2, 2.5, 5, 10}) {
            if (m * p >= max) {
                return m * p;
            }
        }
        return 10 * p;
    }

    /** «MO. Concreto» → «Concreto» (más corto para ejes y tarjetas). */
    public static String sinPrefijo(String faseo) {
        return faseo == null ? "" : faseo.replaceFirst("^MO\\.\\s*", "");
    }
}
