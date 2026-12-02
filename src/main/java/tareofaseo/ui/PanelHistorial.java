package tareofaseo.ui;

import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.reportes.HistorialDiario;
import tareofaseo.reportes.VistaPersonaFecha;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.awt.Color;
import java.time.LocalDate;
import java.util.List;
import java.util.TreeSet;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/** Pestaña «📅 Historial día por día»: faseo de cada persona en cada fecha, con [ETIQUETA]. */
public class PanelHistorial extends PanelSeccion {

    private final JList<String> cortes = new JList<>();
    private final JTextField buscar = new JTextField(18);
    private final JComboBox<String> puesto = new JComboBox<>();
    private final TablaDatos tabla = new TablaDatos();
    private final JLabel resumen = new JLabel(" ");
    private boolean cargando;

    public PanelHistorial(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        cortes.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        cortes.setVisibleRowCount(3);
        cortes.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizar();
            }
        });
        buscar.addActionListener(e -> actualizar());
        puesto.addActionListener(e -> actualizar());
        tabla.setFondoExtra(PanelHistorial::colorCelda);
        add(fila(seccion("Historial día por día", "Qué faseo tuvo cada persona en cada fecha, con su turno o ubicación entre corchetes [ETIQUETA]."),
                new JLabel("Cortes"), new JScrollPane(cortes), etiquetado("Buscar DNI o nombre", buscar), etiquetado("Puesto", puesto)), BorderLayout.NORTH);
        add(tabla.conScroll(), BorderLayout.CENTER);
        add(resumen, BorderLayout.SOUTH);
    }

    @Override
    public String titulo() {
        return "📅 Historial día por día";
    }

    /** Colores de la matriz: ⟲ corregida (naranja), regla de etiqueta incumplida (naranja claro), vacío (rojo). */
    static Color colorCelda(String col, Object v) {
        if (!(v instanceof String s) || s.equals("—")) {
            return null;
        }
        if (s.startsWith("⟲")) {
            return TablaDatos.NARANJA;
        }
        String n = Texto.normalizar(s);
        if ((s.startsWith("Induccion") && ReglasEtiqueta.PATRON_TURNO_MINA.matcher(n).find() && !n.contains("ANTAUTA"))
                || (n.contains("[ANTAUTA") && !s.startsWith("Induccion"))) {
            return TablaDatos.NARANJA_SUAVE;
        }
        return null;
    }

    @Override
    public void refrescar() {
        if (!sesion.hayBaseDatos()) {
            return;
        }
        cargando = true;
        List<String> sel = cortes.getSelectedValuesList();
        List<LocalDate> cs = sesion.getBdVisible().cortes();
        cs.sort(null);
        String[] et = cs.stream().map(Fechas::corta).toArray(String[]::new);
        cortes.setListData(et);
        if (sel.isEmpty()) {
            cortes.setSelectionInterval(Math.max(0, et.length - 2), et.length - 1);
        } else {
            for (String s : sel) {
                int i = List.of(et).indexOf(s);
                if (i >= 0) {
                    cortes.addSelectionInterval(i, i);
                }
            }
        }
        Object p = puesto.getSelectedItem();
        puesto.removeAllItems();
        puesto.addItem("Todos");
        new TreeSet<>(sesion.getBdVisible().getRegistros().stream().map(r -> r.getPuesto()).filter(x -> x != null).toList()).forEach(puesto::addItem);
        puesto.setSelectedItem(p == null ? "Todos" : p);
        cargando = false;
        actualizar();
    }

    private void actualizar() {
        if (cargando || !sesion.hayBaseDatos()) {
            return;
        }
        List<LocalDate> sel = cortes.getSelectedValuesList().stream().map(Fechas::desdeTextoCorto).toList();
        VistaPersonaFecha.Resultado r = HistorialDiario.construir(sesion.getBdVisible(), sel, sesion.filasInduccionCorregidas());
        Tabla t = r.tabla();
        String q = Texto.normalizar(buscar.getText());
        if (!q.isEmpty()) {
            t = t.filtrar(f -> String.valueOf(f.get("DNI")).contains(q) || Texto.normalizar(f.get("APELLIDOS Y NOMBRES")).contains(q));
        }
        Object p = puesto.getSelectedItem();
        if (p != null && !"Todos".equals(p)) {
            t = t.filtrar(f -> p.equals(f.get("PUESTO")));
        }
        tabla.mostrar(t);
        long saltos = t.getFilas().stream().filter(f -> f.get("Saltos") instanceof Number n && n.doubleValue() > 0).count();
        resumen.setText("<html>" + Texto.miles(t.tamanio()) + " trabajadores · " + r.fechas().size() + " fechas · " + saltos
                + " con más de un faseo en el periodo · 🟧 naranja claro: incumple regla de etiqueta · 🟧 naranja fuerte con ⟲: ya corregida.</html>");
    }
}
