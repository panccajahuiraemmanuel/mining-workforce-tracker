package tareofaseo.ui;

import tareofaseo.util.Tabla;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.table.AbstractTableModel;

/**
 * Adaptador de {@link Tabla} a JTable. Opcionalmente agrega una primera columna de casillas
 * («Aplicar») editable, que reemplaza al st.data_editor de Streamlit.
 */
public class ModeloTabla extends AbstractTableModel {

    private final List<String> columnas;
    private final List<Map<String, Object>> filas;
    private final String columnaCasilla;
    private final List<Boolean> marcas;

    public ModeloTabla(Tabla t) {
        this(t, null, null);
    }

    public ModeloTabla(Tabla t, String columnaCasilla, List<Boolean> marcasIniciales) {
        Tabla tabla = t == null ? Tabla.vacia() : t;
        this.columnas = new ArrayList<>(tabla.getColumnas());
        this.filas = tabla.getFilas();
        this.columnaCasilla = columnaCasilla;
        this.marcas = new ArrayList<>();
        if (columnaCasilla != null) {
            for (int i = 0; i < filas.size(); i++) {
                marcas.add(marcasIniciales != null && i < marcasIniciales.size() && marcasIniciales.get(i));
            }
        }
    }

    private int desfase() {
        return columnaCasilla == null ? 0 : 1;
    }

    @Override
    public int getRowCount() {
        return filas.size();
    }

    @Override
    public int getColumnCount() {
        return columnas.size() + desfase();
    }

    @Override
    public String getColumnName(int c) {
        return c < desfase() ? columnaCasilla : columnas.get(c - desfase());
    }

    @Override
    public Class<?> getColumnClass(int c) {
        if (c < desfase()) {
            return Boolean.class;
        }
        String col = columnas.get(c - desfase());
        for (Map<String, Object> f : filas) {
            Object v = f.get(col);
            if (v != null) {
                return v instanceof Number ? Number.class : Object.class;
            }
        }
        return Object.class;
    }

    @Override
    public Object getValueAt(int r, int c) {
        if (c < desfase()) {
            return marcas.get(r);
        }
        return filas.get(r).get(columnas.get(c - desfase()));
    }

    @Override
    public boolean isCellEditable(int r, int c) {
        return c < desfase();
    }

    @Override
    public void setValueAt(Object v, int r, int c) {
        if (c < desfase()) {
            marcas.set(r, Boolean.TRUE.equals(v));
            fireTableCellUpdated(r, c);
        }
    }

    public boolean isMarcada(int r) {
        return columnaCasilla != null && marcas.get(r);
    }

    public Map<String, Object> getFila(int r) {
        return filas.get(r);
    }
}
