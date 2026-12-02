package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.ValorEtiquetado;
import java.awt.Color;
import java.awt.Dimension;
import java.util.List;

/** Vista A · «Centro de control»: tablero oscuro de monitoreo con tendencias, medidores y alertas. */
public class VistaCentroControl extends VistaDashboard {

    private static final Color INDIGO = new Color(0x818CF8);
    private static final Color CIAN = new Color(0x22D3EE);
    private static final Color VERDE = new Color(0x34D399);
    private static final Color AMBAR = new Color(0xFBBF24);
    private static final Color ROSA = new Color(0xFB7185);

    private final KpiTendencia kHh = new KpiTendencia("HH del corte", CIAN, Lamina.Tono.OSCURO);
    private final KpiTendencia kRegistros = new KpiTendencia("Registros en la BD", INDIGO, Lamina.Tono.OSCURO);
    private final KpiTendencia kFaseadas = new KpiTendencia("Filas faseadas", VERDE, Lamina.Tono.OSCURO);
    private final KpiTendencia kConfianza = new KpiTendencia("Confianza media", AMBAR, Lamina.Tono.OSCURO);
    private final KpiTendencia kRed = new KpiTendencia("Acierto de la red", ROSA, Lamina.Tono.OSCURO);
    private final GraficoArea hhCortes = new GraficoArea("Horas-hombre por corte", "Evolución semanal hasta el corte de trabajo", CIAN,
            Lamina.Tono.OSCURO);
    private final Medidor medidor = new Medidor("Salud del faseo", "Seguridad media de las decisiones y acierto de la red", Lamina.Tono.OSCURO);
    private final MapaCalorVista calor = new MapaCalorVista("Mapa de calor", "HH por faseo y día del corte", INDIGO, Lamina.Tono.OSCURO);
    private final ListaRevisar revisar = new ListaRevisar("Para revisar", "Decisiones con menor confianza", Lamina.Tono.OSCURO);

    public VistaCentroControl() {
        super("Centro de control", "Monitoreo en vivo del corte: tendencia, salud de la red y alertas.", Lamina.Tono.OSCURO);
        List<KpiTendencia> kpis = List.of(kHh, kRegistros, kFaseadas, kConfianza, kRed);
        for (int i = 0; i < kpis.size(); i++) {
            agregar(kpis.get(i), i, 0, 1, 1, 0);
        }
        hhCortes.setPreferredSize(new Dimension(700, 280));
        medidor.setPreferredSize(new Dimension(420, 280));
        calor.setPreferredSize(new Dimension(700, 330));
        revisar.setPreferredSize(new Dimension(420, 330));
        medidor.setMensajeVacio("Ejecuta la red neuronal para medir su salud");
        hhCortes.setMensajeVacio("Carga la BD para ver la evolución por corte");
        calor.setMensajeVacio("Carga la BD para ver el mapa de calor");
        agregar(hhCortes, 0, 1, 3, 1, 1);
        agregar(medidor, 3, 1, 2, 1, 1);
        agregar(calor, 0, 2, 3, 1, 1.2);
        agregar(revisar, 3, 2, 2, 1, 1.2);
    }

    @Override
    public String nombre() {
        return "Centro de control";
    }

    @Override
    protected void actualizar(DatosDashboard d) {
        List<Double> porCorte = d.getHhPorCorte().stream().map(ValorEtiquetado::valor).toList();
        String variacion = "";
        if (porCorte.size() > 1 && porCorte.get(porCorte.size() - 2) > 0) {
            double v = (porCorte.get(porCorte.size() - 1) / porCorte.get(porCorte.size() - 2) - 1) * 100;
            variacion = String.format(" · %+.0f%% vs anterior", v);
        }
        kHh.mostrar(Pincel.corto(d.getHhCorte()), d.getTrabajadores() + " trabajadores" + variacion, porCorte, Double.NaN);
        kRegistros.mostrar(Pincel.corto(d.getRegistros()), d.getCortes() + " cortes · " + d.getAnomalias() + " anomalías", List.of(), Double.NaN);
        if (d.getFilasFaseadas() < 0) {
            kFaseadas.mostrar(Pincel.corto(d.getFilasPorFasear()), "filas por fasear", List.of(), 0);
        } else {
            kFaseadas.mostrar(Pincel.corto(d.getFilasFaseadas()), "de " + d.getFilasPorFasear() + " por fasear",
                    List.of(), d.getFilasPorFasear() == 0 ? 1 : Math.min(1, d.getFilasFaseadas() / (double) d.getFilasPorFasear()));
        }
        kConfianza.mostrar(Pincel.pct(d.getConfianzaMedia(), 0), d.getNPorRevisar() + " decisiones por revisar", List.of(),
                Double.isNaN(d.getConfianzaMedia()) ? 0 : d.getConfianzaMedia());
        kRed.mostrar(Pincel.pct(d.getAciertoRed(), 1), Double.isNaN(d.getAciertoRed()) ? "red sin entrenar"
                : d.getRedEntradas() + " entradas · " + d.getRedOcultas() + " neuronas", d.getCurva().stream().map(DatosDashboard.PuntoCurva::acierto).toList(),
                Double.NaN);
        hhCortes.mostrar(d.getHhPorCorte(), " HH");
        medidor.mostrar(List.of(
                new Medidor.Indicador("Confianza", d.getConfianzaMedia(), "media de las decisiones", AMBAR),
                new Medidor.Indicador("Acierto", d.getAciertoRed(), d.isRedValidada() ? "en semanas no vistas" : "en entrenamiento", VERDE)));
        calor.mostrar(d.getMapaCalor());
        revisar.mostrar(d.getRevisar());
    }
}
