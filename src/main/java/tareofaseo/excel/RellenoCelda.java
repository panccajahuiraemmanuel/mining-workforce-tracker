package tareofaseo.excel;

import java.util.Set;

/** Relleno (fill) de una celda de Excel. Sabe decir si es "amarillo" (es_color_amarillo_excel). */
public class RellenoCelda {

    private static final Set<Integer> INDICES_AMARILLOS = Set.of(5, 13, 19, 27, 43, 44, 51);

    private final String tipoPatron;
    private final String rgb;
    private final Integer indexado;

    public RellenoCelda(String tipoPatron, String rgb, Integer indexado) {
        this.tipoPatron = tipoPatron;
        this.rgb = rgb;
        this.indexado = indexado;
    }

    public boolean esSolido() {
        return "solid".equals(tipoPatron);
    }

    /** Detecta cualquier relleno amarillo real (RGB por distancia de color o índice de paleta). */
    public boolean esAmarillo() {
        if (!esSolido()) {
            return false;
        }
        if (indexado != null && INDICES_AMARILLOS.contains(indexado)) {
            return true;
        }
        if (rgb != null && rgb.length() >= 6) {
            String hex6 = rgb.toUpperCase().substring(rgb.length() - 6);
            try {
                int r = Integer.parseInt(hex6.substring(0, 2), 16);
                int g = Integer.parseInt(hex6.substring(2, 4), 16);
                int b = Integer.parseInt(hex6.substring(4, 6), 16);
                return r >= 200 && g >= 175 && b <= 155;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }

    public String getRgb() {
        return rgb;
    }
}
