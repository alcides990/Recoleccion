package ama.modulos.egresos;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EgresoReporteTest {
    private static final LocalDate DESDE = LocalDate.of(2026, 9, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 9, 30);

    @Test
    void delegaReporteResumenAlRendererConParametros() throws Exception {
        var pdf = mock(EgresoPdfRenderer.class);
        when(pdf.generar(TipoReporteEgreso.RESUMIDO, 7, "Sucursal", DESDE, HASTA, null))
                .thenReturn(new byte[]{1});

        assertArrayEquals(new byte[]{1}, new EgresoReporteService(pdf).generar(7, "Sucursal", DESDE, HASTA));

        verify(pdf).generar(TipoReporteEgreso.RESUMIDO, 7, "Sucursal", DESDE, HASTA, null);
    }

    @Test
    void delegaReporteDetalladoConCategoria() throws Exception {
        var pdf = mock(EgresoPdfRenderer.class);
        when(pdf.generar(TipoReporteEgreso.DETALLADO, 7, "Sucursal", DESDE, HASTA, 15L))
                .thenReturn(new byte[]{2});

        assertArrayEquals(new byte[]{2}, new EgresoReporteService(pdf)
                .generar(7, "Sucursal", DESDE, HASTA, TipoReporteEgreso.DETALLADO, 15L));

        verify(pdf).generar(TipoReporteEgreso.DETALLADO, 7, "Sucursal", DESDE, HASTA, 15L);
    }

    @Test
    void delegaReporteAgrupadoPorProducto() throws Exception {
        var pdf = mock(EgresoPdfRenderer.class);
        when(pdf.generar(TipoReporteEgreso.POR_PRODUCTO, 7, "Sucursal", DESDE, HASTA, null))
                .thenReturn(new byte[]{3});

        assertArrayEquals(new byte[]{3}, new EgresoReporteService(pdf)
                .generar(7, "Sucursal", DESDE, HASTA, TipoReporteEgreso.POR_PRODUCTO, null));

        verify(pdf).generar(TipoReporteEgreso.POR_PRODUCTO, 7, "Sucursal", DESDE, HASTA, null);
    }

    @Test
    void rechazaRangoInvalidoAntesDeGenerarPdf() {
        var pdf = mock(EgresoPdfRenderer.class);

        var error = assertThrows(EgresoException.class,
                () -> new EgresoReporteService(pdf).generar(7, "Sucursal", HASTA, DESDE));

        assertEquals(EgresoException.Motivo.DATOS_INVALIDOS, error.getMotivo());
        verifyNoInteractions(pdf);
    }
}
