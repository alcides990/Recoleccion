package ama.facturaelectronica;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@EnabledIfEnvironmentVariable(named="RECOLECCION_SIFEN_E2E",matches="true")
class SifenApiIntegracionE2ETest {
    @Autowired IntegracionSifenApiService integracion;
    @Autowired JdbcTemplate jdbc;
    @Test void enviaUnComprobanteExistenteALaApi(){
        ClaveComprobanteElectronico clave=jdbc.query("""
            SELECT codigo_sucursal,codigo_punto_expedicion,codigo_tipo_comprobante,codigo_serie,numero_comprobante
            FROM comprobantes WHERE codigo_estado=1 AND total_importe>0 ORDER BY fecha_emision DESC LIMIT 1
            """,rs->{assertTrue(rs.next(),"No hay comprobantes para probar");return new ClaveComprobanteElectronico(rs.getInt(1),rs.getInt(2),rs.getInt(3),rs.getInt(4),rs.getInt(5));});
        SifenApiClient.Resultado r=integracion.integrar(clave);
        assertNotNull(r.documentoId());assertNotNull(r.cdc());assertFalse(r.estado().isBlank());
    }
}
