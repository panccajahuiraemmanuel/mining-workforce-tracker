package tareofaseo.ui;

import tareofaseo.auditoria.AuditorSemanal;
import tareofaseo.auditoria.PropuestaCorreccion;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.Mensaje;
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
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.ListSelectionModel;

/** Pestaña «🔎 Auditoría semanal»: hallazgos por corte, composición de cuadrilla y propuestas con casilla «Aplicar». */
public class PanelAuditoria extends PanelSeccion {

    private static final List<String> COLUMNAS = List.of("Clase", "Corte", "Tipo", "FECHA", "DNI", "APELLIDOS Y NOMBRES", "PUESTO", "RECURSO PPTO",
            "ETIQUETA", "FAMILIA OFICIO", "MOV. TIERRAS", "HH", "FASEO ACTUAL", "FASEO PROPUESTO", "CONFIANZA", "% PUESTO EN PROPUESTO",
            "% ETIQUETA EN PROPUESTO", "% RED EN PROPUESTO", "VALIDACIÓN", "JUSTIFICACIÓN", "SEMANA DEL TRABAJADOR", "AREA", "FILA_EXCEL");

    private final JList<String> cortes = new JList<>();
    private final JSpinner jornada = numero(10, 8, 12, 1);
    private final JCheckBox encadenar = new JCheckBox("Encadenar semanas", true);
    private final JCheckBox usarRed = new JCheckBox("Usar red neuronal", true);
    private final VistaMensajes hallazgos = new VistaMensajes();
    private final JComboBox<String> cmbMatriz = new JComboBox<>();
    private final TablaDatos matriz = new TablaDatos();
    private final JComboBox<String> filtroTipo = new JComboBox<>();
    private final TablaDatos propuestas = new TablaDatos();
    private final JLabel resumen = new JLabel(" ");
    private final JButton aplicar = new JButton("Aplicar correcciones seleccionadas");
    private List<PropuestaCorreccion> visibles = List.of();

    public PanelAuditoria(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        cortes.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        cortes.setVisibleRowCount(3);
        encadenar.setToolTipText("Aplica en borrador lo seguro del corte más antiguo antes de auditar el siguiente.");
        usarRed.setToolTipText("Entrena una red por corte (con sus semanas previas) y la usa como segunda opinión.");
        JButton analizar = new JButton("Analizar cortes");
        analizar.addActionListener(e -> analizar());
        cmbMatriz.addActionListener(e -> mostrarMatriz());
        filtroTipo.addActionListener(e -> mostrarPropuestas());
        Tema.primario(aplicar);
        Tema.primario(analizar);
        aplicar.addActionListener(e -> aplicarSeleccion());
        propuestas.setFondoExtra((c, val) -> "FASEO PROPUESTO".equals(c) ? new java.awt.Color(0xDC, 0xFC, 0xE7)
                : "FASEO ACTUAL".equals(c) ? TablaDatos.ROJO_SUAVE : null);
        matriz.setFondoExtra((c, val) -> Catalogo.CATEGORIAS.contains(c) && val instanceof String s && s.startsWith("0  (normal")
                && !s.contains("normal —") && presencia(s) >= Catalogo.PRESENCIA_MIN_FALTANTE * 100 ? TablaDatos.ROJO_SUAVE : null);

        JPanel norte = new JPanel(new BorderLayout());
        norte.add(seccion("Auditoría semanal analítica", "Compara cada semana con sus semanas previas: composición de cuadrilla (Capataz, Operario, Oficial, Peón), "
                + "oficios, celdas vacías, días sueltos y falsas inducciones. Solo propone cambios donde encuentra evidencia de error."), BorderLayout.NORTH);
        norte.add(fila(new JLabel("Cortes a auditar"), new JScrollPane(cortes), etiquetado("Jornada (HH)", jornada), encadenar, usarRed, analizar), BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);

        JPanel comp = new JPanel(new BorderLayout());
        comp.add(fila(new JLabel("Composición de cuadrilla del corte"), cmbMatriz,
                nota("HH esta semana (mediana normal · % de semanas previas con esa categoría). En rojo: categoría ausente que normalmente sí está.")), BorderLayout.NORTH);
        comp.add(matriz.conScroll(), BorderLayout.CENTER);
        JSplitPane arriba = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(hallazgos), comp);
        arriba.setResizeWeight(0.45);
        JPanel abajo = new JPanel(new BorderLayout());
        abajo.add(fila(new JLabel("<html><b>Propuestas de corrección</b></html>"), etiquetado("Tipo", filtroTipo), resumen), BorderLayout.NORTH);
        abajo.add(propuestas.conScroll(), BorderLayout.CENTER);
        abajo.add(fila(aplicar), BorderLayout.SOUTH);
        JSplitPane todo = new JSplitPane(JSplitPane.VERTICAL_SPLIT, arriba, abajo);
        todo.setResizeWeight(0.4);
        add(todo, BorderLayout.CENTER);
    }

    private static double presencia(String s) {
        try {
            String[] p = s.split("·");
            return Double.parseDouble(p[p.length - 1].replace("%", "").replace(")", "").trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @Override
    public String titulo() {
        return "🔎 Auditoría semanal";
    }

    @Override
    public void refrescar() {
        if (!sesion.hayBaseDatos()) {
            return;
        }
        List<String> sel = cortes.getSelectedValuesList();
        List<LocalDate> cs = sesion.getBd().cortes();
        cs.sort(null);
        String[] et = cs.stream().map(Fechas::corta).toArray(String[]::new);
        cortes.setListData(et);
        List<String> def = sel.isEmpty() ? sesion.getResumenExcel().stream().map(FilaResumen::corte).distinct().sorted().map(Fechas::corta).toList() : sel;
        for (String s : def) {
            int i = List.of(et).indexOf(s);
            if (i >= 0) {
                cortes.addSelectionInterval(i, i);
            }
        }
        if (cortes.isSelectionEmpty() && et.length > 0) {
            cortes.setSelectionInterval(Math.max(0, et.length - 2), et.length - 1);
        }
        jornada.setValue(sesion.jornadaPorDefecto());
        mostrarAuditoria();
    }

    private void analizar() {
        List<LocalDate> sel = cortes.getSelectedValuesList().stream().map(Fechas::desdeTextoCorto).toList();
        if (sel.isEmpty()) {
            return;
        }
        double j = valor(jornada);
        enSegundoPlano("Comparando cada semana con su historial…", () -> sesion.auditar(sel, j, encadenar.isSelected(), usarRed.isSelected()),
                r -> mostrarAuditoria());
    }

    private void mostrarAuditoria() {
        AuditorSemanal.Resultado aud = sesion.getAuditoria();
        cmbMatriz.removeAllItems();
        filtroTipo.removeAllItems();
        if (aud == null) {
            hallazgos.mostrar("Hallazgos", List.of(Mensaje.info("Elige los cortes y pulsa «Analizar cortes».", "")));
            matriz.mostrar(Tabla.vacia());
            propuestas.mostrar(Tabla.vacia());
            aplicar.setEnabled(false);
            return;
        }
        List<Mensaje> m = new ArrayList<>();
        Map<String, Integer> previa = sesion.getSaludPrevia();
        aud.cortes().forEach((c, v) -> {
            m.add(Mensaje.info("<b>Corte " + c + "</b> · salud <b>" + v.salud() + "/100</b>" + (previa.containsKey(c) ? " (antes " + previa.get(c) + ")" : "")
                    + " · " + v.propuestas().size() + " propuestas", ""));
            m.addAll(v.hallazgos());
            cmbMatriz.addItem(c);
        });
        hallazgos.mostrar("Hallazgos", m);
        filtroTipo.addItem("Todos");
        new TreeSet<>(aud.propuestas().stream().map(PropuestaCorreccion::getTipo).toList()).forEach(filtroTipo::addItem);
        mostrarMatriz();
        mostrarPropuestas();
    }

    private void mostrarMatriz() {
        AuditorSemanal.Resultado aud = sesion.getAuditoria();
        Object c = cmbMatriz.getSelectedItem();
        if (aud == null || c == null || !aud.cortes().containsKey(c)) {
            return;
        }
        matriz.mostrar(aud.cortes().get(c).matriz().vista());
    }

    private void mostrarPropuestas() {
        AuditorSemanal.Resultado aud = sesion.getAuditoria();
        if (aud == null) {
            return;
        }
        Object tipo = filtroTipo.getSelectedItem();
        visibles = aud.propuestas().stream().filter(p -> tipo == null || "Todos".equals(tipo) || tipo.equals(p.getTipo())).toList();
        Tabla t = new Tabla(COLUMNAS);
        for (PropuestaCorreccion p : visibles) {
            Map<String, Object> f = new LinkedHashMap<>();
            for (String c : COLUMNAS) {
                f.put(c, "Clase".equals(c) ? p.getClase() : p.get(c));
            }
            t.agregar(f);
        }
        List<Boolean> marcas = visibles.stream().map(PropuestaCorreccion::isAplicar).toList();
        ModeloTabla modelo = new ModeloTabla(t, "Aplicar", marcas);
        modelo.addTableModelListener(e -> contarSeleccion());
        propuestas.mostrar(modelo);
        contarSeleccion();
        Map<String, Long> tipos = aud.propuestas().stream().collect(Collectors.groupingBy(PropuestaCorreccion::getTipo, Collectors.counting()));
        resumen.setText("<html>" + tipos.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining(" · "))
                + (sesion.isPoliticaEstricta() ? " — política estricta: solo vienen marcadas las celdas vacías y las reglas ANTAUTA/MINA."
                : " — marcadas por defecto las de confianza ≥ " + Texto.fijo(Catalogo.UMBRAL_CONFIANZA_REVISION, 0) + ".") + "</html>");
    }

    private List<PropuestaCorreccion> seleccion() {
        ModeloTabla m = propuestas.getModeloTabla();
        List<PropuestaCorreccion> sel = new ArrayList<>();
        for (int i = 0; m != null && i < visibles.size(); i++) {
            if (m.isMarcada(i)) {
                sel.add(visibles.get(i));
            }
        }
        return sel;
    }

    private void contarSeleccion() {
        List<PropuestaCorreccion> sel = seleccion();
        double hh = sel.stream().mapToDouble(p -> p.get("HH") instanceof Number n ? n.doubleValue() : 0).sum();
        aplicar.setText("Aplicar " + sel.size() + " correcciones seleccionadas (" + Texto.miles(hh) + " HH)");
        aplicar.setEnabled(!sel.isEmpty());
    }

    private void aplicarSeleccion() {
        List<PropuestaCorreccion> sel = seleccion();
        double j = valor(jornada);
        enSegundoPlano("Aplicando correcciones y re-auditando…", () -> sesion.aplicarPropuestas(sel, j, encadenar.isSelected(), usarRed.isSelected()), n -> {
            aviso(n + " correcciones aplicadas. Se exportan en la hoja «Correcciones_Auditoria».");
            ventana.refrescarTodo();
        });
    }
}
