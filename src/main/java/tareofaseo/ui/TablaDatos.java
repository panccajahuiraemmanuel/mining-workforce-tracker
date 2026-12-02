package tareofaseo.ui;

import tareofaseo.modelo.Catalogo;
import tareofaseo.util.Tabla;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * JTable con el estilo del sistema: números con separador de miles, faseos con su color,
 * estados (✅ ❌ ⚠️ / OK / Revisar) resaltados y reglas de color adicionales por celda.
 */
public class TablaDatos extends JTable {

    public static final Color NARANJA = new Color(0xFF, 0xC0, 0x00);
    public static final Color NARANJA_SUAVE = new Color(0xFC, 0xD5, 0xB4);
    public static final Color AMARILLO = new Color(0xFF, 0xFF, 0x00);
    public static final Color ROJO_SUAVE = new Color(0xFE, 0xE2, 0xE2);
    public static final Color AMBAR_SUAVE = new Color(0xFE, 0xF3, 0xC7);

    /** Color de fondo opcional para (columna, valor); null = sin color. */
    private BiFunction<String, Object, Color> fondoExtra = (c, v) -> null;
    /** Color de fondo opcional por (fila del modelo, columna); tiene prioridad sobre fondoExtra. */
    private BiFunction<Integer, String, Color> fondoFila = (r, c) -> null;
    private final Map<String, Color> coloresFaseo = new HashMap<>();

    public TablaDatos() {
        setAutoResizeMode(AUTO_RESIZE_OFF);
        setFillsViewportHeight(true);
        setRowHeight(26);
        setShowVerticalLines(false);
        setGridColor(Tema.BORDE);
        setIntercellSpacing(new java.awt.Dimension(0, 1));
        setFont(Tema.fuente(Font.PLAIN, 13));
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setDefaultRenderer(new Cabecera());
        getTableHeader().setPreferredSize(new java.awt.Dimension(10, 32));
        Catalogo.COLOR_FASEO_TABLA.forEach((f, c) -> {
            coloresFaseo.put(f, Color.decode(c));
            coloresFaseo.put(f.replace("MO. ", ""), Color.decode(c));
        });
        setDefaultRenderer(Object.class, new Renderizador());
        setDefaultRenderer(Number.class, new Renderizador());
    }

    public void mostrar(Tabla t) {
        setModel(new ModeloTabla(t));
        ajustar();
    }

    public void mostrar(ModeloTabla m) {
        setModel(m);
        ajustar();
    }

    /** Muestra solo las filas que contienen el texto (sin distinguir mayúsculas); vacío = todas. */
    public void filtrar(String texto) {
        if (getRowSorter() instanceof TableRowSorter<?> rs) {
            @SuppressWarnings("unchecked")
            TableRowSorter<javax.swing.table.TableModel> sorter = (TableRowSorter<javax.swing.table.TableModel>) rs;
            sorter.setRowFilter(texto == null || texto.isBlank() ? null
                    : javax.swing.RowFilter.regexFilter("(?iu)" + java.util.regex.Pattern.quote(texto.trim())));
        }
    }

    private void ajustar() {
        setRowSorter(new TableRowSorter<>(getModel()));
        for (int c = 0; c < getColumnCount(); c++) {
            int ancho = Math.max(70, Math.min(360, getColumnName(c).length() * 8 + 30));
            for (int r = 0; r < Math.min(getRowCount(), 60); r++) {
                Object v = getValueAt(r, c);
                if (v != null) {
                    ancho = Math.max(ancho, Math.min(360, v.toString().length() * 8 + 26));
                }
            }
            getColumnModel().getColumn(c).setPreferredWidth(ancho);
        }
    }

    public void setFondoExtra(BiFunction<String, Object, Color> f) {
        this.fondoExtra = f == null ? (c, v) -> null : f;
        repaint();
    }

    public void setFondoFila(BiFunction<Integer, String, Color> f) {
        this.fondoFila = f == null ? (r, c) -> null : f;
        repaint();
    }

    public JScrollPane conScroll() {
        return new JScrollPane(this);
    }

    public ModeloTabla getModeloTabla() {
        return getModel() instanceof ModeloTabla m ? m : null;
    }

    /** Cabecera oscura con texto blanco en negrita. */
    private static final class Cabecera extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
            l.setBackground(Tema.CABECERA_TABLA);
            l.setForeground(Color.WHITE);
            l.setFont(Tema.fuente(Font.BOLD, 12));
            l.setHorizontalAlignment(SwingConstants.LEFT);
            l.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(0x334155)),
                    javax.swing.BorderFactory.createEmptyBorder(0, 8, 0, 8)));
            return l;
        }
    }

    private final class Renderizador extends DefaultTableCellRenderer {
        private final DecimalFormat entero = new DecimalFormat("#,##0");
        private final DecimalFormat decimal = new DecimalFormat("#,##0.00");

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int r, int c) {
            Object mostrado = v;
            if (v instanceof Double d) {
                mostrado = Double.isNaN(d) ? "—" : (d == Math.rint(d) && Math.abs(d) < 1e12 ? entero.format(d) : decimal.format(d));
            }
            if (mostrado instanceof String txt) {
                mostrado = Tema.textoVisible(txt);
            }
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, mostrado, sel, false, r, c);
            l.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 8, 0, 8));
            l.setHorizontalAlignment(v instanceof Number ? SwingConstants.RIGHT : SwingConstants.LEFT);
            l.setFont(l.getFont().deriveFont(Font.PLAIN));
            if (sel) {
                return l;
            }
            l.setBackground(r % 2 == 0 ? Tema.SUPERFICIE : Tema.FILA_ALTERNA);
            l.setForeground(Tema.TEXTO);
            String col = t.getColumnName(c);
            String s = v == null ? "" : v.toString();
            Color extra = fondoFila.apply(t.convertRowIndexToModel(r), col);
            if (extra == null) {
                extra = fondoExtra.apply(col, v);
            }
            if (extra != null) {
                l.setBackground(extra);
            } else if ("❌".equals(s) || "Revisar".equals(s) || "Cuadrilla muy distinta al APU".equals(s)) {
                l.setBackground(ROJO_SUAVE);
                l.setFont(l.getFont().deriveFont(Font.BOLD));
            } else if ("⚠️".equals(s)) {
                l.setBackground(AMBAR_SUAVE);
            } else if (s.startsWith("(vacío)")) {
                l.setBackground(ROJO_SUAVE);
            } else {
                for (Map.Entry<String, Color> e : coloresFaseo.entrySet()) {
                    if (s.startsWith(e.getKey())) {
                        l.setForeground(e.getValue());
                        l.setFont(l.getFont().deriveFont(Font.BOLD));
                        break;
                    }
                }
            }
            return l;
        }
    }
}
