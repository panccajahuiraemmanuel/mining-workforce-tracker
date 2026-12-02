package tareofaseo.motor;

import tareofaseo.analisis.AnalizadorTareo;
import tareofaseo.analisis.PerfilHistorico;
import tareofaseo.analisis.ResultadoTareo;
import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Faseo por historial (respaldo cuando no hay historial suficiente para entrenar la red): completa y limpia solo el bloque amarillo con una cascada de 3 niveles:
 * N1 continuidad con los días blancos, N2 especialidad exclusiva, N3 motor semanal (ejecutar_modo_completar_logico).
 */
public class ModoCompletarLogico extends ModoFaseo {

    private final boolean reprocesarAmarillas;
    private final boolean sanearAnomaliasBlancas;

    public ModoCompletarLogico(boolean reprocesarAmarillas, boolean sanearAnomaliasBlancas) {
        this.reprocesarAmarillas = reprocesarAmarillas;
        this.sanearAnomaliasBlancas = sanearAnomaliasBlancas;
    }

    @Override
    public String nombre() {
        return "Faseo por historial (sin red neuronal)";
    }

    @Override
    protected Set<Integer> seleccionarObjetivo(BaseDatosTareo df, ResultadoTareo tareo, LocalDate corte) {
        Set<Integer> obj = new HashSet<>();
        for (RegistroTareo r : df.delCorte(corte)) {
            boolean incluir = r.esFaseoVacio()
                    || (reprocesarAmarillas && r.tieneColorAmarillo())
                    || ReglasEtiqueta.violaReglaEtiqueta(r, df.isTieneEtiqueta(), true);
            if (incluir) {
                obj.add(r.getFilaExcel());
            }
        }
        if (sanearAnomaliasBlancas) {
            obj.addAll(tareo.getFilasAnomaliasBlancas());
        }
        obj.addAll(tareo.getFilasAnomaliasAmarillas());
        return obj;
    }

    @Override
    protected void asignar(List<BloqueSemanal> bloques, Contexto ctx) {
        Map<String, String> fijoValido = faseoBlancoValidoPorDni(ctx);
        for (BloqueSemanal b : bloques) {
            List<String> perm = b.regla().getPermitidos();
            PerfilHistorico perf = ctx.tareo().perfil(b.dniKey());

            // NIVEL 1: continuidad semanal exacta desde los días blancos válidos del MISMO corte
            String fSemana = fijoValido.get(b.dniKey());
            if (fSemana != null && perm.contains(fSemana)) {
                asignarBloque(b, fSemana, "N1 · Continuidad semanal (mismo faseo que días blancos · " + b.regla().getFamilia() + ")", 98.0, ctx);
                ctx.estado().registrarTraza(b.dniKey(), new Traza("N1 Continuidad", fSemana, 98.0,
                        "Ya trabajó " + Texto.corto(fSemana) + " en los días blancos de esta semana; se mantiene para no generar saltos.",
                        List.of(), null, perf.totalDiasHist()));
                continue;
            }
            // NIVEL 2: especialidad exclusiva
            if (b.regla().isExclusivo()) {
                String ultV = perf.corteAntFaseo() != null ? perf.corteAntFaseo() : perf.ultimoValido();
                String fSel = (ultV != null && perm.contains(ultV) && !Catalogo.INDUCCION.equals(ultV)) ? ultV : b.regla().getDefecto();
                asignarBloque(b, fSel, "N2 · Especialidad estricta (" + b.regla().getFamilia() + ")", 96.0, ctx);
                ctx.estado().registrarTraza(b.dniKey(), new Traza("N2 Especialidad", fSel, 96.0,
                        "Oficio exclusivo (" + b.regla().getFamilia() + "): solo puede ir a "
                                + perm.stream().map(Texto::corto).collect(Collectors.joining(", ")) + ".",
                        List.of(), null, perf.totalDiasHist()));
                continue;
            }
            // NIVEL 3: bloque semanal único guiado por historial + corte anterior + brecha APU + oficio
            SelectorFaseoSemanal.Decision d = selector.elegir(b.categoria(), b.hh(), b.regla(), perf, ctx.contabilidad());
            d.traza().setNivel("N3 Motor");
            ctx.estado().registrarTraza(b.dniKey(), d.traza());
            asignarBloque(b, d.faseo(), "N3 · Bloque semanal · " + d.motivo(), d.confianza(), ctx);
        }
    }

    /** Último faseo válido (no inducción) de los días blancos de cada trabajador en el mismo corte. */
    private Map<String, String> faseoBlancoValidoPorDni(Contexto ctx) {
        List<RegistroTareo> fijos = new ArrayList<>(ctx.fijos());
        fijos.sort(AnalizadorTareo.POR_FECHA);
        Map<String, String> out = new HashMap<>();
        Agrupador.agrupar(fijos, RegistroTareo::getDniKey).forEach((dk, g) -> {
            String ultimo = null;
            for (RegistroTareo r : g) {
                String f = r.faseoTexto();
                if (!Catalogo.INDUCCION.equals(f)
                        && clasificador.validar(r.getPuesto(), r.getArea(), r.categoria(), f, ctx.tareo().getHistorico()).valida()) {
                    ultimo = f;
                }
            }
            if (ultimo != null) {
                out.put(dk, ultimo);
            }
        });
        return out;
    }
}
