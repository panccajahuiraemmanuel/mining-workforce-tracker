package tareofaseo.ui;

import tareofaseo.cortes.ComparadorSemanas;
import tareofaseo.cortes.PeriodoCorte;
import tareofaseo.cortes.VerificadorSemana;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reportes.HistorialDiario;
import tareofaseo.reportes.VistaPersonaFecha;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.sesion.VerificacionSemana;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTextField;

/** Pestaña «✅ Corroborar semanas»: semáforo, HH por día, faseo × categoría, cambios, semana por trabajador y verificación. */
public class PanelCorroborar extends PanelSeccion {

    private final JComboBox<String> cmbA = new JComboBox<>();
    private final JComboBox<String> cmbB = new JComboBox<>();
    private final JSpinner jornada = numero(10, 8, 12, 1);
    private final JLabel indicadores = new JLabel();
    private final TablaDatos semaforo = new TablaDatos();
    private final TablaDatos porDia = new TablaDatos();
    private final TablaDatos faseoCat = new TablaDatos();
    private final TablaDatos cambios = new TablaDatos();
    private final TablaDatos semana = new TablaDatos();
    private final JLabel lblCambios = new JLabel();
    private final JTextField buscar = new JTextField(18);
    private final JCheckBox soloAlertas = new JCheckBox("Solo con alertas o cambios");
    private final JCheckBox chkOk = new JCheckBox("Revisé la semana y la doy por correcta");
    private final JTextField nota = new JTextField(30);
    private boolean cargando;
    private int nObl;
    private int nCtl;

    public PanelCorroborar(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        cmbA.addActionListener(e -> actualizar());
        cmbB.addActionListener(e -> actualizar());
        jornada.addChangeListener(e -> actualizar());
        buscar.addActionListener(e -> actualizar());
        soloAlertas.addActionListener(e -> actualizar());
        JButton guardar = new JButton("Guardar verificación");
        Tema.primario(guardar);
        guardar.addActionListener(e -> guardarVerificacion());
        semana.setFondoExtra(PanelHistorial::colorCelda);
        cambios.setFondoExtra((c, val) -> "FASEO ACTUAL".equals(c) ? TablaDatos.AMARILLO : null);
        add(fila(new JLabel("Semana a corroborar"), cmbA, new JLabel("Comparar con"), cmbB, etiquetado("Jornada (HH)", jornada)), BorderLayout.NORTH);
        add(columna(indicadores, bloqueTabla("1. Semáforo de reglas", semaforo, 240), bloqueTabla("2. HH por día del periodo", porDia, 200),
                bloqueTabla("3. Faseo × categoría", faseoCat, 260), lblCambios, bloqueTabla("4. Qué cambió el sistema en esta semana", cambios, 240),
                fila(new JLabel("<html><b>5. Semana de cada trabajador</b></html>"), etiquetado("Buscar DNI o nombre", buscar), soloAlertas),
                bloqueTabla("", semana, 380),
                fila(new JLabel("<html><b>6. Dar la semana por verificada</b></html>"), chkOk, etiquetado("Nota", nota), guardar)), BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "✅ Corroborar semanas";
    }

    @Override
    public void refrescar() {
        if (!sesion.hayBaseDatos()) {
            return;
        }
        cargando = true;
        Object a = cmbA.getSelectedItem();
        Object b = cmbB.getSelectedItem();
        cmbA.removeAllItems();
        cmbB.removeAllItems();
        cmbB.addItem("(ninguna)");
        List<LocalDate> cs = sesion.getBd().cortes();
        cs.sort(null);
        cs.forEach(c -> {
            cmbA.addItem(Fechas.corta(c));
            cmbB.addItem(Fechas.corta(c));
        });
        if (a != null) {
            cmbA.setSelectedItem(a);
        } else if (!cs.isEmpty()) {
            cmbA.setSelectedIndex(cs.size() - 1);
            cmbB.setSelectedIndex(cs.size() >= 2 ? cs.size() - 1 : 0);
        }
        if (b != null) {
            cmbB.setSelectedItem(b);
        }
        jornada.setValue(sesion.jornadaPorDefecto());
        cargando = false;
        actualizar();
    }

    private void actualizar() {
        if (cargando || !sesion.hayBaseDatos() || cmbA.getSelectedItem() == null) {
            return;
        }
        LocalDate ca = Fechas.desdeTextoCorto((String) cmbA.getSelectedItem());
        String sb = (String) cmbB.getSelectedItem();
        LocalDate cb = sb == null || sb.startsWith("(") ? null : Fechas.desdeTextoCorto(sb);
        double j = valor(jornada);
        List<RegistroTareo> d = sesion.getBd().delCorte(ca);
        VerificadorSemana.Resultado vr = new VerificadorSemana().verificar(sesion.getBd(), ca, sesion.getTareo().getHistorico(), j);
        nObl = (int) vr.reglas().getFilas().stream().filter(r -> String.valueOf(r.get("Tipo")).startsWith("Obligatoria") && ((Number) r.get("Casos")).intValue() > 0).count();
        nCtl = (int) vr.reglas().getFilas().stream().filter(r -> List.of("Control", "Oficio").contains(r.get("Tipo")) && ((Number) r.get("Casos")).intValue() > 0).count();
        VerificacionSemana ver = sesion.getVerificacion(ca);
        PeriodoCorte p = PeriodoCorte.de(ca);
        indicadores.setText("<html>Periodo <b>" + p.texto() + "</b> · HH semana <b>" + Texto.miles(d.stream().mapToDouble(RegistroTareo::getHh).sum())
                + "</b> · Trabajadores <b>" + d.stream().map(RegistroTareo::getDniKey).distinct().count() + "</b> · Obligatorias: <b>"
                + (nObl == 0 ? "✅ OK" : "❌ " + nObl) + "</b> · Oficio y controles con alerta: <b>" + (nCtl == 0 ? "✅ 0" : "⚠️ " + nCtl)
                + "</b> · Estado: <b>" + (ver != null && ver.ok() ? "✔ Verificada" : "Pendiente") + "</b>"
                + (nObl > 0 ? "<br><span style='color:#b91c1c'>Hay reglas obligatorias incumplidas. Corrígelas en «Reglas de inducción», «Auditoría semanal» o faseando con la red neuronal.</span>" : "")
                + "</html>");
        semaforo.mostrar(vr.reglas());
        porDia.mostrar(ComparadorSemanas.hhPorDia(sesion.getBd(), ca, cb));
        faseoCat.mostrar(ComparadorSemanas.faseoPorCategoria(sesion.getBd(), ca, cb));
        Tabla ch = new VerificadorSemana().cambiosVsOriginal(sesion.getBd(), sesion.getBdOriginal(), ca, sesion.filasInduccionCorregidas());
        cambios.mostrar(ch);
        Map<Object, Long> mot = ch.getFilas().stream().collect(Collectors.groupingBy(r -> r.get("MOTIVO"), LinkedHashMap::new, Collectors.counting()));
        lblCambios.setText(ch.estaVacia() ? "Sin cambios respecto al archivo original en esta semana."
                : mot.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining(" · ")) + " · " + Texto.miles(ch.sumar("HH")) + " HH");

        VistaPersonaFecha.Resultado h = HistorialDiario.construir(sesion.getBd(), List.of(ca), sesion.filasInduccionCorregidas());
        Tabla cron = h.tabla();
        String q = Texto.normalizar(buscar.getText());
        if (!q.isEmpty()) {
            cron = cron.filtrar(r -> String.valueOf(r.get("DNI")).contains(q) || Texto.normalizar(r.get("APELLIDOS Y NOMBRES")).contains(q));
        }
        if (soloAlertas.isSelected()) {
            Set<Integer> filas = new HashSet<>();
            vr.fallas().values().forEach(filas::addAll);
            ch.getFilas().forEach(r -> filas.add((Integer) r.get("FILA_EXCEL")));
            Set<String> dks = d.stream().filter(r -> filas.contains(r.getFilaExcel())).map(RegistroTareo::getDniKey).collect(Collectors.toSet());
            cron = cron.filtrar(r -> dks.contains(Texto.normalizarDni(r.get("DNI"))));
        }
        semana.mostrar(cron);
        chkOk.setText("Revisé la semana " + Fechas.corta(ca) + " (" + p.texto() + ") y la doy por correcta");
        chkOk.setSelected(ver != null && ver.ok());
        nota.setText(ver == null ? "" : ver.nota());
    }

    private void guardarVerificacion() {
        if (cmbA.getSelectedItem() == null) {
            return;
        }
        LocalDate ca = Fechas.desdeTextoCorto((String) cmbA.getSelectedItem());
        boolean ok = chkOk.isSelected();
        enSegundoPlano("Guardando verificación…", () -> {
            sesion.guardarVerificacion(ca, ok, nota.getText(), nObl, nCtl);
            return null;
        }, x -> {
            aviso("Verificación guardada. Sale en la hoja «Verificacion_Semanas» del Excel exportado."
                    + (nObl > 0 && ok ? "\nOjo: marcaste la semana como correcta pero tiene reglas obligatorias incumplidas." : ""));
            ventana.refrescarTodo();
        });
    }
}
