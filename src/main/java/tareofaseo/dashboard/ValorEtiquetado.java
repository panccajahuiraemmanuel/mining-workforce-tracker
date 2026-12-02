package tareofaseo.dashboard;

/** Un valor con su etiqueta y un color opcional (RGB sin #): la unidad de todos los gráficos. */
public record ValorEtiquetado(String etiqueta, double valor, String color) {

    public ValorEtiquetado(String etiqueta, double valor) {
        this(etiqueta, valor, null);
    }
}
