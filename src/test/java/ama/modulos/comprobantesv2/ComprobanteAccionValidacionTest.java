package ama.modulos.comprobantesv2;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Reproduce el error de validación al editar un comprobante anulado (cantidad de pago cero). */
class ComprobanteAccionValidacionTest {

    private final Validator validador = Validation.buildDefaultValidatorFactory().getValidator();

    private ComprobanteAccionV2 anulada(List<DetallePagoV2> pagos) {
        ComprobanteAccionV2 solicitud = new ComprobanteAccionV2();
        solicitud.setCodigoSucursal(1);
        solicitud.setCodigoPuntoExpedicion(1);
        solicitud.setCodigoTipoComprobante(1);
        solicitud.setCodigoSerie(1);
        solicitud.setNumeroComprobante(125);
        solicitud.setCantidadPago(0);
        solicitud.setPagos(pagos);
        return solicitud;
    }

    @Test
    void anuladaConCantidadCeroYPagoEnCeroPasaLaValidacion() {
        // Al anular, el pago no debe exigir importe positivo: no hay movimiento de caja.
        Set<ConstraintViolation<ComprobanteAccionV2>> errores = validador.validate(
                anulada(List.of(new DetallePagoV2(1, "EFECTIVO", BigDecimal.ZERO))));

        assertThat(errores).isEmpty();
    }
}
