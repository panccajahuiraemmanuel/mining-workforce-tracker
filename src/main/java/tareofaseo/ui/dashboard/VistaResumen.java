package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.dashboard.ValorEtiquetado;
import tareofaseo.ui.graficos.Grafico;
import tareofaseo.ui.graficos.GraficoBarras;
import tareofaseo.ui.graficos.GraficoBarras.Barra;
import tareofaseo.ui.graficos.GraficoColumnas;
import tareofaseo.ui.graficos.GraficoDona;
import tareofaseo.ui.graficos.GraficoLineas;
import tareofaseo.ui.graficos.Serie;
import tareofaseo.ui.graficos.TarjetaKpi;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

/** Vista «Resumen»: el dashboard estilo presentación (números grandes, red neuronal y HH del corte). */
public class VistaResumen extends VistaDashboard {

    static final Color[] TONOS_CATEGORIA = {
        Grafico.INDIGO, new Color(0x6366F1), Grafico.INDIGO_CLARO, new Color(0xC7D2FE), Grafico.ROJO, new Color(0x94A3B8)
    };

    private final TarjetaKpi kRegistros = new TarjetaKpi("registros leídos", true);
    private final TarjetaKpi kFaseados = new TarjetaKpi("filas por fasear", false);
    private final TarjetaKpi kCorrecciones = new TarjetaKpi("correcciones acumuladas", false);
    private final TarjetaKpi kConfianza = new TarjetaKpi("seguridad promedio por decisión", false);
    private final TarjetaKpi kAcierto = new TarjetaKpi("acierto de la red neuronal", false);
    private final GraficoLineas curva = new GraficoLineas("Mientras más practica, más acierta",
            "Curva de aprendizaje de la red: % de acierto en la semana de prueba por época");
    private final GraficoBarras probabilidad = new GraficoBarras("Cómo decide la red", "Probabilidad media que da a cada faseo en el corte");
    private final GraficoBarras hhFaseo = new GraficoBarras("HH por faseo", "Horas-hombre del corte de trabajo");
    private final GraficoColumnas hhDia = new GraficoColumnas("HH por día", "Corte de trabajo frente al corte anterior");
    private final GraficoDona categorias = new GraficoDona("HH por categoría", "Capataz, operario, oficial y peón en el corte");
    private final GraficoBarras calidad = new GraficoBarras("Calidad por faseo", "Precisión de la red en la semana de prueba");

    public VistaResumen() {
        super("Resumen del corte", "Los números grandes, la red neuronal y las horas-hombre en una sola mirada.", Lamina.Tono.CLARO);
        curva.setMensajeVacio("Entrena la red en la pestaña «Red neuronal» para ver su curva");
        probabilidad.setMensajeVacio("Entrena la red para ver cómo reparte las probabilidades");
        calidad.setMensajeVacio("Entrena la red para medir su precisión por faseo");
        for (Grafico g : List.of(hhFaseo, hhDia, categorias)) {
            g.setMensajeVacio("Carga la BD de mano de obra para ver este gráfico");
        }
        JPanel kpis = new JPanel(new GridLayout(1, 5, 14, 0));
        kpis.setOpaque(false);
        for (TarjetaKpi k : List.of(kRegistros, kFaseados, kCorrecciones, kConfianza, kAcierto)) {
            kpis.add(k);
        }
        agregar(kpis, 0, 0, 3, 1, 0);
        agregar(curva, 0, 1, 1, 1, 1);
        agregar(probabilidad, 1, 1, 1, 1, 1);
        agregar(hhFaseo, 2, 1, 1, 1, 1);
        agregar(hhDia, 0, 2, 1, 1, 1);
        agregar(categorias, 1, 2, 1, 1, 1);
        agregar(calidad, 2, 2, 1, 1, 1);
    }

    @Override
    public String nombre() {
        return "Resumen";
    }

    @Override
    protected void actualizar(DatosDashboard d) {
        if (!d.isConDatos()) {
            for (TarjetaKpi k : List.of(kRegistros, kFaseados, kCorrecciones, kConfianza, kAcierto)) {
                k.mostrar("—", "Carga la BD");
            }
        } else {
            kRegistros.mostrar(Pincel.corto(d.getRegistros()), d.getCortes() + " cortes en la BD");
            if (d.getFilasFaseadas() < 0) {
                kFaseados.setEtiqueta("filas por fasear");
                kFaseados.mostrar(Pincel.corto(d.getFilasPorFasear()), "Aún sin fasear: usa la red neuronal");
            } else {
                kFaseados.setEtiqueta("filas faseadas por la red");
                kFaseados.mostrar(Pincel.corto(d.getFilasFaseadas()), "en esta corrida");
            }
            kCorrecciones.mostrar(Pincel.corto(d.getCorrecciones()), "se exportan todas al Excel");
            kConfianza.mostrar(Pincel.pct(d.getConfianzaMedia(), 0), Double.isNaN(d.getConfianzaMedia()) ? "Después de fasear" : "promedio del corte");
            kAcierto.mostrar(Pincel.pct(d.getAciertoRed(), 1), Double.isNaN(d.getAciertoRed()) ? "Entrena la red"
                    : d.isRedValidada() ? "en una semana que nunca vio" : "en sus datos de práctica");
        }
        List<String> ep = new ArrayList<>();
        List<Double> prec = new ArrayList<>();
        List<Double> perd = new ArrayList<>();
        for (DatosDashboard.PuntoCurva p : d.getCurva()) {
            ep.add(String.valueOf(p.epoca()));
            prec.add(p.acierto());
            perd.add(Math.min(100, p.perdida() * 100));
        }
        curva.mostrar(ep, ep.isEmpty() ? List.of()
                : List.of(new Serie("Acierto %", prec, Grafico.INDIGO), new Serie("Pérdida ×100", perd, Grafico.ROJO)), 100, "");
        probabilidad.mostrar(barras(d.getProbabilidadRed(), 13), "%", Double.NaN, true);
        List<Barra> cb = new ArrayList<>();
        for (ValorEtiquetado v : d.getCalidadRed()) {
            cb.add(new Barra(Pincel.sinPrefijo(v.etiqueta()), v.valor(), v.valor() >= 80 ? Grafico.INDIGO : v.valor() >= 50 ? Grafico.INDIGO_CLARO : Grafico.ROJO));
        }
        calidad.mostrar(cb, "%", 100, false);
        hhFaseo.mostrar(barras(d.getHhPorFaseo(), 10), "", Double.NaN, false);
        hhDia.mostrar(d.getDias(), seriesDia(d));
        categorias.mostrar(partesCategoria(d), "HH");
    }

    static List<Barra> barras(List<ValorEtiquetado> valores, int max) {
        List<Barra> b = new ArrayList<>();
        for (ValorEtiquetado v : valores.subList(0, Math.min(max, valores.size()))) {
            b.add(new Barra(Pincel.sinPrefijo(v.etiqueta()), v.valor(), v.color() == null ? null : Pincel.color(v.color())));
        }
        return b;
    }

    static List<Serie> seriesDia(DatosDashboard d) {
        if (d.getHhDiaActual().isEmpty()) {
            return List.of();
        }
        List<Serie> s = new ArrayList<>();
        s.add(new Serie("Corte " + d.getCorteTexto(), d.getHhDiaActual(), Grafico.INDIGO));
        if (!d.getHhDiaAnterior().isEmpty()) {
            s.add(new Serie("Anterior " + d.getCorteAnteriorTexto(), d.getHhDiaAnterior(), new Color(0xC7D2FE)));
        }
        return s;
    }

    static List<Barra> partesCategoria(DatosDashboard d) {
        List<Barra> bc = new ArrayList<>();
        double otros = 0;
        List<ValorEtiquetado> cats = d.getPorCategoria();
        for (int i = 0; i < cats.size(); i++) {
            if (i < TONOS_CATEGORIA.length - 1) {
                String c = cats.get(i).etiqueta();
                bc.add(new Barra(c.isEmpty() ? c : c.charAt(0) + c.substring(1).toLowerCase(), cats.get(i).valor(), TONOS_CATEGORIA[i]));
            } else {
                otros += cats.get(i).valor();
            }
        }
        if (otros > 0) {
            bc.add(new Barra("Otros", otros, TONOS_CATEGORIA[TONOS_CATEGORIA.length - 1]));
        }
        return bc;
    }
}
