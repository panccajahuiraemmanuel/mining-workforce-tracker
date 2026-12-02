package tareofaseo.analisis;

import tareofaseo.reglas.MapaHistorico;
import tareofaseo.util.Tabla;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

/**
 * Resultado de analizar la BD para un corte de trabajo (diccionario "tareo" del Python).
 * Sus campos los llena {@link AnalizadorTareo} (mismo paquete), así se evita un constructor de 30 parámetros.
 */
public class ResultadoTareo {

    /** Clave faseo + categoría para medianas e históricos. */
    public record ClaveFaseoCategoria(String faseo, String categoria) {
    }

    int totalFilas;
    int totalCortes;
    LocalDate ultimoCorte;
    LocalDate corteAnterior;
    String rangoFechasUltimo;
    String rangoFechasAmarillas;
    int nVacias;
    int nAmarillasColor;
    int nBloqueAmarillo;
    double hhBloqueAmarillo;
    int filaMinAmarilla;
    int filaMaxAmarilla;
    int filaMinUltimo;
    int filaMaxUltimo;
    double hhTotalUltimoCorte;
    double costoTotalUltimoCorte;
    MapaHistorico historico;
    Map<String, PerfilHistorico> perfiles;
    Tabla historialPersonas;
    Tabla matrizCargos;
    Tabla anomaliasBlancas;
    Tabla anomaliasAmarillas;
    Set<Integer> filasAnomaliasBlancas;
    Set<Integer> filasAnomaliasAmarillas;
    Tabla cortesVista;
    Map<ClaveFaseoCategoria, Double> medianaHistCat;
    Map<String, Double> medianaHistFaseo;
    Map<String, Double> hhAntFaseo;
    Map<String, Map<String, Double>> pctHistCat;

    ResultadoTareo() {
    }

    public PerfilHistorico perfil(String dniKey) {
        return perfiles.getOrDefault(dniKey, PerfilHistorico.VACIO);
    }

    public String getUltimoCorteTexto() {
        return ultimoCorte == null ? "Sin fecha" : tareofaseo.util.Fechas.corta(ultimoCorte);
    }

    public String getUltimoCorteEtiqueta() {
        return ultimoCorte == null ? "Corte" : tareofaseo.util.Fechas.formato(ultimoCorte, "dd_MM", "Corte");
    }

    public String getCorteAnteriorTexto() {
        return corteAnterior == null ? "—" : tareofaseo.util.Fechas.corta(corteAnterior);
    }

    public int getTotalFilas() {
        return totalFilas;
    }

    public int getTotalCortes() {
        return totalCortes;
    }

    public LocalDate getUltimoCorte() {
        return ultimoCorte;
    }

    public LocalDate getCorteAnterior() {
        return corteAnterior;
    }

    public String getRangoFechasUltimo() {
        return rangoFechasUltimo;
    }

    public String getRangoFechasAmarillas() {
        return rangoFechasAmarillas;
    }

    public int getNVacias() {
        return nVacias;
    }

    public int getNAmarillasColor() {
        return nAmarillasColor;
    }

    public int getNBloqueAmarillo() {
        return nBloqueAmarillo;
    }

    public double getHhBloqueAmarillo() {
        return hhBloqueAmarillo;
    }

    public int getFilaMinAmarilla() {
        return filaMinAmarilla;
    }

    public int getFilaMaxAmarilla() {
        return filaMaxAmarilla;
    }

    public double getHhTotalUltimoCorte() {
        return hhTotalUltimoCorte;
    }

    public double getCostoTotalUltimoCorte() {
        return costoTotalUltimoCorte;
    }

    public MapaHistorico getHistorico() {
        return historico;
    }

    public Map<String, PerfilHistorico> getPerfiles() {
        return perfiles;
    }

    public Tabla getHistorialPersonas() {
        return historialPersonas;
    }

    public Tabla getMatrizCargos() {
        return matrizCargos;
    }

    public Tabla getAnomaliasBlancas() {
        return anomaliasBlancas;
    }

    public Tabla getAnomaliasAmarillas() {
        return anomaliasAmarillas;
    }

    public Set<Integer> getFilasAnomaliasBlancas() {
        return filasAnomaliasBlancas;
    }

    public Set<Integer> getFilasAnomaliasAmarillas() {
        return filasAnomaliasAmarillas;
    }

    public Tabla getCortesVista() {
        return cortesVista;
    }

    public Map<ClaveFaseoCategoria, Double> getMedianaHistCat() {
        return medianaHistCat;
    }

    public Map<String, Double> getMedianaHistFaseo() {
        return medianaHistFaseo;
    }

    public Map<String, Double> getHhAntFaseo() {
        return hhAntFaseo;
    }

    public Map<String, Map<String, Double>> getPctHistCat() {
        return pctHistCat;
    }
}
