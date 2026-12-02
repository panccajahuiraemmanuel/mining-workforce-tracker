package tareofaseo.ui;

import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.asistente.AsistenteFaseo;
import tareofaseo.sesion.SesionTrabajo;
import javax.swing.JLabel;

/** Pestaña «Diagnóstico por persona y APU»: historial individual, anomalías, matriz de oficios y APU completo. */
public class PanelDiagnostico extends PanelSeccion {

    private final JLabel titulo1 = new JLabel();
    private final TablaDatos historial = new TablaDatos();
    private final TablaDatos anomalias = new TablaDatos();
    private final TablaDatos cargos = new TablaDatos();
    private final TablaDatos apuFaseos = new TablaDatos();
    private final TablaDatos cortes = new TablaDatos();
    private final TablaDatos partidas = new TablaDatos();

    public PanelDiagnostico(SesionTrabajo sesion, VentanaPrincipal v) {
        super(sesion, v);
        add(seccion("Verificación del historial real por persona, anomalías y APU", "Inspecciona el historial exacto de cada trabajador antes y después de fasear."),
                java.awt.BorderLayout.NORTH);
        add(columna(titulo1, bloqueTabla("", historial, 320),
                bloqueTabla("2. Filas con albañiles / especialistas mal asignados en el archivo subido", anomalias, 200),
                bloqueTabla("3. Matriz de oficios y bloqueos (aprendida de todo el Excel BD)", cargos, 240),
                bloqueTabla("4. Resumen completo del APU (todos los faseos y cuadrillas)", apuFaseos, 220),
                bloqueTabla("5. Evolución histórica de cortes", cortes, 200),
                bloqueTabla("6. Partidas del APU", partidas, 260)), java.awt.BorderLayout.CENTER);
    }

    @Override
    public String titulo() {
        return "Diagnóstico por persona y APU";
    }

    @Override
    public void refrescar() {
        ResultadoTareo t = sesion.getTareo();
        if (t != null) {
            titulo1.setText("<html><b>1. Historial individual del personal del bloque amarillo (" + t.getRangoFechasAmarillas() + ")</b></html>");
            historial.mostrar(t.getHistorialPersonas());
            anomalias.mostrar(AsistenteFaseo.anomalias(t));
            cargos.mostrar(t.getMatrizCargos());
            cortes.mostrar(t.getCortesVista());
        }
        if (sesion.getApu() != null) {
            apuFaseos.mostrar(sesion.getApu().getTablaFaseos());
            partidas.mostrar(sesion.getApu().getTablaPartidas());
        }
    }
}
