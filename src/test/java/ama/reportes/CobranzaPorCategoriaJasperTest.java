package ama.reportes;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.util.JRLoader;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class CobranzaPorCategoriaJasperTest {

    @Test
    void compilaElReporteDeCobranzaPorCategoria() throws Exception {
        try (var jrxml = new ClassPathResource("reportes/cobranzaPorCategoria.jrxml").getInputStream()) {
            assertNotNull(JasperCompileManager.compileReport(jrxml));
        }
    }

    @Test
    void cargaElReportePrecompilado() throws Exception {
        try (var jasper = new ClassPathResource("reportes/cobranzaPorCategoria.jasper").getInputStream()) {
            assertNotNull((JasperReport) JRLoader.loadObject(jasper));
        }
    }
}
