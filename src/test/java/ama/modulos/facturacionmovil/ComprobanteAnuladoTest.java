package ama.modulos.facturacionmovil;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Comprobante anulado: período e importe pueden ser 0; el normal debe ser mayor que cero. */
class ComprobanteAnuladoTest {

    @Test
    void anuladoAceptaPeriodoCeroEImporteCero() {
        assertTrue(ComprobanteAnulado.permitePeriodoEImporteCero(true));
    }

    @Test
    void comprobanteNormalNoAceptaCero() {
        assertFalse(ComprobanteAnulado.permitePeriodoEImporteCero(false));
    }
}
