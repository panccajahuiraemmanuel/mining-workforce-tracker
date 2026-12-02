package tareofaseo.ui;

import tareofaseo.auditoria.CorreccionInduccion;
import tareofaseo.auditoria.DetectorInducciones;
import tareofaseo.modelo.Catalogo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Pestaña «⚡ Reglas de inducción»: MINA nunca en Inducción y ANTAUTA siempre en Inducción. */
public class PanelInduccion extends PanelSeccion {

    private final JLabel estado = new JLabel(" ");
    private final JCheckBox soloSeguras = new JCheckBox("Aplicar solo las de confianza ≥ " + Texto.fijo(Catalogo.UMBRAL_CONFIANZA_REVISION, 0)
            + " (deja las dudosas para revisión manual)");
    private final JButton aplicar = new JButton();
    private final TablaDatos tabla = new TablaDatos();

    public PanelInduccion(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        soloSeguras.addActionListener(e -> refrescar());
        Tema.primario(aplicar);
        aplicar.addActionListener(e -> aplicar());
        tabla.setFondoExtra((c, val) -> switch (c) {
            case "FASEO CORREGIDO" -> TablaDatos.NARANJA;
            case "CONFIANZA" -> val instanceof Number n && n.doubleValue() < Catalogo.UMBRAL_CONFIANZA_REVISION ? TablaDatos.ROJO_SUAVE : TablaDatos.NARANJA_SUAVE;
            default -> TablaDatos.NARANJA_SUAVE;
        });
        JPanel norte = new JPanel(new BorderLayout());
        norte.add(seccion("Reglas obligatorias de inducción (por ETIQUETA)", "Se aplican siempre, también a semanas pasadas: MINA - T DIA / MINA - T NOCHE "
                + "nunca va en Inducción, y ANTAUTA siempre va en MO. Induccion personal. El resto de lo cargado no se toca."), BorderLayout.NORTH);
        norte.add(estado, BorderLayout.CENTER);
        norte.add(fila(soloSeguras, aplicar), BorderLayout.SOUTH);
        add(norte, BorderLayout.NORTH);
        add(tabla.conScroll(), BorderLayout.CENTER);
        add(nota("🟧 En naranja: filas que se cambiarán; el naranja fuerte es el faseo que le corresponde. En el Excel exportado quedan en naranja "
                + "(corregidas) o naranja claro con nota en la hoja Notas_Sistema (pendientes)."), BorderLayout.SOUTH);
    }

    @Override
    public String titulo() {
        return "⚡ Reglas de inducción";
    }

    @Override
    public void refrescar() {
        if (!sesion.hayBaseDatos()) {
            aplicar.setEnabled(false);
            aplicar.setText("Aplicar corrección");
            return;
        }
        List<CorreccionInduccion> fi = sesion.getFalsasInduccion();
        if (!sesion.getBd().isTieneEtiqueta()) {
            estado.setText("<html><span style='color:#b45309'>La hoja BD no tiene la columna <b>ETIQUETA</b>, así que no puedo saber quién estuvo en turno de mina.</span></html>");
        } else if (fi.isEmpty()) {
            int n = sesion.getCorrecciones().size();
            estado.setText("<html><b>Sin falsas inducciones pendientes.</b>" + (n > 0 ? " Ya apliqué " + n + " correcciones; se exportan en el Excel." : "") + "</html>");
        } else {
            long mina = fi.stream().filter(x -> Catalogo.REGLA_MINA.equals(x.regla())).count();
            long ant = fi.stream().filter(x -> Catalogo.REGLA_ANTAUTA.equals(x.regla())).count();
            estado.setText("<html>Filas afectadas <b>" + fi.size() + "</b> · HH mal imputadas <b>" + Texto.miles(fi.stream().mapToDouble(CorreccionInduccion::hh).sum())
                    + "</b> · MINA en Inducción <b>" + mina + "</b> · ANTAUTA fuera de Inducción <b>" + ant + "</b> · Por misma semana <b>" + criterio(fi, "Misma semana")
                    + "</b> · Por historial <b>" + criterio(fi, "Historial propio") + "</b> · Solo por oficio <b>" + criterio(fi, "Oficio") + "</b><br>"
                    + "<small>ANTAUTA → siempre Inducción (confianza 99). MINA → su faseo operativo: misma semana → historial propio (últimos 4 cortes pesan 2.5x) "
                    + "→ faseo base de su oficio. Nunca propongo un faseo que su oficio no permite.</small></html>");
        }
        long n = fi.stream().filter(x -> !soloSeguras.isSelected() || x.confianza() >= Catalogo.UMBRAL_CONFIANZA_REVISION).count();
        aplicar.setText("Aplicar corrección a " + n + " filas de falsa inducción");
        aplicar.setEnabled(n > 0);
        Tabla t = DetectorInducciones.comoTabla(fi);
        tabla.mostrar(t.estaVacia() ? t : t.seleccionar(List.of("FILA_EXCEL", "REGLA", "FECHA", "DNI", "APELLIDOS Y NOMBRES", "PUESTO", "ETIQUETA", "HH",
                "FASEO ACTUAL", "FASEO CORREGIDO", "CRITERIO", "CONFIANZA", "JUSTIFICACIÓN")));
    }

    private static long criterio(List<CorreccionInduccion> fi, String c) {
        return fi.stream().filter(x -> c.equals(x.criterio())).count();
    }

    private void aplicar() {
        boolean seg = soloSeguras.isSelected();
        enSegundoPlano("Aplicando correcciones de inducción…", () -> sesion.aplicarCorreccionesInduccion(seg), n -> {
            aviso(n + " correcciones aplicadas. Si ya habías faseado la semana, vuelve a fasear con la red neuronal: el historial cambió.");
            ventana.refrescarTodo();
        });
    }
}
