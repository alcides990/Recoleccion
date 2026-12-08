package ama.controladorMVC;

import ama.dominio.Comprobante;
import ama.dominio.ComprobantePK;
import ama.dominio.Estado;
import ama.dominio.PuntoExpedicionPK;
import ama.dominio.Servicio;
import ama.dominio.UsuarioSistema;
import ama.servicio.AuditoriaComprobanteService;
import ama.servicio.ComprobanteService;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Regresión: la anulación comparaba números de comprobante como Integer con ==, lo que falla
 * para valores fuera del caché (-128..127). Un comprobante 300 que es el último activo debe
 * poder anularse.
 */
class ComprobanteControllerAnulacionTest {

    @Test
    void anulaElUltimoComprobanteActivoConNumeroFueraDelCacheDeInteger() {
        ComprobanteController controller = new ComprobanteController();
        ComprobanteService comprobantes = mock(ComprobanteService.class);
        AuditoriaComprobanteService auditoria = mock(AuditoriaComprobanteService.class);
        HttpSession session = mock(HttpSession.class);

        ReflectionTestUtils.setField(controller, "comprobanteService", comprobantes);
        ReflectionTestUtils.setField(controller, "auditoriaComprobanteService", auditoria);
        ReflectionTestUtils.setField(controller, "httpSession", session);
        when(session.getAttribute("usuarioSistema")).thenReturn(new UsuarioSistema(7));

        // Número 300: fuera del caché de Integer, donde == compara referencias y falla.
        int numero = 300;
        ComprobantePK clave = new ComprobantePK(numero, new PuntoExpedicionPK(1, 2), 1, 1);

        Servicio servicio = new Servicio();
        servicio.setCuentaCorriente("CTA-1");

        Comprobante almacenado = new Comprobante();
        almacenado.setComprobantePK(clave);
        almacenado.setEstado(new Estado(1));
        almacenado.setServicio(servicio);

        // El "último activo" es un objeto distinto con el mismo número: identidad distinta.
        Comprobante ultimo = new Comprobante();
        ultimo.setComprobantePK(new ComprobantePK(numero, new PuntoExpedicionPK(1, 2), 1, 1));

        Comprobante solicitud = new Comprobante();
        solicitud.setComprobantePK(clave);
        solicitud.setObs("Anulación por error");

        when(comprobantes.getComprobante(any())).thenReturn(almacenado);
        when(comprobantes.getUltimoComprobanteCuentaActivo(any(), any())).thenReturn(Optional.of(ultimo));

        ResponseEntity<?> respuesta = controller.anulalComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
