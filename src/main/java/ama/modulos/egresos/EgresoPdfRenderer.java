package ama.modulos.egresos;

import java.io.IOException;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import javax.sql.DataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.util.JRLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class EgresoPdfRenderer {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final DataSource dataSource;

    public EgresoPdfRenderer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public byte[] generar(TipoReporteEgreso formato, int codigoSucursal, String sucursal, LocalDate desde,
            LocalDate hasta, Long categoriaId) throws JRException, IOException {
        String recurso = switch (formato) {
            case DETALLADO -> "reportes/egresos-detallado.jasper";
            case POR_PRODUCTO -> "reportes/egresos-productos.jasper";
            default -> "reportes/egresos.jasper";
        };
        String titulo = switch (formato) {
            case DETALLADO -> "Reporte detallado de egresos";
            case POR_PRODUCTO -> "Egresos agrupados por producto/servicio";
            default -> "Reporte de egresos";
        };
        return generar(recurso, codigoSucursal, sucursal, desde, hasta, categoriaId, titulo);
    }

    private byte[] generar(String recurso, int codigoSucursal, String sucursal, LocalDate desde, LocalDate hasta,
            Long categoriaId, String titulo) throws JRException, IOException {
        var parametros = new HashMap<String, Object>();
        parametros.put("codigoSucursal", codigoSucursal);
        parametros.put("desde", Date.valueOf(desde));
        parametros.put("hasta", Date.valueOf(hasta));
        parametros.put("categoriaId", categoriaId);
        parametros.put("periodo", desde.format(FECHA) + " al " + hasta.format(FECHA));
        parametros.put("sucursal", sucursal);
        parametros.put("titulo", titulo);
        try (var fuente = new ClassPathResource(recurso).getInputStream()) {
            var reporte = (JasperReport) JRLoader.loadObject(fuente);
            JasperPrint impresion;
            try (var conexion = dataSource.getConnection()) {
                impresion = JasperFillManager.fillReport(reporte, parametros, conexion);
            } catch (SQLException ex) {
                throw new JRException("No se pudo abrir la conexión para el reporte de egresos.", ex);
            }
            if (impresion.getPages().isEmpty()) {
                throw new EgresoException(EgresoException.Motivo.SIN_DATOS,
                        "No hay egresos vigentes en el período seleccionado.");
            }
            return JasperExportManager.exportReportToPdf(impresion);
        }
    }
}
