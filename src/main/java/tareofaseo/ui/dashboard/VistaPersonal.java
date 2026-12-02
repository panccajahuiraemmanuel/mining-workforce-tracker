package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.HistorialTrabajador;
import tareofaseo.ui.Tema;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Vista C · «Personal 360°»: buscador de trabajadores y la historia completa de quien se elija. */
public class VistaPersonal extends VistaDashboard {

    private final JTextField buscar = new JTextField();
    private final JLabel conteo = new JLabel(" ");
    private final DefaultListModel<HistorialTrabajador> modelo = new DefaultListModel<>();
    private final JList<HistorialTrabajador> lista = new JList<>(modelo);
    private final PerfilTrabajador perfil = new PerfilTrabajador();
    private final LineaTiempo linea = new LineaTiempo();
    private final ProbabilidadesTrabajador probabilidades = new ProbabilidadesTrabajador();
    private final RazonamientoTrabajador razonamiento = new RazonamientoTrabajador();
    private List<HistorialTrabajador> personal = List.of();
    private List<LocalDate> dias = List.of();

    public VistaPersonal() {
        super("Personal 360°", "Busca a un trabajador y mira su historia: qué hizo cada día, qué decidió la red y por qué.",
                Lamina.Tono.CLARO);
        cuerpo.setLayout(new BorderLayout(14, 0));
        cuerpo.add(panelLista(), BorderLayout.WEST);
        JPanel derecha = new JPanel(new GridBagLayout());
        derecha.setOpaque(false);
        perfil.setPreferredSize(new Dimension(800, 130));
        linea.setPreferredSize(new Dimension(800, 370));
        probabilidades.setPreferredSize(new Dimension(400, 270));
        razonamiento.setPreferredSize(new Dimension(400, 270));
        colocar(derecha, perfil, 0, 0, 2, 0);
        colocar(derecha, linea, 0, 1, 2, 1);
        colocar(derecha, probabilidades, 0, 2, 1, 0.7);
        colocar(derecha, razonamiento, 1, 2, 1, 0.7);
        cuerpo.add(derecha, BorderLayout.CENTER);
    }

    private JComponent panelLista() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xE2E8F0)),
                BorderFactory.createEmptyBorder(12, 10, 10, 10)));
        p.setPreferredSize(new Dimension(310, 600));
        JLabel t = new JLabel("Personal del corte");
        t.setFont(Tema.fuente(Font.BOLD, 14));
        buscar.setFont(Tema.fuente(Font.PLAIN, 13));
        buscar.setToolTipText("Nombre, DNI o puesto");
        buscar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xCBD5E1)),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filtrar();
            }
        });
        conteo.setFont(Tema.fuente(Font.PLAIN, 11));
        conteo.setForeground(new Color(0x64748B));
        JPanel arriba = new JPanel(new BorderLayout(0, 6));
        arriba.setOpaque(false);
        arriba.add(t, BorderLayout.NORTH);
        arriba.add(buscar, BorderLayout.CENTER);
        arriba.add(conteo, BorderLayout.SOUTH);
        lista.setCellRenderer(new CeldaTrabajador());
        lista.setFixedCellHeight(54);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostrarTrabajador(lista.getSelectedValue());
            }
        });
        JScrollPane s = new JScrollPane(lista);
        s.setBorder(null);
        s.getVerticalScrollBar().setUnitIncrement(16);
        p.add(arriba, BorderLayout.NORTH);
        p.add(s, BorderLayout.CENTER);
        return p;
    }

    private static void colocar(JPanel p, JComponent c, int x, int y, int ancho, double pesoY) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = x;
        g.gridy = y;
        g.gridwidth = ancho;
        g.weightx = 1;
        g.weighty = pesoY;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new Insets(0, x == 0 ? 0 : 7, 14, x == 0 && ancho == 1 ? 7 : 0);
        p.add(c, g);
    }

    @Override
    public String nombre() {
        return "Personal 360°";
    }

    @Override
    protected void actualizar(DatosDashboard d) {
        HistorialTrabajador antes = lista.getSelectedValue();
        personal = d.getPersonal();
        dias = d.getDiasHistorial();
        filtrar();
        int i = 0;
        if (antes != null) {
            for (int k = 0; k < modelo.size(); k++) {
                if (modelo.get(k).getDni().equals(antes.getDni())) {
                    i = k;
                }
            }
        }
        if (!modelo.isEmpty()) {
            lista.setSelectedIndex(i);
            lista.ensureIndexIsVisible(i);
        } else {
            mostrarTrabajador(null);
        }
    }

    /** Selecciona por DNI (lo usa el asistente o una prueba para abrir a alguien en concreto). */
    public void seleccionar(String dni) {
        for (int k = 0; k < modelo.size(); k++) {
            if (modelo.get(k).getDni().equals(dni)) {
                lista.setSelectedIndex(k);
                lista.ensureIndexIsVisible(k);
                return;
            }
        }
    }

    private void filtrar() {
        HistorialTrabajador sel = lista.getSelectedValue();
        String q = buscar.getText();
        modelo.clear();
        for (HistorialTrabajador t : personal) {
            if (t.coincide(q)) {
                modelo.addElement(t);
            }
        }
        conteo.setText(modelo.size() == personal.size() ? personal.size() + " trabajadores en el corte"
                : modelo.size() + " de " + personal.size() + " trabajadores");
        if (sel != null && modelo.contains(sel)) {
            lista.setSelectedValue(sel, true);
        } else if (!modelo.isEmpty()) {
            lista.setSelectedIndex(0);
        }
    }

    private void mostrarTrabajador(HistorialTrabajador t) {
        if (t == null && !modelo.isEmpty()) {
            return; // la lista se está rearmando; ya llegará la nueva selección
        }
        perfil.mostrar(t);
        linea.mostrar(t, dias);
        probabilidades.mostrar(t);
        razonamiento.mostrar(t);
    }
}
