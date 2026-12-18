package ama.modulos.facturacionmovil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Cobrador de la cuenta: el de la zona de su manzana; nulo si la cadena no está completa. */
class CobradorDeCuentaTest {

    @Test
    void devuelveElCobradorDeLaZonaDeLaManzana() {
        assertEquals(61, CobradorDeCuenta.codigoDe(61));
    }

    @Test
    void sinCobradorDevuelveNulo() {
        assertNull(CobradorDeCuenta.codigoDe(null));
    }
}
