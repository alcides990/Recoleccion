package ama.servicio;

import ama.dominio.ComprobantePK;
import ama.dominio.PuntoExpedicionPK;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Caracterización de AuditoriaComprobanteService contra H2 real.
 * Fija lo que cada operación escribe y devuelve, antes de separar responsabilidades.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuditoriaComprobanteServiceCaracterizacionTest {

    @Autowired
    private AuditoriaComprobanteService auditoria;

    @Autowired
    private JdbcTemplate jdbc;

    /** Clave de un comprobante que existe en la base de pruebas. */
    private ComprobantePK claveExistente() {
        var fila = jdbc.queryForMap("SELECT numero_comprobante, codigo_punto_expedicion, "
                + "codigo_sucursal, codigo_tipo_comprobante, codigo_serie FROM comprobantes LIMIT 1");
        return new ComprobantePK(
                ((Number) fila.get("numero_comprobante")).intValue(),
                new PuntoExpedicionPK(((Number) fila.get("codigo_sucursal")).intValue(),
                        ((Number) fila.get("codigo_punto_expedicion")).intValue()),
                ((Number) fila.get("codigo_tipo_comprobante")).intValue(),
                ((Number) fila.get("codigo_serie")).intValue());
    }

    private int contarAuditoria(String accion) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM auditoria_comprobantes WHERE accion = ?", Integer.class, accion);
    }

    @Test
    void registrarInsertaUnaFilaConLaAccionYElMotivo() {
        ComprobantePK clave = claveExistente();
        int antes = contarAuditoria("EMISION");

        auditoria.registrar("EMISION", clave, 7, "  prueba  ");

        assertThat(contarAuditoria("EMISION")).isEqualTo(antes + 1);
        String motivo = jdbc.queryForObject(
                "SELECT motivo FROM auditoria_comprobantes WHERE accion = 'EMISION' "
                + "ORDER BY codigo_auditoria DESC LIMIT 1", String.class);
        assertThat(motivo).isEqualTo("prueba");
    }

    @Test
    void registrarTruncaElMotivoA500Caracteres() {
        ComprobantePK clave = claveExistente();

        auditoria.registrar("EMISION", clave, 7, "x".repeat(800));

        String motivo = jdbc.queryForObject(
                "SELECT motivo FROM auditoria_comprobantes WHERE accion = 'EMISION' "
                + "ORDER BY codigo_auditoria DESC LIMIT 1", String.class);
        assertThat(motivo).hasSize(500);
    }

    @Test
    void registrarSinMotivoGuardaNulo() {
        ComprobantePK clave = claveExistente();

        auditoria.registrar("EMISION", clave, 7, "   ");

        String motivo = jdbc.queryForObject(
                "SELECT motivo FROM auditoria_comprobantes WHERE accion = 'EMISION' "
                + "ORDER BY codigo_auditoria DESC LIMIT 1", String.class);
        assertThat(motivo).isNull();
    }

    @Test
    void capturarFotoDevuelveJsonConLosCamposDelComprobante() {
        String json = auditoria.capturarFoto(claveExistente());

        assertThat(json).contains("\"numeroComprobante\"").contains("\"pagos\"").contains("\"comision\"");
    }

    @Test
    void esPrimeraImpresionEsVerdaderoAntesDeImprimirYFalsoDespues() {
        ComprobantePK clave = claveExistente();

        assertThat(auditoria.esPrimeraImpresion(clave)).isTrue();
        auditoria.registrarImpresion(clave, 7, "A4");
        assertThat(auditoria.esPrimeraImpresion(clave)).isFalse();
    }

    @Test
    void registrarImpresionUsaIMPRESIONLaPrimeraVezYREIMPRESIONDespues() {
        ComprobantePK clave = claveExistente();

        String primera = auditoria.registrarImpresion(clave, 7, "A4");
        String segunda = auditoria.registrarImpresion(clave, 7, "A4");

        assertThat(primera).isEqualTo("IMPRESION");
        assertThat(segunda).isEqualTo("REIMPRESION");
    }

    @Test
    void registrarModificacionGuardaLosDatosAnterioresComoJson() {
        ComprobantePK clave = claveExistente();
        int antes = contarAuditoria("MODIFICACION");

        auditoria.registrarModificacion(clave, 7, "corrección", "{\"version\":1}");

        assertThat(contarAuditoria("MODIFICACION")).isEqualTo(antes + 1);
        String anteriores = jdbc.queryForObject(
                "SELECT datos_anteriores FROM auditoria_comprobantes WHERE accion = 'MODIFICACION' "
                + "ORDER BY codigo_auditoria DESC LIMIT 1", String.class);
        assertThat(anteriores).contains("\"version\"");
    }
}
