package ama.reportes;

import ama.api.controladores.ReportController;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ComisionesPorCobradorRutaTest {

    @Test
    void rutaComisionesApuntaAReporteYaCompilado() throws Exception {
        assertEquals("reportes/comisionesPorCobrador.jasper", ReportController.RUTA_COMISIONES);
    }

    @Test
    void rutaComisionesCargaComoReporteCompilado() throws Exception {
        try (var binario = new ClassPathResource(ReportController.RUTA_COMISIONES).getInputStream()) {
            assertNotNull(net.sf.jasperreports.engine.util.JRLoader.loadObject(binario));
        }
    }
}
