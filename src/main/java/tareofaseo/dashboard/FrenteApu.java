package tareofaseo.dashboard;

/** Un frente civil (Concreto, Encofrado, Acero) comparado con la meta del APU. */
public record FrenteApu(String faseo, double metrado, String unidad, double hhReales, double hhApu, double hhAnterior, int personas) {

    /** Cuántas veces la meta del APU representan las HH reales (NaN si no hay meta). */
    public double veces() {
        return hhApu > 0 ? hhReales / hhApu : Double.NaN;
    }

    /** Semáforo: VERDE dentro de la meta (+20%), AMBAR hasta el doble, ROJO más arriba. */
    public Semaforo semaforo() {
        double v = veces();
        if (Double.isNaN(v) || v <= 1.2) {
            return Semaforo.VERDE;
        }
        return v <= 2 ? Semaforo.AMBAR : Semaforo.ROJO;
    }

    /** Estado de un indicador, con su color RGB. */
    public enum Semaforo {
        VERDE("059669"), AMBAR("D97706"), ROJO("E11D48");

        private final String color;

        Semaforo(String color) {
            this.color = color;
        }

        public String getColor() {
            return color;
        }
    }
}
