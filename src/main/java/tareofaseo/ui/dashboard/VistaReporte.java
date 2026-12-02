package tareofaseo.ui.dashboard;

import tareofaseo.dashboard.DatosDashboard;
import tareofaseo.ui.Tema;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Vista D · «Reporte»: hoja A4 lista para imprimir, guardar como PDF o exportar como imagen. */
public class VistaReporte extends VistaDashboard {

    private final PaginaReporte pagina = new PaginaReporte();
    private String corte = "";

    public VistaReporte() {
        super("Reporte del corte", "Una hoja A4 con lo esencial para enviar o imprimir.", Lamina.Tono.CLARO);
        JButton png = new JButton("Exportar PNG");
        JButton imprimir = Tema.primario(new JButton("Imprimir / Guardar PDF"));
        png.addActionListener(e -> exportarPng());
        imprimir.addActionListener(e -> imprimir());
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        barra.setOpaque(false);
        barra.add(png);
        barra.add(imprimir);
        cuerpo.setLayout(new BorderLayout(0, 6));
        cuerpo.add(barra, BorderLayout.NORTH);
        cuerpo.add(pagina, BorderLayout.CENTER);
    }

    @Override
    public String nombre() {
        return "Reporte";
    }

    @Override
    protected void actualizar(DatosDashboard d) {
        corte = d.getCorteTexto().replace("/", "-");
        pagina.mostrar(d);
    }

    /** Al exportar se entrega solo la hoja, en alta resolución. */
    @Override
    public BufferedImage aImagen() {
        return pagina.aImagen(2.2);
    }

    private void exportarPng() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Imagen PNG", "png"));
        fc.setSelectedFile(new File("Reporte_corte_" + corte + ".png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".png")) {
            f = new File(f.getParentFile(), f.getName() + ".png");
        }
        try {
            ImageIO.write(pagina.aImagen(3), "png", f);
            JOptionPane.showMessageDialog(this, "Reporte guardado en " + f, Tema.NOMBRE_CORTO, JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + ex.getMessage(), Tema.NOMBRE_CORTO, JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Abre el diálogo de impresión en A4 vertical; eligiendo una impresora PDF se obtiene el PDF. */
    private void imprimir() {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName("Reporte corte " + corte);
        PageFormat pf = job.defaultPage();
        Paper papel = new Paper();
        double margen = 18;
        papel.setSize(PaginaReporte.ANCHO, PaginaReporte.ALTO);
        papel.setImageableArea(margen, margen, PaginaReporte.ANCHO - 2 * margen, PaginaReporte.ALTO - 2 * margen);
        pf.setPaper(papel);
        pf.setOrientation(PageFormat.PORTRAIT);
        job.setPrintable(pagina, pf);
        if (job.printDialog()) {
            try {
                job.print();
            } catch (PrinterException ex) {
                JOptionPane.showMessageDialog(this, "No se pudo imprimir: " + ex.getMessage(), Tema.NOMBRE_CORTO, JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
