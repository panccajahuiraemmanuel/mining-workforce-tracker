package tareofaseo.modelo;

/**
 * Mensaje del asistente o hallazgo de una auditoría: nivel, texto (puede llevar &lt;b&gt;) y detalle opcional.
 */
public record Mensaje(Nivel nivel, String texto, String detalle) {

    /** Severidad del mensaje (colores del briefing). */
    public enum Nivel {
        INFO("#6cb4ff"), OK("#4fd1a1"), WARN("#f59e0b"), CRIT("#ff5d6c");

        private final String color;

        Nivel(String color) {
            this.color = color;
        }

        public String getColor() {
            return color;
        }
    }

    public static Mensaje info(String texto, String detalle) {
        return new Mensaje(Nivel.INFO, texto, detalle);
    }

    public static Mensaje ok(String texto, String detalle) {
        return new Mensaje(Nivel.OK, texto, detalle);
    }

    public static Mensaje alerta(String texto, String detalle) {
        return new Mensaje(Nivel.WARN, texto, detalle);
    }

    public static Mensaje critico(String texto, String detalle) {
        return new Mensaje(Nivel.CRIT, texto, detalle);
    }
}
