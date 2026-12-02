package tareofaseo.sesion;

/** Marca de «semana verificada» que el usuario guarda en la pestaña Corroborar semanas. */
public record VerificacionSemana(boolean ok, String nota, String fecha, int obligatoriasIncumplidas, int controlesAlerta, double hh) {
}
