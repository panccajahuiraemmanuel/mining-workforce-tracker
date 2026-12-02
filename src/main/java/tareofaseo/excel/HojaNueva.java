package tareofaseo.excel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Hoja que se va a crear dentro de un libro: celdas con valor y estilo, anchos, filtro y paneles. */
public class HojaNueva {

    /** Valor de celda que es una fórmula (por ejemplo "SUM(F2:F10)"). */
    public record Formula(String expresion) {
    }

    /** Celda a escribir. */
    public record Celda(Object valor, EstiloCelda estilo) {
    }

    /** Imagen PNG anclada en una celda (fila y columna desde 1), con su tamaño en píxeles. */
    public record Imagen(byte[] png, int fila, int col, int anchoPx, int altoPx, String nombre) {
    }

    /** Formato condicional nativo de Excel sobre un rango. */
    public record FormatoCondicional(String rango, Tipo tipo, String colorBajoRgb, String colorAltoRgb) {

        /** Barra de datos dentro de la celda o escala de color (mapa de calor). */
        public enum Tipo { BARRA_DATOS, ESCALA_COLOR }
    }

    private final String nombre;
    private final TreeMap<Integer, TreeMap<Integer, Celda>> celdas = new TreeMap<>();
    private final Map<Integer, Double> anchos = new TreeMap<>();
    private final List<String> combinaciones = new ArrayList<>();
    private final Map<Integer, Double> alturas = new TreeMap<>();
    private final List<FormatoCondicional> condicionales = new ArrayList<>();
    private final List<Imagen> imagenes = new ArrayList<>();
    private String autoFiltro;
    private boolean congelarPrimeraFila;
    private int congelarFilas;
    private int congelarColumnas;
    private boolean sinCuadricula;
    private String colorPestana;
    private boolean imprimirAjustado;
    private boolean imprimirHorizontal;
    private boolean activa;

    public HojaNueva(String nombre) {
        this.nombre = nombre.length() > 31 ? nombre.substring(0, 31) : nombre;
    }

    public void poner(int fila, int col, Object valor, EstiloCelda estilo) {
        celdas.computeIfAbsent(fila, k -> new TreeMap<>()).put(col, new Celda(valor, estilo));
    }

    /** Agrega una fila al final (ws.append). */
    public int agregarFila(List<?> valores, EstiloCelda estilo) {
        int fila = celdas.isEmpty() ? 1 : celdas.lastKey() + 1;
        for (int i = 0; i < valores.size(); i++) {
            poner(fila, i + 1, valores.get(i), estilo);
        }
        return fila;
    }

    public int getMaxFila() {
        return celdas.isEmpty() ? 0 : celdas.lastKey();
    }

    public void setAncho(int col, double ancho) {
        anchos.put(col, ancho);
    }

    public void setAutoFiltro(String rango) {
        this.autoFiltro = rango;
    }

    public void setCongelarPrimeraFila(boolean v) {
        this.congelarPrimeraFila = v;
    }

    /** Combina un rango de celdas, p. ej. "B2:D3". */
    public void combinar(String rango) {
        combinaciones.add(rango);
    }

    public void setAlto(int fila, double puntos) {
        alturas.put(fila, puntos);
    }

    /** Congela las primeras {@code filas} filas y {@code columnas} columnas. */
    public void congelar(int filas, int columnas) {
        this.congelarFilas = filas;
        this.congelarColumnas = columnas;
    }

    /** Oculta la cuadrícula (aspecto de tablero en vez de planilla). */
    public void setSinCuadricula(boolean v) {
        this.sinCuadricula = v;
    }

    /** Color RGB de la pestaña de la hoja. */
    public void setColorPestana(String rgb) {
        this.colorPestana = rgb;
    }

    /** Al imprimir, ajusta todas las columnas a una hoja A4 de ancho (vertical u horizontal). */
    public void setImprimirAjustado(boolean horizontal) {
        this.imprimirAjustado = true;
        this.imprimirHorizontal = horizontal;
    }

    boolean isImprimirAjustado() {
        return imprimirAjustado;
    }

    boolean isImprimirHorizontal() {
        return imprimirHorizontal;
    }

    /** Hoja que se muestra al abrir el libro. */
    public void setActiva(boolean v) {
        this.activa = v;
    }

    public void agregarFormatoCondicional(FormatoCondicional f) {
        condicionales.add(f);
    }

    public void agregarImagen(Imagen i) {
        imagenes.add(i);
    }

    public String getNombre() {
        return nombre;
    }

    TreeMap<Integer, TreeMap<Integer, Celda>> getCeldas() {
        return celdas;
    }

    Map<Integer, Double> getAnchos() {
        return anchos;
    }

    String getAutoFiltro() {
        return autoFiltro;
    }

    boolean isCongelarPrimeraFila() {
        return congelarPrimeraFila;
    }

    List<String> getCombinaciones() {
        return combinaciones;
    }

    Map<Integer, Double> getAlturas() {
        return alturas;
    }

    List<FormatoCondicional> getCondicionales() {
        return condicionales;
    }

    List<Imagen> getImagenes() {
        return imagenes;
    }

    int getCongelarFilas() {
        return congelarFilas;
    }

    int getCongelarColumnas() {
        return congelarColumnas;
    }

    boolean isSinCuadricula() {
        return sinCuadricula;
    }

    String getColorPestana() {
        return colorPestana;
    }

    boolean isActiva() {
        return activa;
    }

    List<Integer> filas() {
        return new ArrayList<>(celdas.keySet());
    }
}
