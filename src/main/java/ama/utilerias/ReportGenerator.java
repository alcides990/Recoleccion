package ama.utilerias;

import java.io.InputStream;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.util.JRLoader;
import net.sf.jasperreports.engine.util.JRSaver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@Slf4j
public class ReportGenerator {

    public ReportGenerator() {
    }

    public ResponseEntity<?> getReporte(Reporte reporte
    ) {
        Map<String, String> mensaje = new HashMap<>();
        try {
            HttpHeaders header = new HttpHeaders();
            InputStream jasperStream = new ClassPathResource(reporte.getRuta()).getInputStream();
            JasperReport jasperReport = reporte.getRuta().endsWith(".jrxml")
                    ? JasperCompileManager.compileReport(jasperStream)
                    : (JasperReport) JRLoader.loadObject(jasperStream);
            JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, reporte.getParametros(), reporte.getConexion());
            if (jasperPrint.getPages().isEmpty()) {
                mensaje.put("mensaje", "Reporte no tiene pagina para mostrar!!");
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(mensaje);
            } else {
                byte[] pdfBytes = JasperExportManager.exportReportToPdf(jasperPrint);
                header.setContentDisposition(ContentDisposition.inline().filename(reporte.getNombre() + ".pdf").build());
                return ResponseEntity
                        .status(HttpStatus.OK)
                        .contentLength(pdfBytes.length)
                        .contentType(MediaType.APPLICATION_PDF)
                        .headers(header)
                        .body(pdfBytes);

            }
        } catch (Exception ex) {
            String detalle = obtenerDetalleError(ex);
            log.error("No fue posible generar el reporte '{}', recurso '{}': {}",
                    reporte.getNombre(), reporte.getRuta(), detalle, ex);
            mensaje.put("mensaje", "No fue posible generar el reporte: " + detalle);
            return ResponseEntity.internalServerError()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(mensaje);
        } finally {
            try {
                if (reporte.getConexion() != null) {
                    reporte.getConexion().close();
                }
            } catch (SQLException ex) {
                log.warn("No se pudo cerrar la conexion del reporte '{}'", reporte.getNombre(), ex);
            }
        }
    }

    /**
     * Compila un .jrxml del classpath y escribe el .jasper resultante en la carpeta indicada.
     * Se usa para regenerar los binarios cuando cambia una plantilla.
     */
    public static java.nio.file.Path compilarAJasper(String rutaJrxml, java.nio.file.Path destinoDirectorio)
            throws Exception {
        try (InputStream jrxml = new ClassPathResource(rutaJrxml).getInputStream()) {
            JasperReport reporte = JasperCompileManager.compileReport(jrxml);
            String nombre = rutaJrxml.substring(rutaJrxml.lastIndexOf('/') + 1).replace(".jrxml", ".jasper");
            java.nio.file.Path salida = destinoDirectorio.resolve(nombre);
            JRSaver.saveObject(reporte, salida.toFile());
            return salida;
        }
    }

    private String obtenerDetalleError(Throwable error) {
        Throwable causa = error;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        String detalle = causa.getMessage();
        if (detalle == null || detalle.isBlank()) {
            detalle = causa.getClass().getSimpleName();
        }
        return detalle;
    }

}
