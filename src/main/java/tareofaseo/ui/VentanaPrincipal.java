package tareofaseo.ui;

import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.analisis.ResumenApu;
import tareofaseo.lectura.ReporteReparacion;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Fechas;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JTabbedPane;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Ventana principal: barra de carga, corte de trabajo, política de cambios, 12 pestañas y guardado. */
public class VentanaPrincipal extends JFrame {

    private final JButton bAmpliar = new JButton("Ampliar pestañas");
    private JPanel panelSuperior;
    private boolean pestanasAmpliadas;


    private final SesionTrabajo sesion = new SesionTrabajo();
    private final List<PanelSeccion> paneles = new ArrayList<>();
    private final JLabel lblBd = new JLabel("Sin archivo de mano de obra");
    private final JLabel lblApu = new JLabel("Sin APU");
    private final JLabel lblEstado = new JLabel(" ");
    private final JComboBox<String> cmbCorte = new JComboBox<>();
    private final JRadioButton rbEstricta = new JRadioButton("Estricta: solo llenar lo que falta + reglas obligatorias (ANTAUTA / MINA)", true);
    private final JRadioButton rbAbierta = new JRadioButton("Abierta: permitir también correcciones analíticas de lo ya cargado");
    private final JLabel lblResumen = new JLabel();
    private final JProgressBar progreso = new JProgressBar();
    private final JLabel lblProgreso = new JLabel(" ");
    private boolean actualizandoCombo;

    public VentanaPrincipal() {
        super(Tema.NOMBRE_APP);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 650));
        setSize(1400, 860);
        setLocationRelativeTo(null);
        setExtendedState(getExtendedState() | java.awt.Frame.MAXIMIZED_BOTH); // abre maximizada
        construir();
        refrescarTodo();
    }

    private void construir() {
        JButton bBd = new JButton("Cargar Excel BD…");
        JButton bApu = new JButton("Cargar APU…");
        bBd.addActionListener(e -> elegirYCargar(true));
        bApu.addActionListener(e -> elegirYCargar(false));
        ButtonGroup g = new ButtonGroup();
        g.add(rbEstricta);
        g.add(rbAbierta);
        rbEstricta.addActionListener(e -> {
            sesion.setPoliticaEstricta(true);
            refrescarTodo();
        });
        rbAbierta.addActionListener(e -> {
            sesion.setPoliticaEstricta(false);
            refrescarTodo();
        });
        cmbCorte.addActionListener(e -> {
            if (!actualizandoCombo && cmbCorte.getSelectedItem() != null) {
                LocalDate c = Fechas.desdeTextoCorto((String) cmbCorte.getSelectedItem());
                if (!c.equals(sesion.getCorteTrabajo())) {
                    ejecutar("Re-analizando el corte " + cmbCorte.getSelectedItem() + "…", () -> {
                        sesion.seleccionarCorte(c);
                        return null;
                    });
                }
            }
        });
        JButton bGuardarComo = new JButton("Guardar Excel como…");
        JButton bActualizar = new JButton("Actualizar el mismo Excel");
        bGuardarComo.addActionListener(e -> guardar(false));
        bActualizar.addActionListener(e -> guardar(true));

        Tema.primario(bBd);
        Cabecera cabecera = new Cabecera(Tema.NOMBRE_APP, Tema.SUBTITULO,
                Cabecera.chip(lblBd), bBd, Cabecera.chip(lblApu), bApu);

        JPanel tarjeta = new JPanel();
        tarjeta.setLayout(new javax.swing.BoxLayout(tarjeta, javax.swing.BoxLayout.Y_AXIS));
        tarjeta.add(PanelSeccion.fila(etiqueta("Corte de trabajo"), cmbCorte, lblEstado));
        tarjeta.add(PanelSeccion.fila(etiqueta("Política de cambios"), rbEstricta, rbAbierta));
        tarjeta.add(PanelSeccion.fila(lblResumen));
        for (java.awt.Component c : tarjeta.getComponents()) {
            c.setBackground(Tema.SUPERFICIE);
            ((javax.swing.JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        }
        rbEstricta.setBackground(Tema.SUPERFICIE);
        rbAbierta.setBackground(Tema.SUPERFICIE);
        Tema.tarjeta(tarjeta, 6);
        JPanel envoltura = new JPanel(new BorderLayout());
        envoltura.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        envoltura.add(tarjeta);
        JPanel norte = new JPanel(new BorderLayout());
        norte.add(cabecera, BorderLayout.NORTH);
        norte.add(envoltura, BorderLayout.CENTER);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        sesion.setRenderizadorDashboard(new tareofaseo.ui.dashboard.RenderizadorSwing());
        sesion.setFuenteConclusiones(() -> new tareofaseo.asistente.AsistenteFaseo(sesion).briefing());
        paneles.add(new PanelAsistente(sesion, this));
        paneles.add(new PanelRed(sesion, this));
        paneles.add(new PanelDashboard(sesion, this));
        paneles.add(new PanelCorroborar(sesion, this));
        paneles.add(new PanelCortes(sesion, this));
        paneles.add(new PanelAuditoria(sesion, this));
        paneles.add(new PanelInduccion(sesion, this));
        paneles.add(new PanelHistorial(sesion, this));
        paneles.add(new PanelDiagnostico(sesion, this));
        paneles.add(new PanelResumenExcel(sesion, this));
        paneles.add(new PanelHojaBd(sesion, this));
        for (PanelSeccion p : paneles) {
            tabs.addTab(" " + p.titulo().replaceFirst("^[^\\p{L}\\p{N}]+", "").trim() + " ", p);
        }

        JPanel sur = new JPanel(new BorderLayout());
        progreso.setIndeterminate(false);
        progreso.setPreferredSize(new Dimension(160, 8));
        progreso.setBorderPainted(false);
        lblProgreso.setForeground(Tema.TEXTO_SUAVE);
        Tema.primario(bGuardarComo);
        JLabel firma = new JLabel(Tema.NOMBRE_CORTO + " · Java 17  ");
        firma.setForeground(Tema.TEXTO_SUAVE);
        JPanel izqSur = PanelSeccion.fila(progreso, lblProgreso);
        JPanel derSur = PanelSeccion.fila(firma, bAmpliar, bActualizar, bGuardarComo);
        izqSur.setOpaque(false);
        derSur.setOpaque(false);
        sur.add(izqSur, BorderLayout.WEST);
        sur.add(derSur, BorderLayout.EAST);
        sur.setBackground(Tema.SUPERFICIE);
        sur.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.BORDE),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));

        this.panelSuperior = norte;
        bAmpliar.setToolTipText("Oculta la cabecera y los datos del corte para que las pestañas usen toda la ventana (F11 o Cmd/Ctrl+Shift+F · Esc para volver)");
        bAmpliar.addActionListener(e -> setPestanasAmpliadas(!pestanasAmpliadas));
        javax.swing.JRootPane raiz = getRootPane();
        raiz.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F11, 0), "ampliar");
        raiz.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW) // Cmd+Shift+F en Mac, Ctrl+Shift+F en Windows
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F,
                        java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() | java.awt.event.InputEvent.SHIFT_DOWN_MASK), "ampliar");
        raiz.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "restaurar");
        raiz.getActionMap().put("ampliar", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                setPestanasAmpliadas(!pestanasAmpliadas);
            }
        });
        raiz.getActionMap().put("restaurar", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                setPestanasAmpliadas(false);
            }
        });
        getContentPane().add(norte, BorderLayout.NORTH);
        getContentPane().add(tabs, BorderLayout.CENTER);
        getContentPane().add(sur, BorderLayout.SOUTH);
    }

    /**
     * Modo "pestañas a pantalla completa": oculta la cabecera y la tarjeta del corte para que
     * el contenido de las pestañas ocupe toda la ventana. Se alterna con el botón o con F11.
     */
    public void setPestanasAmpliadas(boolean ampliar) {
        pestanasAmpliadas = ampliar;
        panelSuperior.setVisible(!ampliar);
        bAmpliar.setText(ampliar ? "Restaurar vista" : "Ampliar pestañas");
        if (ampliar) {
            setExtendedState(getExtendedState() | java.awt.Frame.MAXIMIZED_BOTH);
        }
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private static JLabel etiqueta(String t) {
        JLabel l = new JLabel(t);
        l.setFont(Tema.fuente(java.awt.Font.BOLD, 13));
        l.setForeground(Tema.TEXTO_SUAVE);
        l.setPreferredSize(new Dimension(150, 24));
        return l;
    }

    // ------------------------------------------------------------------ acciones

    private void elegirYCargar(boolean esBd) {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Excel (*.xlsx)", "xlsx"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path p = fc.getSelectedFile().toPath();
        ejecutar(esBd ? "Leyendo la BD de mano de obra…" : "Analizando el APU…", () -> {
            if (esBd) {
                sesion.cargarBaseDatos(p);
            } else {
                sesion.cargarApu(p);
            }
            return null;
        });
    }

    /** Carga archivos pasados por línea de comandos (java tareofaseo.App BD.xlsx [APU.xlsx]). */
    public void cargarArchivos(Path bd, Path apu) {
        ejecutar("Leyendo archivos…", () -> {
            if (bd != null) {
                sesion.cargarBaseDatos(bd);
            }
            if (apu != null) {
                sesion.cargarApu(apu);
            }
            return null;
        });
    }

    private void guardar(boolean mismo) {
        if (!sesion.hayBaseDatos()) {
            JOptionPane.showMessageDialog(this, "Primero carga el Excel de mano de obra.");
            return;
        }
        Path destino;
        if (mismo) {
            destino = sesion.getRutaBd();
            if (JOptionPane.showConfirmDialog(this, "Se sobrescribirá " + destino + ". ¿Continuar?", Tema.NOMBRE_CORTO,
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return;
            }
        } else {
            JFileChooser fc = new JFileChooser(sesion.getRutaBd().getParent().toFile());
            fc.setDialogTitle("Guardar Excel");
            fc.setFileFilter(new FileNameExtensionFilter("Libro de Excel (*.xlsx)", "xlsx"));
            fc.setAcceptAllFileFilterUsed(false);
            fc.setSelectedFile(new File("FASEADO_" + sesion.getRutaBd().getFileName()));
            if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            destino = SesionTrabajo.conExtensionXlsx(fc.getSelectedFile().toPath());
            if (Files.exists(destino) && JOptionPane.showConfirmDialog(this, destino.getFileName() + " ya existe. ¿Reemplazarlo?",
                    Tema.NOMBRE_CORTO, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return;
            }
        }
        Path d = destino;
        ejecutar("Guardando el Excel…", () -> {
            sesion.guardarExcel(d);
            return null;
        }, () -> {
            int r = JOptionPane.showConfirmDialog(this, "Guardado en " + d + ". Las fórmulas se recalculan al abrirlo.\n¿Abrirlo ahora?",
                    Tema.NOMBRE_CORTO, JOptionPane.YES_NO_OPTION);
            if (r == JOptionPane.YES_OPTION && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().open(d.toFile());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "No pude abrirlo: " + ex.getMessage());
                }
            }
        });
    }

    private void ejecutar(String msg, java.util.concurrent.Callable<Void> tarea) {
        ejecutar(msg, tarea, null);
    }

    private void ejecutar(String msg, java.util.concurrent.Callable<Void> tarea, Runnable despues) {
        ocupado(msg);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                return tarea.call();
            }

            @Override
            protected void done() {
                libre();
                try {
                    get();
                    refrescarTodo();
                    if (despues != null) {
                        despues.run();
                    }
                } catch (Exception e) {
                    Throwable c = e.getCause() != null ? e.getCause() : e;
                    c.printStackTrace();
                    JOptionPane.showMessageDialog(VentanaPrincipal.this, "Error: " + c.getMessage(), Tema.NOMBRE_CORTO, JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    void ocupado(String msg) {
        progreso.setIndeterminate(true);
        lblProgreso.setText(msg);
    }

    void libre() {
        progreso.setIndeterminate(false);
        lblProgreso.setText(" ");
    }

    // ------------------------------------------------------------------ refresco

    /** Llamado por cualquier pestaña después de cambiar la sesión. */
    public void refrescarTodo() {
        refrescarCabecera();
        for (PanelSeccion p : paneles) {
            p.refrescar();
            p.revalidate();
            p.repaint();
        }
    }

    private void refrescarCabecera() {
        lblBd.setText(sesion.getRutaBd() == null ? "Sin archivo de mano de obra" : sesion.getRutaBd().getFileName().toString());
        lblApu.setText(sesion.getRutaApu() == null ? "Sin APU" : sesion.getRutaApu().getFileName().toString());
        actualizandoCombo = true;
        cmbCorte.removeAllItems();
        if (sesion.hayBaseDatos()) {
            List<LocalDate> cs = sesion.getBd().cortes();
            cs.sort(java.util.Comparator.reverseOrder());
            cs.forEach(c -> cmbCorte.addItem(Fechas.corta(c)));
            if (sesion.getCorteTrabajo() != null) {
                cmbCorte.setSelectedItem(Fechas.corta(sesion.getCorteTrabajo()));
            }
            int idx = cs.indexOf(sesion.getCorteTrabajo());
            int n = sesion.getCorrecciones().size();
            lblEstado.setText("<html><b>Trabajando el corte " + Fechas.corta(sesion.getCorteTrabajo()) + "</b> · historial: "
                    + (cs.size() - idx - 1) + " cortes anteriores" + (n > 0 ? " · <b>" + Texto.miles(n) + "</b> correcciones acumuladas (se exportan todas)" : "")
                    + "<br><small>Corrige primero los cortes más antiguos: lo que arregles pasa a ser historial de los siguientes.</small></html>");
        } else {
            lblEstado.setText(" ");
        }
        actualizandoCombo = false;
        rbEstricta.setSelected(sesion.isPoliticaEstricta());
        rbAbierta.setSelected(!sesion.isPoliticaEstricta());
        StringBuilder sb = new StringBuilder("<html>");
        ResultadoTareo t = sesion.getTareo();
        if (t != null) {
            sb.append("<b>BD analizada:</b> ").append(Texto.miles(t.getTotalFilas())).append(" filas · ").append(t.getTotalCortes())
                    .append(" cortes · Corte <b>").append(t.getUltimoCorteTexto()).append("</b> (").append(t.getRangoFechasUltimo()).append(") · Bloque amarillo/vacío: <b>")
                    .append(Texto.miles(t.getNBloqueAmarillo())).append("</b> filas (").append(Texto.miles(t.getHhBloqueAmarillo())).append(" HH) [")
                    .append(t.getNVacias()).append(" vacías · ").append(t.getNAmarillasColor()).append(" amarillas]");
            int am = t.getAnomaliasAmarillas().tamanio();
            int bl = t.getAnomaliasBlancas().tamanio();
            if (am + bl > 0) {
                sb.append("<br><span style='color:#d97706'><b>Anomalías:</b> ").append(am).append(" en celdas amarillas y ").append(bl)
                        .append(" en celdas blancas tienen albañiles/especialistas en un faseo no permitido.</span>");
            }
            ReporteReparacion rep = sesion.getReporte();
            if (rep != null && rep.isUsoHojaDatos() && rep.total() > 0) {
                sb.append("<br><b>Fórmulas sin caché reconstruidas desde Datos:</b> Cortes ").append(rep.getCortesReparados()).append(" · ID Faseo ")
                        .append(rep.getIdFaseoReparados()).append(" · ID Recurso ").append(rep.getIdRecursoReparados()).append(" · Costos ")
                        .append(rep.getCostosReparados());
            }
        }
        ResumenApu apu = sesion.getApu();
        if (apu != null) {
            ResumenApu.Sinapsis s = apu.getSinapsis();
            sb.append("<br><b>APU analizado:</b> ").append(s.totalPartidas()).append(" partidas · ").append(Texto.miles(s.totalHhPpto(), 1))
                    .append(" HH PPTO · Concreto ").append(Texto.fijo(s.ratioConcretoEst(), 4)).append(" HH/m³ · Encofrado ")
                    .append(Texto.fijo(s.ratioEncofrado(), 4)).append(" HH/m² · Acero ").append(Texto.fijo(s.ratioAcero(), 4)).append(" HH/kg");
        }
        lblResumen.setText(sb.append("</html>").toString());
    }
}
