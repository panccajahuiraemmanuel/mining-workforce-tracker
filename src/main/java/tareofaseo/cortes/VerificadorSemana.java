package tareofaseo.cortes;

import tareofaseo.modelo.BaseDatosTareo;
import tareofaseo.modelo.Catalogo;
import tareofaseo.modelo.RegistroTareo;
import tareofaseo.reglas.ClasificadorOficios;
import tareofaseo.reglas.MapaHistorico;
import tareofaseo.reglas.ReglasEtiqueta;
import tareofaseo.util.Agrupador;
import tareofaseo.util.Fechas;
import tareofaseo.util.Tabla;
import tareofaseo.util.Texto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Sección 7-F: semáforo de reglas de una semana y cambios del sistema frente al archivo original. */
public class VerificadorSemana {

    /** Tabla de reglas (✅ / ❌ / ⚠️) y filas Excel que fallan en cada regla. */
    public record Resultado(Tabla reglas, Map<String, Set<Integer>> fallas) {
    }

    private final ClasificadorOficios clasificador = ClasificadorOficios.getInstancia();

    public Resultado verificar(BaseDatosTareo bd, LocalDate corte, MapaHistorico hist, double jornada) {
        PeriodoCorte p = PeriodoCorte.de(corte);
        List<RegistroTareo> d = bd.delCorte(corte);
        boolean etq = bd.isTieneEtiqueta();
        Tabla filas = new Tabla();
        Map<String, Set<Integer>> fallas = new LinkedHashMap<>();
        Semaforo s = new Semaforo(d, filas, fallas);

        s.regla("ANTAUTA siempre en MO. Induccion personal", "Obligatoria (etiqueta)",
                r -> ReglasEtiqueta.esAntautaSinInduccion(r, etq, false),
                "Todo el personal en ANTAUTA está en Inducción.", "Hay personal en ANTAUTA cargado en otro faseo.", "❌");
        s.regla("MINA T. DÍA / T. NOCHE nunca en Inducción", "Obligatoria (etiqueta)", r -> ReglasEtiqueta.esFalsaInduccion(r, etq),
                "Nadie en turno de mina está en Inducción.", "Hay personal en turno de mina cargado como Inducción.", "❌");
        s.regla("Sin celdas de faseo vacías", "Obligatoria", RegistroTareo::esFaseoVacio,
                "Todas las filas tienen faseo.", "Faltan faseos por llenar.", "❌");
        s.regla("Oficio compatible con el faseo", "Oficio", r -> !r.esFaseoVacio()
                        && !clasificador.validar(r.getPuesto(), r.getArea(), r.categoriaNormalizada(), r.faseoTexto(), hist).valida(),
                "Ningún oficio está en un faseo prohibido.",
                "Hay oficios en faseos no permitidos (p. ej. albañil en Mov. Tierras). Con la política estricta se revisan como sugerencia en «Auditoría semanal».", "❌");
        s.regla("Fechas dentro del periodo", "Control", r -> r.getFecha() != null && !p.contiene(r.getFecha()),
                "Todas las fechas están entre " + Fechas.diaMes(p.inicio()) + " y " + Fechas.diaMes(p.fin()) + ".",
                "Hay fechas fuera del periodo del corte.", "❌");
        Set<Integer> dups = AnalizadorCortes.filasDuplicadas(d);
        s.regla("Sin filas duplicadas", "Control", r -> dups.contains(r.getFilaExcel()), "No hay duplicados.", "Hay filas repetidas.", "❌");
        Set<Integer> exceso = AnalizadorCortes.filasConHhExcesivas(d, jornada);
        s.regla("Máximo " + Texto.fijo(1.3 * jornada, 0) + " HH por persona-día", "Control", r -> exceso.contains(r.getFilaExcel()),
                "Ninguna persona supera la jornada razonable.", "Hay persona-días con HH excesivas.", "⚠️");

        Set<Integer> sinCap = new HashSet<>();
        List<String> faltanCap = new ArrayList<>();
        for (String f : Catalogo.FASEOS_CIVILES) {
            List<RegistroTareo> g = d.stream().filter(r -> f.equals(r.getFaseo())).toList();
            double hh = g.stream().mapToDouble(RegistroTareo::getHh).sum();
            double cap = g.stream().filter(r -> "CAPATAZ".equals(r.categoriaNormalizada())).mapToDouble(RegistroTareo::getHh).sum();
            if (hh >= 2 * jornada && cap == 0) {
                faltanCap.add(Texto.corto(f));
                g.forEach(r -> sinCap.add(r.getFilaExcel()));
            }
        }
        s.regla("Capataz en frentes civiles activos", "Control", r -> sinCap.contains(r.getFilaExcel()),
                "Concreto, Encofrado y Acero activos tienen capataz.", "Sin capataz: " + String.join(", ", faltanCap) + ".", "⚠️");

        List<RegistroTareo> nd = d.stream().filter(r -> !r.esFaseoVacio() && !Catalogo.INDUCCION.equals(r.faseoTexto())).toList();
        Set<String> conSaltos = new HashSet<>();
        Agrupador.agrupar(nd, RegistroTareo::getDniKey).forEach((dk, g) -> {
            if (g.stream().map(RegistroTareo::getFaseo).filter(Objects::nonNull).distinct().count() > 1) {
                conSaltos.add(dk);
            }
        });
        s.regla("Un solo faseo por trabajador (sin contar Inducción)", "Control", r -> conSaltos.contains(r.getDniKey()),
                "Cada trabajador tiene un único faseo operativo en la semana.", conSaltos.size() + " trabajadores cambian de faseo en la semana.", "⚠️");
        return new Resultado(filas, fallas);
    }

    /** Acumula las filas del semáforo (la closure regla() de Python). */
    private record Semaforo(List<RegistroTareo> d, Tabla filas, Map<String, Set<Integer>> fallas) {
        void regla(String nombre, String tipo, Predicate<RegistroTareo> falla, String notaOk, String notaMal, String nivelMal) {
            List<RegistroTareo> mal = d.stream().filter(falla).toList();
            fallas.put(nombre, mal.stream().map(RegistroTareo::getFilaExcel).collect(Collectors.toCollection(TreeSet::new)));
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("Regla", nombre);
            f.put("Tipo", tipo);
            f.put("Estado", mal.isEmpty() ? "✅" : nivelMal);
            f.put("Casos", mal.size());
            f.put("HH afectadas", mal.stream().mapToDouble(RegistroTareo::getHh).sum());
            f.put("Lectura", mal.isEmpty() ? notaOk : notaMal);
            filas.agregar(f);
        }
    }

    /** cambios_vs_original: qué cambió el sistema en la semana respecto al archivo original. */
    public Tabla cambiosVsOriginal(BaseDatosTareo actual, BaseDatosTareo original, LocalDate corte, Set<Integer> filasNaranja) {
        Tabla t = new Tabla();
        Set<Integer> naranja = filasNaranja == null ? Set.of() : filasNaranja;
        for (RegistroTareo a : actual.delCorte(corte)) {
            RegistroTareo o = original.porFila(a.getFilaExcel());
            String fA = a.getFaseo() == null ? "(vacío)" : a.getFaseo();
            String fO = o == null || o.getFaseo() == null || "nan".equals(o.getFaseo()) ? "(vacío)" : o.getFaseo();
            LocalDate cO = o == null ? null : o.getCorte();
            if (fA.equals(fO) && Objects.equals(cO, a.getCorte())) {
                continue;
            }
            String motivo = naranja.contains(a.getFilaExcel()) ? "🟧 Regla de inducción (ANTAUTA / MINA)"
                    : "(vacío)".equals(fO) ? "🟨 Celda vacía llenada"
                    : fO.equals(fA) ? "📅 FECHA CORTE corregida" : "🟨 Corrección del sistema";
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("FILA_EXCEL", a.getFilaExcel());
            f.put("FECHA", Fechas.formato(a.getFecha(), "dd/MM/yy", ""));
            f.put("DNI", a.getDni());
            f.put("APELLIDOS Y NOMBRES", a.getNombre());
            f.put("PUESTO", a.getPuesto());
            f.put("RECURSO PPTO", a.getRecursoPpto());
            if (actual.isTieneEtiqueta()) {
                f.put("ETIQUETA", a.getEtiqueta());
            }
            f.put("HH", a.getHh());
            f.put("FASEO ORIGINAL", fO);
            f.put("FASEO ACTUAL", fA);
            f.put("CORTE ORIGINAL", Fechas.formato(cO, "dd/MM/yy", "NaT"));
            f.put("MOTIVO", motivo);
            t.agregar(f);
        }
        return t;
    }
}
