package tareofaseo.ui;

import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.ia.LecturaRed;
import tareofaseo.ia.MetricasRed;
import tareofaseo.ia.PaqueteRed;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.Mensaje;
import tareofaseo.motor.ModoCompletarLogico;
import tareofaseo.motor.ModoFaseo;
import tareofaseo.motor.ModoRedNeuronal;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;

/**
 * Pestaña «Red neuronal»: el motor de faseo del sistema.
 *
 * <p>Flujo en tres pasos: (1) la red <b>detecta</b> cuántas filas del corte faltan o están mal,
 * (2) se <b>entrena</b> con las semanas anteriores y (3) <b>predice</b> el faseo de esas filas,
 * siempre dentro de las reglas de oficio y de etiqueta. Si no hay historial suficiente para entrenar,
 * usa como respaldo el faseo por historial del trabajador.</p>
 */
public class PanelRed extends PanelModoBase {

    private final JSpinner epocas = numero(30, 5, 100, 5);
    private final JSpinner ocultas = numero(64, 16, 256, 16);
    private final JSpinner maxCortes = numero(12, 3, 40, 1);
    private final JButton soloEntrenar = new JButton("Solo entrenar");
    private final JLabel deteccion = new JLabel(" ");
    private final JLabel metricas = new JLabel(" ");
    private final VistaRedNeuronal dibujo = new VistaRedNeuronal();
    private final TablaDatos curva = new TablaDatos();
    private final tareofaseo.ui.graficos.GraficoLineas graficoCurva = new tareofaseo.ui.graficos.GraficoLineas(
            "Curva de aprendizaje", "% de acierto en la semana de prueba y pérdida por época");
    private final TablaDatos porClase = new TablaDatos();
    private final TablaDatos lectura = new TablaDatos();
    private final VistaMensajes lecturaTxt = new VistaMensajes();
    private final JRadioButton aVacias = new JRadioButton("Llenar vacías y amarillas + reglas ANTAUTA/MINA", true);
    private final JRadioButton aAnomalias = new JRadioButton("Además, corregir anomalías de oficio y lo que la red ve improbable");
    private final JRadioButton aSemana = new JRadioButton("Re-fasear toda la semana (mantiene operadores)");

    public PanelRed(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v, "3 · Predecir y fasear", "La red elige un faseo coherente por trabajador para la semana, "
                + "combinando su predicción (75%) con la brecha de HH del APU (25%), dentro de las reglas de oficio.");
        ButtonGroup g = new ButtonGroup();
        g.add(aVacias);
        g.add(aAnomalias);
        g.add(aSemana);
        for (JRadioButton r : List.of(aVacias, aAnomalias, aSemana)) {
            r.addActionListener(e -> actualizarOpciones());
        }
        opciones.add(fila(new JLabel("Qué filas fasea:"), aVacias, aAnomalias, aSemana));
        soloEntrenar.addActionListener(e -> entrenar(null));
        ocultas.addChangeListener(e -> {
            if (sesion.getRedVigente() == null) {
                dibujo.mostrar(null, (int) valor(ocultas));
            }
        });

        // Pasos 1 y 2: detectar y entrenar, con el dibujo de la red.
        JPanel pasos = new JPanel(new BorderLayout(0, 6));
        pasos.add(seccion("Red neuronal de faseo", "Aprende de tus semanas anteriores qué faseo corresponde a cada trabajador-día "
                + "y lo usa para completar el corte. Capa oculta ReLU → softmax, Adam + L2; las reglas de oficio son la máscara final."),
                BorderLayout.NORTH);
        JPanel centroPasos = new JPanel(new BorderLayout(0, 6));
        deteccion.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        JPanel filas = new JPanel(new java.awt.GridLayout(0, 1, 0, 2));
        filas.add(deteccion);
        filas.add(fila(new JLabel("<html><b>2 · Entrenar</b></html>"), etiquetado("Épocas", epocas), etiquetado("Neuronas ocultas", ocultas),
                etiquetado("Cortes de entrenamiento", maxCortes), soloEntrenar));
        centroPasos.add(filas, BorderLayout.NORTH);
        centroPasos.add(dibujo, BorderLayout.CENTER);
        centroPasos.add(metricas, BorderLayout.SOUTH);
        pasos.add(centroPasos, BorderLayout.CENTER);

        // Resultados: el faseo (de la base) y los detalles de la red, en pestañas.
        Component formulario = ((BorderLayout) getLayout()).getLayoutComponent(BorderLayout.NORTH);
        Component resultadoFaseo = ((BorderLayout) getLayout()).getLayoutComponent(BorderLayout.CENTER);
        remove(formulario);
        remove(resultadoFaseo);
        JTabbedPane resultados = new JTabbedPane();
        resultados.addTab("Resultado del faseo", resultadoFaseo);
        resultados.addTab("Lectura del corte", new JPanel(new BorderLayout()) {
            {
                JScrollPane s = new JScrollPane(lecturaTxt);
                s.setPreferredSize(new Dimension(400, 120));
                add(s, BorderLayout.NORTH);
                add(lectura.conScroll(), BorderLayout.CENTER);
            }
        });
        javax.swing.JSplitPane curvaSplit = new javax.swing.JSplitPane(javax.swing.JSplitPane.HORIZONTAL_SPLIT, graficoCurva, curva.conScroll());
        curvaSplit.setResizeWeight(0.65);
        curvaSplit.setBorder(null);
        resultados.addTab("Curva de aprendizaje", curvaSplit);
        resultados.addTab("Calidad por faseo", porClase.conScroll());
        resultados.setPreferredSize(new Dimension(900, 520));

        JPanel arriba = new JPanel(new BorderLayout(0, 8));
        arriba.add(pasos, BorderLayout.NORTH);
        arriba.add(formulario, BorderLayout.CENTER);
        add(columna(arriba, resultados), BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "Red neuronal";
    }

    /** Es el único panel que fasea: muestra cualquier resultado de la sesión. */
    @Override
    protected String prefijoModo() {
        return "";
    }

    @Override
    protected void actualizarOpciones() {
        boolean estricta = sesion.isPoliticaEstricta();
        aAnomalias.setEnabled(!estricta);
        aSemana.setEnabled(!estricta);
        if (estricta && !aVacias.isSelected()) {
            aVacias.setSelected(true);
        }
        String porPolitica = "Con la política estricta solo se llena lo que falta; cambia a «Abierta» arriba para corregir lo ya cargado.";
        aAnomalias.setToolTipText(estricta ? porPolitica : null);
        aSemana.setToolTipText(estricta ? porPolitica : null);
        soloEntrenar.setEnabled(sesion.hayBaseDatos());

        ResultadoTareo t = sesion.getTareo();
        PaqueteRed pk = sesion.getRedVigente();
        dibujo.mostrar(pk, (int) valor(ocultas));
        if (t == null) {
            deteccion.setText("<html><b>1 · Detectar</b> · Carga la BD de mano de obra para que la red revise el corte.</html>");
            ejecutar.setText("Entrenar y fasear con la red neuronal");
        } else {
            int falsas = sesion.getFalsasInduccion().size();
            int anom = t.getAnomaliasBlancas().tamanio() + t.getAnomaliasAmarillas().tamanio();
            deteccion.setText("<html><b>1 · Detectar</b> · En el corte <b>" + t.getUltimoCorteTexto() + "</b> la red encontró <b>"
                    + Texto.miles(t.getNBloqueAmarillo()) + "</b> filas por llenar (" + Texto.miles(t.getNVacias()) + " vacías · "
                    + Texto.miles(t.getNAmarillasColor()) + " amarillas) · <b>" + falsas + "</b> falsas inducciones · <b>" + anom
                    + "</b> anomalías de oficio.</html>");
            String objetivo = aSemana.isSelected() ? "toda la semana"
                    : Texto.miles(t.getNBloqueAmarillo() + falsas + (aAnomalias.isSelected() ? anom : 0)) + " filas";
            ejecutar.setText((pk == null ? "Entrenar la red y fasear " : "Fasear ") + objetivo + " con la red neuronal");
        }

        if (pk == null) {
            metricas.setText(sesion.isRedDesactualizada()
                    ? "<html><span style='color:#b45309'>La BD o el corte cambiaron desde el último entrenamiento: la red se volverá a entrenar al fasear.</span></html>"
                    : " ");
            curva.mostrar(Tabla.vacia());
            graficoCurva.mostrar(List.of(), List.of(), Double.NaN, "");
            porClase.mostrar(Tabla.vacia());
            lectura.mostrar(Tabla.vacia());
            lecturaTxt.mostrar("Lectura de la red sobre el corte", List.of(
                    Mensaje.info("La red todavía no está entrenada para este corte.", "Pulsa «Entrenar y fasear» o «Solo entrenar».")));
            return;
        }
        MetricasRed mt = pk.getMetricas();
        String txt = "<html>Filas de entrenamiento <b>" + Texto.miles(mt.getNEntrenamiento()) + "</b> · Faseos que aprendió <b>" + pk.getClases().size()
                + "</b> · Acierto (semana conocida) <b>" + pct(mt.getAccConContexto()) + "</b> · Acierto (semana vacía) <b>" + pct(mt.getAccSinContexto())
                + "</b> · Top-2 (semana vacía) <b>" + pct(mt.getTop2SinContexto()) + "</b> · Regla simple <b>" + pct(mt.getAccBaseline()) + "</b>";
        if (mt.tieneValidacion()) {
            double gana = mt.getAccSinContexto() - mt.getAccBaseline();
            txt += "<br>Validación honesta: entrené sin el corte " + mt.getCorteValidacion() + " y le pedí que lo adivine (" + Texto.miles(mt.getNValidacion())
                    + " filas). Sin ver la semana, la red " + (gana > 0 ? "supera" : "no supera") + " en " + Texto.fijo(Math.abs(gana) * 100, 1)
                    + " pts a la regla «su faseo más frecuente».";
        }
        metricas.setText(txt + "</html>");
        curva.mostrar(pk.getCurva());
        mostrarCurva(pk.getCurva());
        porClase.mostrar(mt.getPorClase() == null ? Tabla.vacia() : mt.getPorClase());
        LecturaRed lr = LecturaRed.calcular(sesion.getBd(), sesion.getCorteTrabajo(), pk, t.getHistorico());
        List<Mensaje> lm = new ArrayList<>();
        lm.add(Mensaje.info("Para el corte " + t.getUltimoCorteTexto() + ", la red marca <b>" + lr.filasAtipicas()
                + "</b> filas con un faseo muy improbable (menos de 5%, con otra opción por encima de 70%).",
                "Puedes corregirlas con el alcance «Además, corregir anomalías» (política abierta) o revisarlas en «Auditoría semanal»."));
        lm.add(Mensaje.info("Celdas vacías del corte: <b>" + lr.celdasVacias() + "</b> · las HH esperadas incluyen lo que la red predice para ellas.", ""));
        lecturaTxt.mostrar("Lectura de la red sobre el corte", lm);
        lectura.mostrar(lr.comparacion());
    }

    private void mostrarCurva(Tabla c) {
        List<String> ep = new ArrayList<>();
        List<Double> prec = new ArrayList<>();
        List<Double> perd = new ArrayList<>();
        for (int i = 0; i < c.tamanio(); i++) {
            ep.add(String.valueOf(((Number) c.valor(i, "época")).intValue()));
            prec.add(c.numero(i, "precisión validación") * 100);
            perd.add(Math.min(100, c.numero(i, "pérdida") * 100));
        }
        graficoCurva.mostrar(ep, List.of(new tareofaseo.ui.graficos.Serie("Acierto %", prec, tareofaseo.ui.graficos.Grafico.INDIGO),
                new tareofaseo.ui.graficos.Serie("Pérdida ×100", perd, tareofaseo.ui.graficos.Grafico.ROJO)), 100, "");
    }

    private static String pct(double v) {
        return Double.isNaN(v) ? "—" : Texto.fijo(v * 100, 1) + "%";
    }

    /** Entrena la red; al terminar ejecuta {@code despues} (si no es null). */
    private void entrenar(Runnable despues) {
        int ep = (int) valor(epocas);
        int hid = (int) valor(ocultas);
        int mc = (int) valor(maxCortes);
        dibujo.setEntrenando(true);
        enSegundoPlano("Entrenando la red con las semanas anteriores…", () -> {
            try {
                return sesion.entrenarRed(ep, hid, mc);
            } finally {
                javax.swing.SwingUtilities.invokeLater(() -> dibujo.setEntrenando(false));
            }
        }, pk -> {
            if (pk == null) {
                aviso("No hay suficiente historial limpio para entrenar la red (se necesitan al menos 2 cortes previos con faseos válidos)."
                        + (despues != null ? "\nUsaré como respaldo el faseo por historial de cada trabajador." : ""));
            }
            refrescar();
            revalidate();
            if (despues != null) {
                despues.run();
            }
        });
    }

    /** Si la red no está entrenada para este corte, primero la entrena y luego fasea. */
    @Override
    protected void ejecutarModo() {
        if (sesion.getRedVigente() == null) {
            entrenar(super::ejecutarModo);
        } else {
            super.ejecutarModo();
        }
    }

    @Override
    protected ModoFaseo crearModo() {
        ModoRedNeuronal.Alcance a = aSemana.isSelected() ? ModoRedNeuronal.Alcance.SEMANA
                : aAnomalias.isSelected() ? ModoRedNeuronal.Alcance.ANOMALIAS : ModoRedNeuronal.Alcance.VACIAS;
        PaqueteRed pk = sesion.getRedVigente();
        if (pk == null) { // sin historial suficiente para la red: respaldo por historial
            return new ModoCompletarLogico(true, a != ModoRedNeuronal.Alcance.VACIAS);
        }
        return new ModoRedNeuronal(pk, a);
    }

    /** Faseos posibles del catálogo, para dibujar la capa de salida antes de entrenar. */
    static List<String> faseosDelCatalogo() {
        return new ArrayList<>(Catalogo.ID_FASEO.keySet());
    }
}
