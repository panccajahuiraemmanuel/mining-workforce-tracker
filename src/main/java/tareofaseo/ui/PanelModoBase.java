package tareofaseo.ui;

import tareofaseo.asistente.AsistenteFaseo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.motor.MetaFaseo;
import tareofaseo.motor.ModoFaseo;
import tareofaseo.motor.ResultadoFaseo;
import tareofaseo.sesion.SesionTrabajo;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;

/**
 * Base de las pestañas que ejecutan un modo de faseo: formulario de parámetros, botón de ejecución y
 * la vista de resultados (conclusiones, KPIs de ingeniería, balance de cuadrilla y auditoría por trabajador).
 */
public abstract class PanelModoBase extends PanelSeccion {

    protected final ParametrosForm parametros = new ParametrosForm();
    protected final JPanel opciones = new JPanel(new java.awt.GridLayout(0, 1));
    protected final JButton ejecutar = new JButton();
    private final VistaMensajes conclusiones = new VistaMensajes();
    private final JLabel kpis = new JLabel();
    private final TablaDatos balance = new TablaDatos();
    private final TablaDatos auditoria = new TablaDatos();

    protected PanelModoBase(SesionTrabajo sesion, VentanaPrincipal v, String titulo, String subtitulo) {
        super(sesion, v);
        Tema.primario(ejecutar);
        ejecutar.addActionListener(e -> ejecutarModo());
        JPanel norte = new JPanel(new BorderLayout());
        norte.add(seccion(titulo, subtitulo), BorderLayout.NORTH);
        JPanel form = new JPanel(new BorderLayout());
        form.add(parametros, BorderLayout.NORTH);
        form.add(opciones, BorderLayout.CENTER);
        form.add(fila(ejecutar), BorderLayout.SOUTH);
        norte.add(form, BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);
        JScrollPane sc = new JScrollPane(conclusiones);
        sc.setPreferredSize(new Dimension(500, 250));
        JPanel der = new JPanel(new BorderLayout());
        der.add(kpis, BorderLayout.NORTH);
        der.add(balance.conScroll(), BorderLayout.CENTER);
        JSplitPane arriba = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sc, der);
        arriba.setResizeWeight(0.5);
        JSplitPane todo = new JSplitPane(JSplitPane.VERTICAL_SPLIT, arriba, auditoria.conScroll());
        todo.setResizeWeight(0.55);
        add(todo, BorderLayout.CENTER);
    }

    /** Prefijo del nombre del modo cuyos resultados muestra el panel («» = cualquiera). */
    protected abstract String prefijoModo();

    /** Crea el modo con las opciones elegidas, o null si el usuario no confirmó. */
    protected abstract ModoFaseo crearModo();

    /** Algunos modos requieren algo más que BD y APU (p. ej. la red). */
    protected boolean disponible() {
        return sesion.listos();
    }

    protected void actualizarOpciones() {
    }

    @Override
    public void refrescar() {
        boolean ok = disponible();
        ejecutar.setEnabled(ok);
        if (sesion.getApu() != null) {
            parametros.setJornada(sesion.jornadaPorDefecto());
        }
        actualizarOpciones();
        ResultadoFaseo res = sesion.getResultado();
        if (res != null && res.getModo().startsWith(prefijoModo())) {
            conclusiones.mostrar("Conclusiones de la corrida", new AsistenteFaseo(sesion).briefing(null, null, res));
            kpis.setText(kpis(res));
            balance.mostrar(res.getBalance());
            auditoria.mostrar(res.getAuditoria());
        } else {
            conclusiones.mostrar("Conclusiones de la corrida", java.util.List.of(tareofaseo.modelo.Mensaje.info(
                    ok ? "Configura los parámetros y ejecuta el modo." : "Carga arriba el Excel de mano de obra (BD) y el APU para comenzar.", "")));
            kpis.setText(" ");
            balance.mostrar(Tabla.vacia());
            auditoria.mostrar(Tabla.vacia());
        }
    }

    /** mostrar_kpis_ingenieria: tarjetas de Concreto, Acero y Encofrado y reparto del bloque civil. */
    private String kpis(ResultadoFaseo res) {
        int nPost = res.getAnomaliasPost() == null ? 0 : res.getAnomaliasPost().tamanio();
        StringBuilder sb = new StringBuilder("<html><b>").append(res.getModo()).append(" · Corte ").append(sesion.getTareo().getUltimoCorteTexto())
                .append("</b> · ").append(nPost == 0 ? "QA Cargos: 0 albañiles/especialistas en Mov. Tierras"
                        : "QA: 0 errores en asignadas · " + nPost + " en celdas blancas originales").append("<table cellpadding='4'><tr>");
        double tot = 0;
        for (String f : Catalogo.FASEOS_CIVILES) {
            MetaFaseo m = res.getMetas().get(f);
            if (m == null) {
                continue;
            }
            tot += m.getHhAsignadasBd();
            sb.append("<td style='border-left:4px solid ").append(Catalogo.COLOR_FASEO.getOrDefault(f, "#888")).append("'><b>").append(Texto.corto(f))
                    .append("</b> ").append(m.getPfApu() > 0 ? "PF " + Texto.fijo(m.getPfApu(), 2) : "PF —").append("<br>")
                    .append(Texto.miles(m.getMetrado(), 2)).append(" ").append(m.getUnidad()).append(" · APU ").append(Texto.fijo(m.getRatioApu(), 4))
                    .append(" | Real ").append(Texto.fijo(m.getRatioReal(), 4)).append(" HH/und<br><b style='font-size:14px'>")
                    .append(Texto.miles(m.getHhAsignadasBd())).append("</b> HH en BD<br>APU teórico: ").append(Texto.miles(m.getHhApuReal(), 1))
                    .append(" HH · Corte ant.: ").append(Texto.miles(m.getHhHistRef())).append(" HH<br>Personal asignado: ")
                    .append(m.getPersonasAsignadas()).append(" trabajadores</td>");
        }
        sb.append("</tr></table>");
        if (tot > 0) {
            sb.append("Distribución del bloque civil (").append(Texto.miles(tot)).append(" HH): ");
            for (String f : Catalogo.FASEOS_CIVILES) {
                MetaFaseo m = res.getMetas().get(f);
                if (m != null) {
                    sb.append(Texto.corto(f)).append(" ").append(Texto.fijo(m.getHhAsignadasBd() / tot * 100, 1)).append("%  ");
                }
            }
        }
        sb.append("<br><b>Balance de cuadrilla · ").append(res.getNBalance()).append(" reasignaciones</b></html>");
        return sb.toString();
    }

    protected void ejecutarModo() {
        ModoFaseo modo = crearModo();
        if (modo == null) {
            return;
        }
        Supplier<tareofaseo.motor.ParametrosFaseo> p = parametros::leer;
        enSegundoPlano("Ejecutando " + modo.nombre() + "…", () -> sesion.ejecutarModo(modo, p.get()), res -> {
            aviso(res.getModo() + " completado: " + Texto.miles(res.getDecisiones().size()) + " filas faseadas. Revisa «Asistente» para las conclusiones.");
            ventana.refrescarTodo();
        });
    }
}
