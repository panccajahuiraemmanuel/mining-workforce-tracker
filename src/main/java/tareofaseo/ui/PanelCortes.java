package tareofaseo.ui;

import tareofaseo.cortes.AnalizadorCortes;
import tareofaseo.cortes.ComparadorSemanas;
import tareofaseo.cortes.PeriodoCorte;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.FilaResumen;
import tareofaseo.modelo.Mensaje;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;

/** Pestaña «📑 Análisis de cortes»: integridad de cada periodo, conciliación con la hoja Resumen y cuadrilla vs. APU. */
public class PanelCortes extends PanelSeccion {

    private final JList<String> cortes = new JList<>();
    private final JSpinner jornada = numero(10, 8, 12, 1);
    private final JRadioButton porFaseo = new JRadioButton("Por faseo", true);
    private final JRadioButton porRecurso = new JRadioButton("Por faseo y recurso");
    private final JPanel resultados = new JPanel();
    private final JLabel cabecera = new JLabel();

    public PanelCortes(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        cortes.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        cortes.setVisibleRowCount(4);
        ButtonGroup g = new ButtonGroup();
        g.add(porFaseo);
        g.add(porRecurso);
        JButton analizar = new JButton("Analizar cortes seleccionados");
        Tema.primario(analizar);
        analizar.addActionListener(e -> analizar());
        resultados.setLayout(new BoxLayout(resultados, BoxLayout.Y_AXIS));
        JPanel norte = new JPanel(new BorderLayout());
        norte.add(seccion("Análisis de cortes · BD + hoja Resumen + APU",
                "Cada corte es un periodo de 7 días que termina en su fecha (el 09/11 cubre del 03/11 al 09/11). Reviso que el periodo esté limpio, "
                        + "comparo la BD con la tabla dinámica de tu hoja Resumen y la cuadrilla real con la del APU."), BorderLayout.NORTH);
        norte.add(cabecera, BorderLayout.CENTER);
        norte.add(fila(new JLabel("Cortes a analizar"), new JScrollPane(cortes), etiquetado("Jornada (HH)", jornada), porFaseo, porRecurso, analizar),
                BorderLayout.SOUTH);
        add(norte, BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(resultados);
        s.getVerticalScrollBar().setUnitIncrement(16);
        add(s, BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "📑 Análisis de cortes";
    }

    @Override
    public void refrescar() {
        if (!sesion.hayBaseDatos()) {
            return;
        }
        List<LocalDate> cs = sesion.getBd().cortes();
        cs.sort(null);
        String[] et = cs.stream().map(Fechas::corta).toArray(String[]::new);
        cortes.setListData(et);
        List<FilaResumen> rx = sesion.getResumenExcel();
        Set<LocalDate> cr = rx.stream().map(FilaResumen::corte).collect(Collectors.toCollection(TreeSet::new));
        if (!cr.isEmpty()) {
            cabecera.setText("<html><b>Hoja «" + Texto.html(sesion.getHojaResumen()) + "» detectada:</b> " + cr.size() + " corte(s): "
                    + cr.stream().map(Fechas::corta).collect(Collectors.joining(", ")) + " · " + Texto.miles(rx.size()) + " filas · "
                    + Texto.miles(rx.stream().mapToDouble(FilaResumen::hh).sum(), 2) + " HH · $ " + Texto.miles(rx.stream().mapToDouble(FilaResumen::costo).sum(), 2) + "</html>");
            for (LocalDate c : cr) {
                int i = cs.indexOf(c);
                if (i >= 0) {
                    cortes.addSelectionInterval(i, i);
                }
            }
        } else {
            cabecera.setText("<html><span style='color:#b45309'>No encontré una hoja «Resumen» con columnas FECHA CORTE y Suma de HH. "
                    + "Analizo igual los cortes de la BD, pero sin conciliación.</span></html>");
        }
        if (cortes.isSelectionEmpty() && et.length > 0) {
            cortes.setSelectionInterval(Math.max(0, et.length - 2), et.length - 1);
        }
        jornada.setValue(sesion.jornadaPorDefecto());
        resultados.removeAll();
    }

    private void analizar() {
        List<LocalDate> sel = new ArrayList<>(cortes.getSelectedValuesList().stream().map(Fechas::desdeTextoCorto).toList());
        sel.sort(null);
        double j = valor(jornada);
        resultados.removeAll();
        AnalizadorCortes an = new AnalizadorCortes();
        Set<LocalDate> cortesRes = sesion.getResumenExcel().stream().map(FilaResumen::corte).collect(Collectors.toSet());
        for (LocalDate c : sel) {
            List<RegistroTareo> d = sesion.getBd().delCorte(c);
            double hh = d.stream().mapToDouble(RegistroTareo::getHh).sum();
            double co = d.stream().mapToDouble(RegistroTareo::getCosto).sum();
            double ind = d.stream().filter(r -> Catalogo.INDUCCION.equals(r.faseoTexto())).mapToDouble(RegistroTareo::getHh).sum();
            PeriodoCorte p = PeriodoCorte.de(c);
            resultados.add(new JLabel("<html><h3>Corte " + Fechas.corta(c) + " · periodo " + Fechas.corta(p.inicio()) + " al " + Fechas.corta(p.fin()) + "</h3>"
                    + "HH <b>" + Texto.miles(hh) + "</b> · Costo <b>$ " + Texto.miles(co) + "</b> · Trabajadores <b>"
                    + d.stream().map(RegistroTareo::getDniKey).distinct().count() + "</b> · Días con datos <b>"
                    + d.stream().map(RegistroTareo::getFecha).filter(x -> x != null).distinct().count() + "/" + Catalogo.DIAS_PERIODO
                    + "</b> · Costo/HH <b>" + Texto.miles(hh > 0 ? co / hh : 0, 2) + "</b> · % Inducción <b>" + Texto.fijo(hh > 0 ? ind / hh * 100 : 0, 1) + "%</b></html>"));
            AnalizadorCortes.Integridad in = an.analizarIntegridad(sesion.getBd(), c, j);
            List<Mensaje> msgs = new ArrayList<>(in.hallazgos());
            Tabla conc = cortesRes.contains(c) ? an.conciliarConResumen(sesion.getBdOriginal(), sesion.getResumenExcel(), c) : Tabla.vacia();
            if (!conc.estaVacia()) {
                long dif = conc.getFilas().stream().filter(r -> !"OK".equals(r.get("Estado"))).count();
                double tBd = conc.sumar("HH BD");
                double tRs = conc.sumar("HH Resumen");
                msgs.add(0, dif == 0 ? Mensaje.ok("La hoja Resumen cuadra con la BD original: " + Texto.miles(tRs, 2) + " HH y $ " + Texto.miles(conc.sumar("COSTO Resumen"), 2) + ".", "")
                        : Mensaje.critico("La hoja Resumen <b>no cuadra</b> con la BD: " + dif + " combinaciones faseo-recurso distintas (BD " + Texto.miles(tBd, 2)
                        + " HH vs. Resumen " + Texto.miles(tRs, 2) + " HH, Δ " + Texto.conSigno(tBd - tRs, 2) + ").",
                        "Lo más común: la tabla dinámica no se actualizó después de cambiar la BD, o hay filas con ID vacío."));
                long nCorr = d.stream().filter(RegistroTareo::isCorregidoApp).count();
                if (nCorr > 0) {
                    Tabla concA = an.conciliarConResumen(sesion.getBd(), sesion.getResumenExcel(), c);
                    long camb = concA.getFilas().stream().filter(r -> Math.abs(((Number) r.get("Δ HH")).doubleValue()) > 0.5).count();
                    msgs.add(1, Mensaje.info("Con las " + nCorr + " correcciones de la sesión, " + camb + " combinaciones faseo-recurso cambian respecto al Resumen.",
                            "Al guardar y recalcular en Excel, la tabla dinámica reflejará estos cambios."));
                }
            }
            VistaMensajes vm = new VistaMensajes();
            vm.mostrar("Diagnóstico del corte " + Fechas.corta(c), msgs);
            vm.setPreferredSize(new Dimension(900, 60 + 45 * msgs.size()));
            vm.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60 + 45 * msgs.size()));
            resultados.add(vm);
            if (!in.problemas().estaVacia()) {
                TablaDatos tp = new TablaDatos();
                tp.mostrar(in.problemas());
                resultados.add(bloqueTabla("Problemas de integridad del periodo (" + in.problemas().tamanio() + ")", tp, 220));
                if (!in.correccionesCorte().isEmpty()) {
                    JButton fix = Tema.primario(new JButton("Corregir FECHA CORTE de " + in.correccionesCorte().size() + " filas según su fecha"));
                    fix.addActionListener(e -> enSegundoPlano("Corrigiendo FECHA CORTE…", () -> sesion.corregirCortes(in), n -> {
                        aviso(n + " filas movidas a su corte correcto. Se exportan pintadas de amarillo.");
                        ventana.refrescarTodo();
                    }));
                    resultados.add(fila(fix));
                }
            }
            if (!conc.estaVacia()) {
                TablaDatos tc = new TablaDatos();
                tc.mostrar(conc);
                tc.setFondoExtra((col, val) -> "Estado".equals(col) && !"OK".equals(val) ? TablaDatos.ROJO_SUAVE : null);
                resultados.add(bloqueTabla("Conciliación BD vs. hoja Resumen (por faseo y recurso)", tc, 240));
            }
            Tabla apu = an.compararComposicionApu(sesion.getBd(), c, sesion.getApu());
            if (!apu.estaVacia()) {
                TablaDatos ta = new TablaDatos();
                ta.mostrar(apu);
                resultados.add(bloqueTabla("Cuadrilla real vs. cuadrilla del APU (% de HH por categoría)", ta, 160));
            } else if (sesion.getApu() == null) {
                resultados.add(nota("Carga el APU para comparar la cuadrilla real con la presupuestada."));
            }
        }
        if (sel.size() >= 2) {
            TablaDatos tcomp = new TablaDatos();
            tcomp.mostrar(ComparadorSemanas.comparativa(sesion.getBd(), sel, porRecurso.isSelected()));
            resultados.add(bloqueTabla("Comparativa entre los cortes seleccionados", tcomp, 300));
        }
        for (java.awt.Component comp : resultados.getComponents()) {
            ((javax.swing.JComponent) comp).setAlignmentX(LEFT_ALIGNMENT);
        }
        resultados.revalidate();
        resultados.repaint();
    }
}
