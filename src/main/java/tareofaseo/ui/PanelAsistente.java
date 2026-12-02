package tareofaseo.ui;

import tareofaseo.asistente.AsistenteFaseo;
import tareofaseo.modelo.Mensaje;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Pestaña «Asistente»: tarjetas de indicadores, briefing en tarjetas por severidad, consola tipo chat
 * con preguntas rápidas y la tabla de razonamiento por trabajador con buscador.
 */
public class PanelAsistente extends PanelSeccion {

    /** Preguntas rápidas: texto del botón y consulta que se envía al asistente. */
    private static final String[][] RAPIDAS = {
        {"Resumen", "resumen"}, {"Anomalías", "anomalías"}, {"Por revisar", "revisar"},
        {"Auditoría", "auditoría"}, {"Inducción", "inducción"}, {"Cobertura APU", "cobertura"}
    };
    private static final String TABLA = "tabla";
    private static final String VACIO = "vacio";

    private final AsistenteFaseo asistente;
    private final VistaMensajes briefing = new VistaMensajes();
    private final VistaConversacion conversacion = new VistaConversacion(
            "Escribe un DNI o un nombre para ver la ficha de un trabajador, o usa las preguntas rápidas de abajo.");
    private final TablaDatos tablaRespuesta = new TablaDatos();
    private final TablaDatos razonamiento = new TablaDatos();
    private final JTextField consulta = new JTextField(28);
    private final JTextField filtro = new JTextField(18);
    private final JLabel tituloDetalle = new JLabel();
    private final JLabel conteoRazonamiento = new JLabel();
    private final CardLayout cartasDetalle = new CardLayout();
    private final JPanel detalle = new JPanel(cartasDetalle);
    private final javax.swing.JTabbedPane pestanasRespuesta = new javax.swing.JTabbedPane();
    private final CardLayout cartasRazonamiento = new CardLayout();
    private final JPanel zonaRazonamiento = new JPanel(cartasRazonamiento);
    private final EstadoVacio vacioRazonamiento = new EstadoVacio("", "");
    private final RedIndicadores red = new RedIndicadores();
    private final int eBd = red.agregarEntrada("BD de tareo");
    private final int eApu = red.agregarEntrada("APU");
    private final int eHist = red.agregarEntrada("Historial");
    private final int eReglas = red.agregarEntrada("Reglas de oficio");
    private final int eRed = red.agregarEntrada("Red entrenada");
    private final int kCorte = red.agregarSalida("Corte de trabajo", new Color(0x3B82F6));
    private final int kFilas = red.agregarSalida("Filas por fasear", new Color(0x0EA5E9));
    private final int kAnomalias = red.agregarSalida("Anomalías de oficio", Tema.ALERTA);
    private final int kConfianza = red.agregarSalida("Confianza media", Tema.EXITO);
    private final int kRevisar = red.agregarSalida("Por revisar", Tema.PELIGRO);
    private final List<JButton> botonesRapidos = new ArrayList<>();

    public PanelAsistente(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        this.asistente = new AsistenteFaseo(sesion);

        JPanel indicadores = new JPanel(new BorderLayout());
        indicadores.add(red, BorderLayout.CENTER);
        indicadores.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));

        JSplitPane arriba = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, construirBriefing(), construirConsola());
        arriba.setResizeWeight(0.45);
        arriba.setBorder(null);
        JSplitPane todo = new JSplitPane(JSplitPane.VERTICAL_SPLIT, arriba, construirRazonamiento());
        todo.setResizeWeight(0.5);
        todo.setBorder(null);
        add(indicadores, BorderLayout.NORTH);
        add(todo, BorderLayout.CENTER);
    }

    // ------------------------------------------------------------------ construcción

    private JComponent construirBriefing() {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.add(seccion("Briefing del asistente", null), BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(briefing);
        s.setBorder(BorderFactory.createLineBorder(Tema.BORDE));
        s.setPreferredSize(new Dimension(520, 300));
        p.add(s, BorderLayout.CENTER);
        p.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));
        return p;
    }

    private JComponent construirConsola() {
        JButton preguntar = Tema.primario(new JButton("Preguntar"));
        preguntar.addActionListener(e -> responder(consulta.getText()));
        consulta.addActionListener(e -> responder(consulta.getText()));
        consulta.putClientProperty("JTextField.placeholderText", "DNI, nombre o tema…");
        JButton limpiar = new JButton("Limpiar");
        limpiar.addActionListener(e -> {
            conversacion.limpiar();
            mostrarDetalle(false);
        });

        JPanel rapidas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JLabel lr = new JLabel("Preguntas rápidas:");
        lr.setForeground(null);
        rapidas.add(lr);
        for (String[] r : RAPIDAS) {
            JButton b = new JButton(r[0]);
            b.setFont(Tema.fuente(Font.PLAIN, 11));
            b.addActionListener(e -> responder(r[1]));
            botonesRapidos.add(b);
            rapidas.add(b);
        }

        JPanel entrada = new JPanel(new BorderLayout(0, 2));
        entrada.add(fila(consulta, preguntar, limpiar), BorderLayout.NORTH);
        entrada.add(rapidas, BorderLayout.CENTER);

        JScrollPane chat = new JScrollPane(conversacion);
        chat.setBorder(BorderFactory.createLineBorder(Tema.BORDE));

        tituloDetalle.setFont(Tema.fuente(Font.BOLD, 12));
        tituloDetalle.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 0));
        JPanel conTabla = new JPanel(new BorderLayout());
        conTabla.add(tituloDetalle, BorderLayout.NORTH);
        conTabla.add(tablaRespuesta.conScroll(), BorderLayout.CENTER);
        detalle.add(conTabla, TABLA);
        detalle.add(new EstadoVacio("Sin tabla todavía", "Cuando una respuesta traiga filas (anomalías, auditoría, revisar…) aparecerán aquí."), VACIO);
        cartasDetalle.show(detalle, VACIO);

        pestanasRespuesta.addTab("Conversación", chat);
        pestanasRespuesta.addTab("Tabla de detalle", detalle);
        JComponent resp = pestanasRespuesta;

        JPanel p = new JPanel(new BorderLayout(0, 6));
        JPanel norte = new JPanel(new BorderLayout());
        norte.add(seccion("Consola", null), BorderLayout.NORTH);
        norte.add(entrada, BorderLayout.CENTER);
        p.add(norte, BorderLayout.NORTH);
        p.add(resp, BorderLayout.CENTER);
        p.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
        return p;
    }

    private JComponent construirRazonamiento() {
        filtro.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                aplicarFiltro();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                aplicarFiltro();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                aplicarFiltro();
            }
        });
        conteoRazonamiento.setForeground(null);
        JPanel cab = new JPanel(new BorderLayout());
        cab.add(seccion("Razonamiento por trabajador", null), BorderLayout.WEST);
        cab.add(fila(conteoRazonamiento, new JLabel("Buscar:"), filtro), BorderLayout.EAST);
        zonaRazonamiento.add(razonamiento.conScroll(), TABLA);
        zonaRazonamiento.add(vacioRazonamiento, VACIO);
        zonaRazonamiento.setBorder(BorderFactory.createLineBorder(Tema.BORDE));
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.add(cab, BorderLayout.NORTH);
        p.add(zonaRazonamiento, BorderLayout.CENTER);
        p.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        return p;
    }

    // ------------------------------------------------------------------ contenido

    @Override
    public String titulo() {
        return "Asistente";
    }

    @Override
    public void refrescar() {
        List<Mensaje> m = new ArrayList<>();
        boolean hayBd = sesion.hayBaseDatos();
        red.setEntradaActiva(eBd, hayBd);
        red.setEntradaActiva(eApu, sesion.getApu() != null);
        red.setEntradaActiva(eHist, sesion.getTareo() != null && sesion.getTareo().getTotalCortes() > 1);
        red.setEntradaActiva(eReglas, hayBd);
        red.setEntradaActiva(eRed, sesion.getRedVigente() != null);
        botonesRapidos.forEach(b -> b.setEnabled(hayBd));
        if (!sesion.listos()) {
            m.add(Mensaje.info("Esperando archivos. Carga la BD de mano de obra y el APU con los botones de arriba.",
                    "Cuando los tenga, te diré qué encontré, qué voy a decidir y dónde tengo dudas."));
            if (sesion.getTareo() != null || sesion.getApu() != null) {
                m.addAll(asistente.briefing(sesion.getTareo(), sesion.getApu(), null));
            }
            for (int k : List.of(kCorte, kFilas, kAnomalias, kConfianza, kRevisar)) {
                red.setSalida(k, "—", "Carga la BD y el APU", null);
            }
            mostrarRazonamiento(null, "Todavía no hay razonamiento", "Carga la BD y el APU, y luego fasea el corte en la pestaña «Red neuronal».");
        } else {
            ResultadoFaseo res = sesion.getResultado();
            Tabla raz = res == null ? null : res.getRazonamiento();
            var t = sesion.getTareo();
            red.setSalida(kCorte, t.getUltimoCorteTexto(), t.getTotalCortes() + " cortes en la BD", null);
            red.setSalida(kFilas, Texto.miles(t.getNBloqueAmarillo()), "Celdas vacías o amarillas", null);
            int anom = t.getAnomaliasAmarillas().tamanio() + t.getAnomaliasBlancas().tamanio();
            red.setSalida(kAnomalias, String.valueOf(anom), anom == 0 ? "Sin oficios fuera de lugar" : "Faseo no permitido por el oficio",
                    anom == 0 ? Tema.EXITO : Tema.ALERTA);
            if (raz == null) {
                red.setSalida(kConfianza, "—", "Fasea con la red neuronal", null);
                red.setSalida(kRevisar, "—", "Fasea con la red neuronal", null);
            } else {
                long nRev = raz.getFilas().stream().filter(r -> "Revisar".equals(r.get("Estado"))).count();
                double conf = raz.getFilas().stream().mapToDouble(r -> r.get("Confianza") instanceof Number n ? n.doubleValue() : 0)
                        .average().orElse(Double.NaN);
                red.setSalida(kConfianza, Double.isNaN(conf) ? "—" : Texto.fijo(conf, 0) + " / 100", "Confianza " + AsistenteFaseo.nivelConfianza(conf),
                        conf >= 80 ? Tema.EXITO : conf >= 60 ? Tema.ALERTA : Tema.PELIGRO);
                red.setSalida(kRevisar, String.valueOf(nRev), nRev == 0 ? "Ninguna decisión dudosa" : "Decisiones con baja confianza",
                        nRev == 0 ? Tema.EXITO : Tema.PELIGRO);
            }
            m.addAll(asistente.briefing());
            if (res == null) {
                m.add(Mensaje.info("<b>Siguiente paso:</b> ve a la pestaña «Red neuronal» y pulsa «Entrenar y fasear». "
                        + "La red aprende de las semanas anteriores y llena las celdas vacías y amarillas.", ""));
            }
            mostrarRazonamiento(raz, "Aún no hay decisiones para este corte",
                    "Fasea el corte en la pestaña «Red neuronal» y aquí verás el porqué de cada faseo.");
        }
        briefing.mostrar(null, m);
    }

    private void mostrarRazonamiento(Tabla raz, String tituloVacio, String detalleVacio) {
        if (raz == null || raz.estaVacia()) {
            vacioRazonamiento.mostrar(tituloVacio, detalleVacio);
            cartasRazonamiento.show(zonaRazonamiento, VACIO);
            conteoRazonamiento.setText(" ");
            filtro.setEnabled(false);
            return;
        }
        razonamiento.mostrar(raz);
        filtro.setEnabled(true);
        aplicarFiltro();
        cartasRazonamiento.show(zonaRazonamiento, TABLA);
    }

    private void aplicarFiltro() {
        razonamiento.filtrar(filtro.getText());
        conteoRazonamiento.setText(Texto.miles(razonamiento.getRowCount()) + " de " + Texto.miles(razonamiento.getModel().getRowCount()) + " trabajadores");
    }

    private void responder(String q) {
        if (!sesion.hayBaseDatos() || q == null || q.isBlank()) {
            return;
        }
        red.setPensando(true);
        enSegundoPlano("Pensando…", () -> {
            try {
                return asistente.responder(q);
            } finally {
                javax.swing.SwingUtilities.invokeLater(() -> red.setPensando(false));
            }
        }, r -> {
            if (r == null) {
                return;
            }
            conversacion.agregar(q.trim(), r.titulo(), r.mensajes(), r.nota());
            consulta.setText("");
            boolean hayTabla = r.tabla() != null && !r.tabla().estaVacia();
            if (hayTabla) {
                tablaRespuesta.mostrar(r.tabla());
                tituloDetalle.setText("Detalle de «" + q.trim() + "» · " + Texto.miles(r.tabla().tamanio()) + " filas");
            }
            mostrarDetalle(hayTabla);
        });
    }

    private void mostrarDetalle(boolean hayTabla) {
        cartasDetalle.show(detalle, hayTabla ? TABLA : VACIO);
        pestanasRespuesta.setTitleAt(1, hayTabla ? "Tabla de detalle (" + Texto.miles(tablaRespuesta.getModel().getRowCount()) + " filas)"
                : "Tabla de detalle");
        pestanasRespuesta.setSelectedIndex(0);
    }
}
