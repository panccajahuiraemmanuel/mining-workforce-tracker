package tareofaseo.ui;

import tareofaseo.analisis.ResumenOficial;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

/** Pestaña «Resumen (estilo Excel)»: tabla dinámica con filtros, subtotales por corte y variación contra el corte anterior. */
public class PanelResumenExcel extends PanelSeccion {

    private final JList<String> cortes = new JList<>();
    private final JList<String> faseos = new JList<>();
    private final JList<String> recursos = new JList<>();
    private final JCheckBox civil = new JCheckBox("Resaltar bloque civil (107, 109, 110)");
    private final JCheckBox subtotales = new JCheckBox("Mostrar subtotal por cada FECHA CORTE", true);
    private final JCheckBox amarillos = new JCheckBox("Mostrar columna Completados (Amarillos)");
    private final JLabel totales = new JLabel(" ");
    private final TablaDatos tabla = new TablaDatos();
    private final TablaDatos variacion = new TablaDatos();
    private boolean cargando;

    public PanelResumenExcel(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        for (JList<String> l : List.of(cortes, faseos, recursos)) {
            l.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
            l.setVisibleRowCount(4);
            l.addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    actualizar();
                }
            });
        }
        for (JCheckBox c : List.of(civil, subtotales, amarillos)) {
            c.addActionListener(e -> actualizar());
        }
        tabla.setFondoExtra((c, val) -> {
            Object f = val;
            if ("FASEO MO".equals(c) && civil.isSelected() && f instanceof String s && Catalogo.FASEOS_CIVILES.contains(s)) {
                return new java.awt.Color(0xE2, 0xEF, 0xDA);
            }
            return null;
        });
        JPanel norte = new JPanel(new BorderLayout());
        norte.add(seccion("Resumen oficial (formato Excel)", "Igual a tu hoja Resumen, con filtros dinámicos y comparativa contra el corte anterior. "
                + "Fasea con la red neuronal para generarlo; en la lista vacía = todos."), BorderLayout.NORTH);
        norte.add(fila(new JLabel("FECHA CORTE"), new JScrollPane(cortes), new JLabel("FASEO MO"), new JScrollPane(faseos),
                new JLabel("RECURSO PPTO"), new JScrollPane(recursos)), BorderLayout.CENTER);
        norte.add(fila(civil, subtotales, amarillos, totales), BorderLayout.SOUTH);
        add(norte, BorderLayout.NORTH);
        javax.swing.JSplitPane sp = new javax.swing.JSplitPane(javax.swing.JSplitPane.VERTICAL_SPLIT, tabla.conScroll(), variacion.conScroll());
        sp.setResizeWeight(0.7);
        add(sp, BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "Resumen (estilo Excel)";
    }

    @Override
    public void refrescar() {
        ResultadoFaseo res = sesion.getResultado();
        cargando = true;
        if (res == null) {
            cortes.setListData(new String[0]);
            faseos.setListData(new String[0]);
            recursos.setListData(new String[0]);
            tabla.mostrar(Tabla.vacia());
            variacion.mostrar(Tabla.vacia());
            totales.setText("Sin resultados aún.");
            cargando = false;
            return;
        }
        List<FilaResumen> todos = res.getResumenTodos();
        String[] cs = todos.stream().map(FilaResumen::corte).distinct().sorted().map(Fechas::corta).toArray(String[]::new);
        cortes.setListData(cs);
        if (cs.length > 0) {
            cortes.setSelectionInterval(Math.max(0, cs.length - 2), cs.length - 1);
        }
        faseos.setListData(todos.stream().sorted((a, b) -> Integer.compare(a.idFaseo(), b.idFaseo())).map(FilaResumen::faseo).distinct().toArray(String[]::new));
        recursos.setListData(new TreeSet<>(todos.stream().map(FilaResumen::recurso).filter(x -> x != null).toList()).toArray(String[]::new));
        variacion.mostrar(res.getComparativaCortes());
        cargando = false;
        actualizar();
    }

    private void actualizar() {
        ResultadoFaseo res = sesion.getResultado();
        if (cargando || res == null) {
            return;
        }
        Set<String> sc = Set.copyOf(cortes.getSelectedValuesList());
        Set<String> sf = Set.copyOf(faseos.getSelectedValuesList());
        Set<String> sr = Set.copyOf(recursos.getSelectedValuesList());
        List<FilaResumen> fil = new ArrayList<>(res.getResumenTodos().stream()
                .filter(f -> sc.isEmpty() || sc.contains(Fechas.corta(f.corte())))
                .filter(f -> sf.isEmpty() || sf.contains(f.faseo()))
                .filter(f -> sr.isEmpty() || sr.contains(f.recurso())).toList());
        fil.sort((a, b) -> {
            int c = a.corte().compareTo(b.corte());
            c = c != 0 ? c : Integer.compare(a.idFaseo(), b.idFaseo());
            return c != 0 ? c : Integer.compare(a.idRecurso(), b.idRecurso());
        });
        Tabla base = ResumenOficial.comoTabla(fil, amarillos.isSelected());
        Tabla t = new Tabla(base.getColumnas());
        LocalDate actual = null;
        double hh = 0;
        double co = 0;
        for (int i = 0; i < fil.size(); i++) {
            FilaResumen f = fil.get(i);
            if (subtotales.isSelected() && actual != null && !actual.equals(f.corte())) {
                t.agregar(subtotal(actual, hh, co));
                hh = 0;
                co = 0;
            }
            actual = f.corte();
            hh += f.hh();
            co += f.costo();
            t.agregar(base.getFilas().get(i));
        }
        if (subtotales.isSelected() && actual != null) {
            t.agregar(subtotal(actual, hh, co));
        }
        tabla.mostrar(t);
        Tabla ult = res.getResumenUltimo();
        String uc = sesion.getTareo().getUltimoCorteTexto();
        totales.setText("<html>Total corte " + uc + ": <b>" + Texto.miles(ult.sumar("Suma de HH"), 2) + " HH</b> · Costo: <b>$ "
                + Texto.miles(ult.sumar("Suma de COSTO"), 2) + "</b> · Total filtrado: <b>"
                + Texto.miles(fil.stream().mapToDouble(FilaResumen::hh).sum(), 2) + " HH</b></html>");
    }

    private static Map<String, Object> subtotal(LocalDate c, double hh, double co) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("FECHA CORTE", "Total " + Fechas.corta(c));
        m.put("Suma de HH", hh);
        m.put("Suma de COSTO", co);
        return m;
    }
}
