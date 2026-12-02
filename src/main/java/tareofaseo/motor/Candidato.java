package tareofaseo.motor;

/**
 * Un faseo candidato para la semana de un trabajador con sus componentes de puntaje
 * (historial, continuidad, brecha APU y afinidad). deficit es null si el faseo no tiene meta.
 */
public record Candidato(String faseo, double score, double hist, double cont, double need, double afin, Double deficit) {

    /** Valor del componente por nombre (hist, cont, need, afin). */
    public double componente(String nombre) {
        return switch (nombre) {
            case "hist" -> hist;
            case "cont" -> cont;
            case "need" -> need;
            case "afin" -> afin;
            default -> 0.0;
        };
    }
}
