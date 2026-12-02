package tareofaseo;

import tareofaseo.asistente.AsistenteFaseo;
import tareofaseo.modelo.Mensaje;
import tareofaseo.motor.ModoCompletarLogico;
import tareofaseo.motor.ModoFaseo;
import tareofaseo.motor.ModoRedNeuronal;
import tareofaseo.motor.ParametrosFaseo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.ui.VentanaPrincipal;
import tareofaseo.util.Texto;
import java.nio.file.Path;
import javax.swing.SwingUtilities;

/**
 * Punto de entrada del sistema.
 * <pre>
 *   java -cp out tareofaseo.App [BD.xlsx [APU.xlsx]]                  → interfaz gráfica
 *   java -cp out tareofaseo.App --cli BD.xlsx APU.xlsx SALIDA.xlsx [--sin-induccion]
 * </pre>
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--cli".equals(args[0])) {
            consola(args);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            tareofaseo.ui.Tema.aplicar();
            VentanaPrincipal v = new VentanaPrincipal();
            v.setVisible(true);
            if (args.length > 0) {
                v.cargarArchivos(Path.of(args[0]), args.length > 1 ? Path.of(args[1]) : null);
            }
        });
    }

    /** Modo consola: carga, aplica reglas de inducción, ejecuta un modo y guarda el Excel. */
    private static void consola(String[] args) throws Exception {
        if (args.length < 4) {
            System.err.println("Uso: java -cp out tareofaseo.App --cli BD.xlsx APU.xlsx SALIDA.xlsx [--sin-induccion]");
            System.exit(2);
        }
        boolean induccion = true;
        for (int i = 4; i < args.length; i++) {
            if ("--sin-induccion".equals(args[i])) {
                induccion = false;
            }
        }
        SesionTrabajo s = new SesionTrabajo();
        s.setFuenteConclusiones(() -> new AsistenteFaseo(s).briefing());
        s.cargarBaseDatos(Path.of(args[1]));
        s.cargarApu(Path.of(args[2]));
        System.out.println("BD: " + s.getBd().tamanio() + " filas · corte de trabajo " + s.getTareo().getUltimoCorteTexto());
        if (induccion) {
            System.out.println("Reglas de inducción aplicadas: " + s.aplicarCorreccionesInduccion(false));
        }
        System.out.println("Entrenando la red neuronal con las semanas anteriores…");
        ModoFaseo m;
        if (s.entrenarRed(30, 64, 12) == null) {
            System.out.println("Sin historial suficiente para entrenar la red; uso el faseo por historial.");
            m = new ModoCompletarLogico(true, false);
        } else {
            m = new ModoRedNeuronal(s.getRedVigente(), ModoRedNeuronal.Alcance.VACIAS);
        }
        var res = s.ejecutarModo(m, ParametrosFaseo.porDefecto(s.jornadaPorDefecto()));
        System.out.println(res.getModo() + ": " + res.getDecisiones().size() + " filas decididas.");
        for (Mensaje msg : new AsistenteFaseo(s).briefing()) {
            System.out.println("[" + msg.nivel() + "] " + Texto.sinHtml(msg.texto())
                    + (msg.detalle() == null || msg.detalle().isEmpty() ? "" : "\n        " + Texto.sinHtml(msg.detalle())));
        }
        s.guardarExcel(Path.of(args[3]));
        System.out.println("Excel guardado en " + args[3]);
    }
}
