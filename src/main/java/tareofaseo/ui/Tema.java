package tareofaseo.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.metal.MetalLookAndFeel;

/**
 * Tema visual del sistema centralizado: paleta de colores, tipografía, bordes y la instalación de los
 * componentes dibujados a medida ({@link BotonUI}, {@link PestanasUI}). Todo con Swing puro, sin librerías.
 */
public final class Tema {

    // Paleta (inspirada en Tailwind «slate» + azul de acento)
    // ---- Identidad del sistema: cambia aquí el nombre y se actualiza en toda la interfaz ----
    /** Nombre completo (barra de título de la ventana y cabecera). */
    public static final String NOMBRE_APP = "Sistema de Control de Tareo y Faseo de Mano de Obra";
    /** Línea pequeña bajo el nombre en la cabecera. */
    public static final String SUBTITULO = "Proyecto Final · Programación Orientada a Objetos";
    /** Letras del logotipo cuadrado de la cabecera. */
    public static final String INICIALES = "TF";
    /** Nombre corto para diálogos y pie de página. */
    public static final String NOMBRE_CORTO = "Control de Tareo y Faseo";

    public static final Color FONDO = new Color(0xF1F5F9);
    public static final Color SUPERFICIE = Color.WHITE;
    public static final Color BORDE = new Color(0xE2E8F0);
    public static final Color TEXTO = new Color(0x0F172A);
    public static final Color TEXTO_SUAVE = new Color(0x64748B);
    public static final Color PRIMARIO = new Color(0x2563EB);
    public static final Color PRIMARIO_OSCURO = new Color(0x1D4ED8);
    public static final Color PRIMARIO_SUAVE = new Color(0xDBEAFE);
    public static final Color NAVY = new Color(0x0F172A);
    public static final Color NAVY_2 = new Color(0x1E293B);
    public static final Color CABECERA_TABLA = new Color(0x1E293B);
    public static final Color FILA_ALTERNA = new Color(0xF8FAFC);
    public static final Color EXITO = new Color(0x059669);
    public static final Color ALERTA = new Color(0xD97706);
    public static final Color PELIGRO = new Color(0xDC2626);

    /** Clave de cliente que marca un botón como acción principal (azul). */
    public static final String PRIMARIO_KEY = "tareofaseo.primario";

    private static final String FAMILIA = elegirFamilia();

    private Tema() {
    }

    private static String elegirFamilia() {
        Set<String> disp = Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String f : new String[]{"Inter", "SF Pro Text", "Helvetica Neue", "Segoe UI", "Roboto", "Noto Sans", "Arial"}) {
            if (disp.contains(f)) {
                return f;
            }
        }
        return Font.SANS_SERIF;
    }

    public static Font fuente(int estilo, float tam) {
        return new Font(FAMILIA, estilo, Math.round(tam));
    }

    public static String familia() {
        return FAMILIA;
    }

    /** Instala el tema en todos los componentes Swing. Llamar antes de crear la ventana. */
    public static void aplicar() {
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception e) {
            // Metal siempre existe en el JDK
        }
        UIManager.put("ClassLoader", Tema.class.getClassLoader());
        FontUIResource normal = new FontUIResource(fuente(Font.PLAIN, 13));
        for (Object k : UIManager.getLookAndFeelDefaults().keySet().toArray()) {
            if (k.toString().endsWith(".font")) {
                UIManager.put(k, normal);
            }
        }
        UIManager.put("ButtonUI", BotonUI.class.getName());
        UIManager.put("TabbedPaneUI", PestanasUI.class.getName());

        color("Panel.background", FONDO);
        color("Viewport.background", SUPERFICIE);
        color("Label.foreground", TEXTO);
        color("OptionPane.background", SUPERFICIE);
        color("CheckBox.background", FONDO);
        color("RadioButton.background", FONDO);
        color("CheckBox.foreground", TEXTO);
        color("RadioButton.foreground", TEXTO);
        color("TabbedPane.background", FONDO);
        color("TabbedPane.contentAreaColor", FONDO);
        color("Table.background", SUPERFICIE);
        color("Table.foreground", TEXTO);
        color("Table.gridColor", BORDE);
        color("Table.selectionBackground", PRIMARIO_SUAVE);
        color("Table.selectionForeground", TEXTO);
        color("List.selectionBackground", PRIMARIO_SUAVE);
        color("List.selectionForeground", TEXTO);
        color("ComboBox.background", SUPERFICIE);
        color("ComboBox.selectionBackground", PRIMARIO_SUAVE);
        color("ComboBox.selectionForeground", TEXTO);
        color("TextField.background", SUPERFICIE);
        color("FormattedTextField.background", SUPERFICIE);
        color("TextField.selectionBackground", PRIMARIO_SUAVE);
        color("ProgressBar.foreground", PRIMARIO);
        color("ProgressBar.background", BORDE);
        color("SplitPane.background", FONDO);
        color("ScrollBar.thumb", new Color(0xCBD5E1));
        color("ScrollBar.track", FONDO);
        color("ToolTip.background", NAVY);
        color("ToolTip.foreground", Color.WHITE);
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("SplitPane.dividerSize", 6);
        UIManager.put("SplitPaneDivider.border", BorderFactory.createEmptyBorder());
        UIManager.put("SplitPane.border", BorderFactory.createEmptyBorder());
        UIManager.put("ScrollPane.border", BorderFactory.createLineBorder(BORDE));
        Border campo = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xCBD5E1)),
                BorderFactory.createEmptyBorder(3, 6, 3, 6));
        UIManager.put("TextField.border", campo);
        UIManager.put("FormattedTextField.border", campo);
        UIManager.put("Spinner.border", BorderFactory.createLineBorder(new Color(0xCBD5E1)));
        UIManager.put("ComboBox.border", BorderFactory.createLineBorder(new Color(0xCBD5E1)));
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(6, 8, 6, 8));
        UIManager.put("Table.focusCellHighlightBorder", BorderFactory.createEmptyBorder(0, 6, 0, 6));
    }

    private static void color(String k, Color c) {
        UIManager.put(k, new ColorUIResource(c));
    }

    /** Marca un botón como acción principal (azul, texto blanco). */
    public static <T extends AbstractButton> T primario(T b) {
        b.putClientProperty(PRIMARIO_KEY, Boolean.TRUE);
        return b;
    }

    /** Tarjeta blanca con borde suave y margen interior. */
    public static <T extends JComponent> T tarjeta(T c, int margen) {
        c.setOpaque(true);
        c.setBackground(SUPERFICIE);
        c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(margen, margen + 4, margen, margen + 4)));
        return c;
    }

    /** Color en formato #RRGGBB para usar dentro de HTML. */
    public static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    /**
     * Sustituye los emoji de colores (que Swing no sabe pintar y salen como "▯")
     * por símbolos simples. Solo afecta a lo que se muestra; los datos no cambian.
     */
    public static String textoVisible(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        String t = s.replace("\uFE0F", "");
        switch (t.trim()) {
            case "\u2705", "\u2714": return "OK";
            case "\u274C": return "Falla";
            case "\u26A0": return "Alerta";
            default: break;
        }
        return t.replace("\u2705", "OK")
                .replace("\u274C", "Falla")
                .replace("\uD83D\uDFE7 ", "").replace("\uD83D\uDFE7", "")  // 🟧
                .replace("\uD83D\uDFE8 ", "").replace("\uD83D\uDFE8", "")  // 🟨
                .replace("\uD83D\uDCC5 ", "").replace("\uD83D\uDCC5", ""); // 📅
    }
}
