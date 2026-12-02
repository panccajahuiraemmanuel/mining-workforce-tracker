package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.FrenteApu;
import tareofaseo.ui.graficos.GraficoColumnas;
import tareofaseo.ui.graficos.GraficoDona;
import java.awt.Dimension;
import java.util.List;

/** Vista B · «Frentes vs APU»: cada frente civil contra su meta, variación por faseo y composición de cuadrillas. */
public class VistaFrentesApu extends VistaDashboard {

    private final List<TarjetaFrente> frentes = List.of(new TarjetaFrente(), new TarjetaFrente(), new TarjetaFrente());
    private final BarrasComparadas otros = new BarrasComparadas("Todos los frentes: corte actual vs anterior",
            "HH por faseo y su variación (rojo sube, verde baja)", Lamina.Tono.CLARO);
    private final GraficoDona categorias = new GraficoDona("HH por categoría", "Reparto de la cuadrilla en el corte");
    private final BarrasApiladas composicion = new BarrasApiladas("Composición de las cuadrillas",
            "HH por categoría en los frentes con más horas", Lamina.Tono.CLARO);
    private final GraficoColumnas hhDia = new GraficoColumnas("HH por día", "Corte actual frente al anterior");

    public VistaFrentesApu() {
        super("Frentes vs APU", "¿Cada frente civil está dentro de la meta del presupuesto? Semáforo, variación y cuadrillas.",
                Lamina.Tono.CLARO);
        for (int i = 0; i < frentes.size(); i++) {
            agregar(frentes.get(i), i, 0, 1, 1, 0);
        }
        otros.setPreferredSize(new Dimension(760, 300));
        composicion.setPreferredSize(new Dimension(760, 280));
        categorias.setPreferredSize(new Dimension(380, 300));
        hhDia.setPreferredSize(new Dimension(380, 280));
        otros.setMensajeVacio("Carga la BD para comparar los frentes");
        composicion.setMensajeVacio("Carga la BD para ver las cuadrillas");
        agregar(otros, 0, 1, 2, 1, 1);
        agregar(categorias, 2, 1, 1, 1, 1);
        agregar(composicion, 0, 2, 2, 1, 1);
        agregar(hhDia, 2, 2, 1, 1, 1);
    }

    @Override
    public String nombre() {
        return "Frentes vs APU";
    }

    @Override
    protected void actualizar(DatosDashboard d) {
        List<FrenteApu> f = d.getFrentes();
        for (int i = 0; i < frentes.size(); i++) {
            frentes.get(i).setMensajeVacio(d.isConDatos() ? "Ejecuta la red neuronal con el APU cargado" : "Carga la BD y el APU");
            frentes.get(i).mostrar(i < f.size() ? f.get(i) : null);
        }
        otros.mostrar(d.getHhPorFaseo(), d.getHhPorFaseoAnterior());
        categorias.mostrar(VistaResumen.partesCategoria(d), "HH");
        composicion.mostrar(d.getComposicion());
        hhDia.mostrar(d.getDias(), VistaResumen.seriesDia(d));
    }
}
