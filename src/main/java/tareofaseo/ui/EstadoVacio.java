package tareofaseo.ui;

import java.awt.Font;
import java.awt.GridBagLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Mensaje centrado que se muestra cuando una tabla o un panel todavía no tiene contenido. */
public class EstadoVacio extends JPanel {

    private final JLabel texto = new JLabel("", SwingConstants.CENTER);

    public EstadoVacio(String titulo, String detalle) {
        super(new GridBagLayout());
        setBackground(Tema.SUPERFICIE);
        texto.setFont(Tema.fuente(Font.PLAIN, 12));
        add(texto);
        mostrar(titulo, detalle);
    }

    public void mostrar(String titulo, String detalle) {
        texto.setText("<html><div style='text-align:center;width:420px'>"
                + "<div style='font-size:13px;font-weight:bold;color:#334155'>" + titulo + "</div>"
                + "<div style='color:#64748b;margin-top:4px'>" + detalle + "</div></div></html>");
    }
}
