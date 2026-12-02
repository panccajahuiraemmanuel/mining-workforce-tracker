package tareofaseo.ui;

import tareofaseo.modelo.Mensaje;
import tareofaseo.util.Texto;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JEditorPane;

/**
 * Conversación con el asistente al estilo chat: la pregunta del usuario a la derecha (azul) y la
 * respuesta del asistente a la izquierda como tarjetas. Guarda las últimas intervenciones.
 */
public class VistaConversacion extends JEditorPane {

    private static final int MAXIMO = 8;

    /** Una intervención: lo que preguntó el usuario y lo que respondió el asistente. */
    private record Turno(String pregunta, String titulo, List<Mensaje> mensajes, String nota) {
    }

    private final Deque<Turno> turnos = new ArrayDeque<>();
    private final String bienvenida;

    public VistaConversacion(String bienvenida) {
        this.bienvenida = bienvenida;
        setContentType("text/html");
        setEditable(false);
        setBackground(Tema.FONDO);
        setBorder(BorderFactory.createEmptyBorder());
        pintar();
    }

    public void agregar(String pregunta, String titulo, List<Mensaje> mensajes, String nota) {
        turnos.addLast(new Turno(pregunta, titulo, mensajes, nota));
        while (turnos.size() > MAXIMO) {
            turnos.removeFirst();
        }
        pintar();
    }

    public void limpiar() {
        turnos.clear();
        pintar();
    }

    private void pintar() {
        StringBuilder sb = new StringBuilder(VistaMensajes.abrirCuerpo());
        sb.append(burbujaAsistente("<b>Hola, soy el asistente.</b><br><span style='color:#64748b'>" + bienvenida + "</span>"));
        for (Turno t : turnos) {
            sb.append("<table width='100%' cellspacing='0' cellpadding='0'><tr><td width='25%'></td><td align='right'>")
                    .append("<table cellspacing='0' cellpadding='7' bgcolor='#2563eb'><tr><td style='color:#ffffff'>")
                    .append(Texto.html(t.pregunta())).append("</td></tr></table></td></tr></table>")
                    .append("<div style='font-size:3px'>&nbsp;</div>");
            sb.append("<div style='color:#64748b;font-size:10px;font-weight:bold;margin-bottom:3px'>ASISTENTE · ")
                    .append(Texto.html(t.titulo())).append("</div>");
            for (Mensaje m : t.mensajes()) {
                sb.append(VistaMensajes.tarjeta(m));
            }
            if (t.nota() != null && !t.nota().isEmpty()) {
                sb.append("<div style='color:#475569;font-size:10px;margin-bottom:8px'>").append(t.nota()).append("</div>");
            }
        }
        sb.append("</body></html>");
        setText(sb.toString());
        setCaretPosition(getDocument().getLength());
    }

    private static String burbujaAsistente(String html) {
        return "<table width='100%' cellspacing='0' cellpadding='0' bgcolor='#e2e8f0'><tr><td>"
                + "<table width='100%' cellspacing='1' cellpadding='9'><tr><td bgcolor='#ffffff'>" + html
                + "</td></tr></table></td></tr></table><div style='font-size:3px'>&nbsp;</div>";
    }
}
