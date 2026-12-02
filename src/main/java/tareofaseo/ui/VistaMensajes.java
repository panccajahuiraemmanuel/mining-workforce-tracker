package tareofaseo.ui;

import tareofaseo.modelo.Mensaje;
import tareofaseo.util.Texto;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JEditorPane;

/**
 * Lista de mensajes del asistente o de una auditoría, dibujada como tarjetas claras con una
 * barra de color y una etiqueta según la severidad (info, bien, atención, crítico).
 */
public class VistaMensajes extends JEditorPane {

    public VistaMensajes() {
        setContentType("text/html");
        setEditable(false);
        setBackground(Tema.FONDO);
        setBorder(BorderFactory.createEmptyBorder());
    }

    /** Color de la severidad, pensado para fondo blanco. */
    static String color(Mensaje.Nivel n) {
        return switch (n) {
            case OK -> "#059669";
            case WARN -> "#d97706";
            case CRIT -> "#dc2626";
            default -> "#2563eb";
        };
    }

    /** Etiqueta corta en mayúsculas de la severidad. */
    static String etiqueta(Mensaje.Nivel n) {
        return switch (n) {
            case OK -> "BIEN";
            case WARN -> "ATENCIÓN";
            case CRIT -> "CRÍTICO";
            default -> "INFO";
        };
    }

    /** HTML de una tarjeta de mensaje (lo reutiliza también la conversación del asistente). */
    static String tarjeta(Mensaje m) {
        String c = color(m.nivel());
        StringBuilder sb = new StringBuilder();
        sb.append("<table width='100%' cellspacing='0' cellpadding='0' bgcolor='#e2e8f0'><tr><td>")
                .append("<table width='100%' cellspacing='1' cellpadding='0'><tr>")
                .append("<td width='4' bgcolor='").append(c).append("'></td>")
                .append("<td bgcolor='#ffffff' style='padding:5px 9px'>")
                .append("<span style='color:").append(c).append(";font-size:9px;font-weight:bold'>").append(etiqueta(m.nivel())).append("</span><br>")
                .append("<span style='color:#0f172a'>").append(m.texto()).append("</span>");
        if (m.detalle() != null && !m.detalle().isEmpty()) {
            sb.append("<br><span style='color:#64748b;font-size:10px'>").append(m.detalle()).append("</span>");
        }
        sb.append("</td></tr></table></td></tr></table>")
                .append("<div style='font-size:3px'>&nbsp;</div>");
        return sb.toString();
    }

    static String abrirCuerpo() {
        return "<html><body style='font-family:sans-serif;font-size:11px;background:#f1f5f9;color:#0f172a;margin:6px'>";
    }

    public void mostrar(String titulo, List<Mensaje> mensajes) {
        StringBuilder sb = new StringBuilder(abrirCuerpo());
        if (titulo != null && !titulo.isBlank()) {
            sb.append("<div style='color:#0f172a;font-weight:bold;font-size:12px;margin-bottom:6px'>").append(Texto.html(titulo)).append("</div>");
        }
        for (Mensaje m : mensajes) {
            sb.append(tarjeta(m));
        }
        sb.append("</body></html>");
        setText(sb.toString());
        setCaretPosition(0);
    }
}
