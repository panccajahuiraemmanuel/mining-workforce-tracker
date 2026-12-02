package tareofaseo.ui;

import tareofaseo.motor.ParametrosFaseo;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JSpinner;

/** Formulario reutilizable con los metrados, jornada, colchón y balanceo de los modos 1, 2 y 3. */
public class ParametrosForm extends JPanel {

    private final JSpinner concreto = PanelSeccion.numero(96.5, 0, 1e7, 10);
    private final JSpinner acero = PanelSeccion.numero(170, 0, 1e9, 50);
    private final JSpinner encofrado = PanelSeccion.numero(0, 0, 1e7, 10);
    private final JSpinner jornada = PanelSeccion.numero(10, 8, 12, 1);
    private final JSpinner colchon = PanelSeccion.numero(10, 0, 40, 2);
    private final JCheckBox balancear = new JCheckBox("Equilibrar cuadrilla (capataz/operario/oficial/peón) según las semanas anteriores", true);

    public ParametrosForm() {
        setLayout(new java.awt.GridLayout(0, 1));
        add(PanelSeccion.fila(PanelSeccion.etiquetado("Concreto (m³)", concreto), PanelSeccion.etiquetado("Acero (kg)", acero),
                PanelSeccion.etiquetado("Encofrado (m², 0=auto)", encofrado), PanelSeccion.etiquetado("Jornada (HH)", jornada),
                PanelSeccion.etiquetado("Colchón APU (%)", colchon)));
        add(PanelSeccion.fila(balancear));
    }

    public void setJornada(double j) {
        jornada.setValue(Math.max(8, Math.min(12, j)));
    }

    public ParametrosFaseo leer() {
        return new ParametrosFaseo(PanelSeccion.valor(concreto), PanelSeccion.valor(acero), PanelSeccion.valor(encofrado),
                PanelSeccion.valor(jornada), PanelSeccion.valor(colchon), balancear.isSelected());
    }
}
