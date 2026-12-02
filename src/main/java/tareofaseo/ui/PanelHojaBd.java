package tareofaseo.ui;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.SpinnerNumberModel;

/** Pestaña «Hoja BD y Calendario Semanal»: semana de cada trabajador procesado y detalle fila por fila. */
public class PanelHojaBd extends PanelSeccion {

    private final JLabel tituloCal = new JLabel();
    private final TablaDatos calendario = new TablaDatos();
    private final JRadioButton soloMod = new JRadioButton("Solo celdas modificadas (amarillas)", true);
    private final JRadioButton rango = new JRadioButton("Rango de filas Excel");
    private final JRadioButton civil = new JRadioButton("Solo bloque civil modificado");
    private final JSpinner desde = new JSpinner(new SpinnerNumberModel(2, 2, Integer.MAX_VALUE, 10));
    private final JSpinner hasta = new JSpinner(new SpinnerNumberModel(200, 2, Integer.MAX_VALUE, 10));
    private final TablaDatos bd = new TablaDatos();
    private final JLabel nota = new JLabel(" ");
    private Set<Integer> naranja = Set.of();

    public PanelHojaBd(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        ButtonGroup g = new ButtonGroup();
        for (JRadioButton r : List.of(soloMod, rango, civil)) {
            g.add(r);
            r.addActionListener(e -> mostrarBd());
        }
        desde.addChangeListener(e -> mostrarBd());
        hasta.addChangeListener(e -> mostrarBd());
        JPanel cal = new JPanel(new BorderLayout());
        cal.add(tituloCal, BorderLayout.NORTH);
        cal.add(calendario.conScroll(), BorderLayout.CENTER);
        JPanel det = new JPanel(new BorderLayout());
        det.add(fila(new JLabel("<html><b>Hoja BD con celdas completadas</b></html>"), soloMod, civil, rango, desde, new JLabel("a"), hasta), BorderLayout.NORTH);
        det.add(bd.conScroll(), BorderLayout.CENTER);
        det.add(nota, BorderLayout.SOUTH);
        JSplitPane sp = new JSplitPane(JSplitPane.VERTICAL_SPLIT, cal, det);
        sp.setResizeWeight(0.45);
        add(sp, BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "Hoja BD y Calendario Semanal";
    }

    @Override
    public void refrescar() {
        ResultadoFaseo res = sesion.getResultado();
        if (res == null) {
            tituloCal.setText("<html><b>Calendario semanal por trabajador</b> · Fasea con la red neuronal para inspeccionar el resultado día por día.</html>");
            calendario.mostrar(Tabla.vacia());
            bd.mostrar(Tabla.vacia());
            return;
        }
        var cal = sesion.getCalendario();
        List<String> f = cal.fechas();
        tituloCal.setText("<html><b>Calendario semanal por trabajador" + (f.isEmpty() ? "" : " (" + f.get(0) + " al " + f.get(f.size() - 1) + ")")
                + "</b> · verifica la semana de cada trabajador procesado, su historial real y que SALTOS sea 0.</html>");
        calendario.mostrar(cal.tabla());
        naranja = sesion.filasInduccionCorregidas();
        int min = res.getCompletado().delCorte(sesion.getCorteTrabajo()).stream().mapToInt(RegistroTareo::getFilaExcel).min().orElse(2);
        int am = sesion.getTareo().getFilaMinAmarilla();
        desde.setValue(Math.max(min, am > 0 ? am : min));
        hasta.setValue((Integer) desde.getValue() + 200);
        mostrarBd();
    }

    private void mostrarBd() {
        ResultadoFaseo res = sesion.getResultado();
        if (res == null) {
            return;
        }
        BaseDatosTareo c = res.getCompletado();
        int a = (Integer) desde.getValue();
        int b = (Integer) hasta.getValue();
        List<RegistroTareo> sub = soloMod.isSelected() ? c.filtrar(RegistroTareo::isCeldaCompletada)
                : civil.isSelected() ? c.filtrar(r -> r.isCeldaCompletada() && Catalogo.FASEOS_CIVILES.contains(r.getFaseo()))
                : c.filtrar(r -> r.getFilaExcel() >= a && r.getFilaExcel() <= b);
        Tabla t = new Tabla();
        for (RegistroTareo r : sub) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("FILA_EXCEL", r.getFilaExcel());
            m.put("DNI", r.getDni());
            m.put("APELLIDOS Y NOMBRES", r.getNombre());
            m.put("PUESTO", r.getPuesto());
            m.put("AREA", r.getArea());
            m.put("FECHA", Fechas.formato(r.getFecha(), "dd/MM/yy", ""));
            m.put("FECHA CORTE", Fechas.formato(r.getCorte(), "dd/MM/yy", ""));
            m.put("ID FASEO MO", r.getIdFaseo());
            m.put("HH", r.getHh());
            m.put("COSTO", r.getCosto());
            m.put("RECURSO PPTO", r.getRecursoPpto());
            m.put("FASEO MO", r.getFaseo());
            m.put("SCORE_ANALITICO", r.getScoreAnalitico());
            m.put("EXPLICACION_NEURONA", r.getExplicacion());
            m.put("_amarilla", r.isCeldaCompletada());
            t.agregar(m);
        }
        Tabla vista = t.sinColumnas("_amarilla");
        bd.mostrar(vista);
        bd.setFondoFila((fila, col) -> {
            if (!"FASEO MO".equals(col) && !"ID FASEO MO".equals(col)) {
                return null;
            }
            Map<String, Object> f = t.getFilas().get(fila);
            if (naranja.contains((Integer) f.get("FILA_EXCEL"))) {
                return TablaDatos.NARANJA;
            }
            return Boolean.TRUE.equals(f.get("_amarilla")) ? TablaDatos.AMARILLO : null;
        });
        nota.setText(Texto.miles(t.tamanio()) + " filas en pantalla · 🟨 amarillo: completado/corregido · 🟧 naranja: era inducción en turno de mina y se corrigió");
    }
}
