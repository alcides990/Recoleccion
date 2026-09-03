package ama.reportes;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;

class ExtractoCuentaJasperTest {

    @Test
    void compilaPlantillaDelExtracto() throws Exception {
        try (InputStream recurso = getClass().getResourceAsStream(
                "/reportes/extractoCuenta.jrxml")) {
            assertNotNull(recurso, "No se encontró extractoCuenta.jrxml");
            JasperReport reporte = JasperCompileManager.compileReport(recurso);
            assertNotNull(reporte);
        }
    }
}
