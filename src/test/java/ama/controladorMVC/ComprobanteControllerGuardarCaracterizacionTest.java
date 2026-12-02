package ama.controladorMVC;

import ama.dominio.ComprobanteGuardar;
import ama.dominio.ComprobantePK;
import ama.dominio.PuntoExpedicionPK;
import ama.dominio.Sucursal;
import ama.dominio.UsuarioSistema;
import ama.servicio.ServicioService;
import ama.servicio.ComprobanteService;
import ama.dao.DetalleTimbradoDao;
import ama.servicio.AuditoriaComprobanteService;
import ama.servicio.NumeradorAutoimpresorService;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de caracterización: fijan el comportamiento actual de
 * {@link ComprobanteController#guardarComprobante} antes de refactorizarlo.
 * No describen un diseño deseado; describen lo que el método hace hoy.
 */
class ComprobanteControllerGuardarCaracterizacionTest {

    private ComprobanteController controller;
    private ServicioService servicioService;
    private ComprobanteService comprobanteService;
    private DetalleTimbradoDao detalleTimbradoDao;
    private HttpSession httpSession;
    private ama.servicio.ComisionService comisionService;
    private ama.servicio.TipoComprobanteService tipoComprobanteService;
    private ama.servicio.ParametroService parametroService;
    private ama.servicio.NumeradorAutoimpresorService numerador;
    @org.junit.jupiter.api.BeforeEach
    void prepararControlador() {
        controller = new ComprobanteController();
        servicioService = mock(ServicioService.class);
        comprobanteService = mock(ComprobanteService.class);
        detalleTimbradoDao = mock(DetalleTimbradoDao.class);
        httpSession = mock(HttpSession.class);
        comisionService = mock(ama.servicio.ComisionService.class);
        tipoComprobanteService = mock(ama.servicio.TipoComprobanteService.class);

        parametroService = mock(ama.servicio.ParametroService.class);
        numerador = mock(ama.servicio.NumeradorAutoimpresorService.class);
        ReflectionTestUtils.setField(controller, "numeradorAutoimpresorService", numerador);
        ReflectionTestUtils.setField(controller, "parametroService", parametroService);
        ReflectionTestUtils.setField(controller, "comisionService", comisionService);
        ReflectionTestUtils.setField(controller, "tipoComprobanteService", tipoComprobanteService);
        ReflectionTestUtils.setField(controller, "servicioService", servicioService);
        ReflectionTestUtils.setField(controller, "comprobanteService", comprobanteService);
        ReflectionTestUtils.setField(controller, "detalleTimbradoDao", detalleTimbradoDao);
        ReflectionTestUtils.setField(controller, "httpSession", httpSession);
        ReflectionTestUtils.setField(controller, "auditoriaComprobanteService",
                mock(AuditoriaComprobanteService.class));

        UsuarioSistema usuario = new UsuarioSistema(7);
        usuario.setSucursal(new Sucursal(1));
        when(httpSession.getAttribute("usuarioSistema")).thenReturn(usuario);
    }

    @Test
    void sinFechaDePagoRechazaConBadRequestSinConsultarNada() {
        ComprobanteGuardar solicitud = new ComprobanteGuardar();
        solicitud.setFechaPago(null);

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("Seleccione la fecha de pago.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void cuentaDeOtraSucursalRechazaConBadRequestYNoGuarda() {
        ComprobanteGuardar solicitud = new ComprobanteGuardar();
        solicitud.setFechaPago(java.time.LocalDate.of(2026, 8, 31));
        solicitud.setCuentaCorriente("CTA-99");
        // El servicio pertenece a la sucursal 2, pero la sesión es la sucursal 1.
        ama.dominio.Servicio ajeno = new ama.dominio.Servicio("CTA-99");
        ajeno.setSucursal(new Sucursal(2));
        when(servicioService.encontrar("CTA-99", 1)).thenReturn(ajeno);

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("La cuenta seleccionada no pertenece a la sucursal.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void sinTimbradoSeleccionadoRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConCuentaValida();
        solicitud.setCodigoComision(3);
        when(comisionService.encontrar(any())).thenReturn(new ama.dominio.Comision(3));
        solicitud.setCodigoTimbrado(null);

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("Seleccione un timbrado para el punto de expedición.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void sinComisionRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConCuentaValida();
        solicitud.setCodigoComision(null);

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("Seleccione una comision.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void comisionInexistenteRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConCuentaValida();
        solicitud.setCodigoComision(99);
        when(comisionService.encontrar(any())).thenReturn(null);

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("La comision seleccionada no es valida.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void timbradoNoConfiguradoParaElPuntoRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConComisionValida();
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.empty());

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo(
                "El timbrado y la serie no están habilitados para el punto de expedición.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void timbradoFueraDeVigenciaRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConComisionValida();
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        // Vigencia vencida: el timbrado terminó en 2020, y hoy está fuera del rango.
        detalle.getTimbrado().setFechaInicio(java.sql.Date.valueOf("2019-01-01"));
        detalle.getTimbrado().setFechaFin(java.sql.Date.valueOf("2020-01-01"));
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo(
                "El timbrado seleccionado no está activo o está fuera de vigencia.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void serieSolicitadaDistintaDeLaConfiguradaRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConComisionValida();
        solicitud.setCodigoSerie(5);
        when(detalleTimbradoDao.findById(any())).thenReturn(
                java.util.Optional.of(detalleTimbradoHabilitado()));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo(
                "El timbrado y la serie no están habilitados para el punto de expedición.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void manualSinSerieConfiguradaRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConComisionValida();
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        detalle.setSerie(null); // no autoimpresor y sin serie: no se puede numerar
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo(
                "El timbrado y la serie no están habilitados para el punto de expedición.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void medioDePagoIncompletoRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        ama.dominio.DetallePago sinImporte = new ama.dominio.DetallePago();
        sinImporte.setDetallePagoPK(ama.dominio.DetallePagoPK.builder().codigoMetodoPago(1).build());
        sinImporte.setImporte(0d); // importe no positivo: incompleto
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(sinImporte)));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("Existe un medio de pago incompleto o inválido.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void pagosDelMismoMetodoSeSumanAntesDeValidarElTotal() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        ama.dominio.DetallePago primero = pago(1, 1000d);
        ama.dominio.DetallePago segundo = pago(1, 500d);
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(primero, segundo)));
        // Se fija solo la consolidación: que el mismo método se suma en un único pago.
        // El resto del flujo puede fallar más adelante; lo que se verifica es el consolidado.
        controller.guardarComprobante(solicitud);

        assertThat(solicitud.getDetallePago()).hasSize(1);
        assertThat(solicitud.getDetallePago().get(0).getImporte()).isEqualTo(1500d);
    }

    private ama.dominio.DetallePago pago(int codigoMetodo, double importe) {
        ama.dominio.DetallePago pago = new ama.dominio.DetallePago();
        pago.setDetallePagoPK(ama.dominio.DetallePagoPK.builder().codigoMetodoPago(codigoMetodo).build());
        pago.setImporte(importe);
        return pago;
    }

    @Test
    void numeroManualFueraDeLimiteRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        solicitud.setNumeroComprobante(10_000_000); // por encima de 9.999.999
        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo("Ingrese un número válido para el comprobante manual.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void numeroFueraDelRangoAutorizadoRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        detalle.setNumeroDesde(100);
        detalle.setNumeroHasta(200);
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));
        solicitud.setNumeroComprobante(500); // dentro de 1..9.999.999 pero fuera de 100..200

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody().toString()).startsWith(
                "El número del comprobante está fuera del rango autorizado");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void comprobanteYaRegistradoRechazaConConflict() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        ComprobantePK clave = ComprobantePK.builder()
                .numeroComprobante(125)
                .codigoTipoComprobante(1)
                .puntoExpedicionPK(PuntoExpedicionPK.builder()
                        .codigoSucursal(1).codigoPuntoExpedicion(2).build())
                .codigoSerie(0)
                .build();
        ama.dominio.Comprobante existente = new ama.dominio.Comprobante();
        existente.setComprobantePK(clave);
        existente.setFechaPago(java.time.LocalDate.of(2026, 8, 1));
        ama.dominio.Servicio servicio = new ama.dominio.Servicio("CTA-1");
        servicio.setUsuario(new ama.dominio.Usuario(7));
        servicio.getUsuario().setNombre("Ana");
        servicio.getUsuario().setApellido("Pérez");
        existente.setServicio(servicio);
        when(comprobanteService.findById(any())).thenReturn(java.util.Optional.of(existente));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(respuesta.getBody().toString()).contains("Este comprobante ya fue registrado");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void comprobanteAnuladoConCantidadCeroNoGeneraMovimientoDeCaja() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        solicitud.setCantidadPago(0);
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));

        controller.guardarComprobante(solicitud);

        // Cantidad 0 = anulado: se consolidan 0 medios de pago y el recargo queda en cero.
        assertThat(solicitud.getDetallePago()).isEmpty();
        assertThat(solicitud.getRecargoPago()).isEqualTo(0d);
    }

    @Test
    void estadoDelComprobanteEsActivoSiHayPagoYAnuladoSiCantidadCero() {
        ComprobanteGuardar manual = solicitudHastaMediosDePago();
        manual.setCantidadPago(1);
        manual.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));
        controller.guardarComprobante(manual);

        ComprobanteGuardar anulado = solicitudHastaMediosDePago();
        anulado.setCantidadPago(0);
        anulado.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));
        controller.guardarComprobante(anulado);

        org.mockito.ArgumentCaptor<ama.dominio.Comprobante> captor =
                org.mockito.ArgumentCaptor.forClass(ama.dominio.Comprobante.class);
        verify(comprobanteService, org.mockito.Mockito.times(2)).guardar(captor.capture());
        assertThat(captor.getAllValues().get(0).getEstado().getCodigoEstado()).isEqualTo(1);
        assertThat(captor.getAllValues().get(1).getEstado().getCodigoEstado()).isEqualTo(3);
    }

    @Test
    void autoimpresorUsaElNumeroReservadoParaGuardar() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        detalle.setModoEmision("AUTOIMPRESOR");
        detalle.setSerie(null);
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));
        ama.dominio.TipoComprobante tipo = new ama.dominio.TipoComprobante(1);
        tipo.setNombreTipoComprobante("AUTOIMPRESOR");
        when(tipoComprobanteService.encontrar(any())).thenReturn(tipo);
        when(numerador.reservar(any(), any())).thenReturn(777);
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(respuesta.getBody().toString()).contains("0000777");
        verify(comprobanteService).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void autoimpresorConNumeradorAgotadoRechazaConConflictYNoGuarda() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        detalle.setModoEmision("AUTOIMPRESOR");
        detalle.setSerie(null);
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));
        ama.dominio.TipoComprobante tipo = new ama.dominio.TipoComprobante(1);
        tipo.setNombreTipoComprobante("AUTOIMPRESOR");
        when(tipoComprobanteService.encontrar(any())).thenReturn(tipo);
        when(numerador.reservar(any(), any()))
                .thenThrow(new IllegalStateException("No quedan números disponibles."));
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(respuesta.getBody()).isEqualTo("No quedan números disponibles.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void timbradoSinNumeroFiscalRechazaConBadRequest() {
        ComprobanteGuardar solicitud = solicitudConComisionValida();
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        detalle.getTimbrado().setNumeroTimbrado(null); // sin número fiscal configurado
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).isEqualTo(
                "El timbrado seleccionado no tiene número fiscal configurado.");
        verify(comprobanteService, never()).guardar(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void timbradoValidoAplicaLaSerieConfiguradaAlRequest() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        solicitud.setCodigoSerie(null); // se solicita sin serie: debe quedar la configurada (0)
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));

        controller.guardarComprobante(solicitud);

        // La serie configurada se aplica al request tras la validación de habilitación.
        assertThat(solicitud.getCodigoSerie()).isEqualTo(0);
    }

    @Test
    void autoimpresorSinNumeroLlegaALaReservaConNumeroProvisional() {
        ComprobanteGuardar solicitud = solicitudHastaMediosDePago();
        solicitud.setNumeroComprobante(null); // autoimpresor no pide número: se usa uno provisional
        ama.dominio.DetalleTimbrado detalle = detalleTimbradoHabilitado();
        detalle.setModoEmision("AUTOIMPRESOR");
        detalle.setSerie(null);
        when(detalleTimbradoDao.findById(any())).thenReturn(java.util.Optional.of(detalle));
        ama.dominio.TipoComprobante tipo = new ama.dominio.TipoComprobante(1);
        tipo.setNombreTipoComprobante("AUTOIMPRESOR");
        when(tipoComprobanteService.encontrar(any())).thenReturn(tipo);
        when(numerador.reservar(any(), any())).thenReturn(777);
        solicitud.setDetallePago(new java.util.ArrayList<>(java.util.List.of(pago(1, 1000d))));

        ResponseEntity<?> respuesta = controller.guardarComprobante(solicitud);

        // Si el número provisional no fuera válido, el flujo no llegaría a la reserva.
        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(numerador).reservar(any(), any());
    }

    /** Solicitud que supera toda la validación previa y llega al bloque de medios de pago. */
    private ComprobanteGuardar solicitudHastaMediosDePago() {
        ComprobanteGuardar solicitud = solicitudConComisionValida();
        solicitud.setCodigoSerie(0);
        solicitud.setNumeroComprobante(125);
        solicitud.setCantidadPago(1);
        when(detalleTimbradoDao.findById(any())).thenReturn(
                java.util.Optional.of(detalleTimbradoHabilitado()));
        return solicitud;
    }

    /** Solicitud que supera cabecera y comisión, para llegar al bloque de timbrado. */
    private ComprobanteGuardar solicitudConComisionValida() {
        ComprobanteGuardar solicitud = solicitudConCuentaValida();
        solicitud.setCodigoComision(3);
        solicitud.setCodigoTimbrado(10);
        solicitud.setCodigoPuntoExpedicion(2);
        solicitud.setCodigoTipoComprobante(1);
        when(comisionService.encontrar(any())).thenReturn(new ama.dominio.Comision(3));
        ama.dominio.TipoComprobante tipo = new ama.dominio.TipoComprobante(1);
        tipo.setNombreTipoComprobante("FACTURA");
        when(tipoComprobanteService.encontrar(any())).thenReturn(tipo);
        return solicitud;
    }

    /** Detalle de timbrado que pasaría las validaciones de estado y serie. */
    private ama.dominio.DetalleTimbrado detalleTimbradoHabilitado() {
        ama.dominio.DetalleTimbrado detalle = new ama.dominio.DetalleTimbrado();
        detalle.setEstado(new ama.dominio.Estado(1));
        detalle.setSerie(new ama.dominio.Serie(0));
        ama.dominio.PuntoExpedicion punto = new ama.dominio.PuntoExpedicion();
        punto.setSucursal(new Sucursal(1));
        punto.setNombrePuntoExpedicion("001");
        detalle.setPuntoExpedicion(punto);
        detalle.setTimbrado(new ama.dominio.Timbrado(10));
        detalle.getTimbrado().setEstado(new ama.dominio.Estado(1));
        detalle.getTimbrado().setNumeroTimbrado(12345678);
        // Vigencia que incluye la fecha actual, para no caer en el control de vigencia.
        detalle.getTimbrado().setFechaInicio(java.sql.Date.valueOf(java.time.LocalDate.now().minusYears(1)));
        detalle.getTimbrado().setFechaFin(java.sql.Date.valueOf(java.time.LocalDate.now().plusYears(1)));
        return detalle;
    }

    /** Solicitud que supera las validaciones de cabecera (fecha, cuenta, sucursal, tarifa). */
    private ComprobanteGuardar solicitudConCuentaValida() {
        ComprobanteGuardar solicitud = new ComprobanteGuardar();
        solicitud.setFechaPago(java.time.LocalDate.of(2026, 8, 31));
        solicitud.setCuentaCorriente("CTA-1");
        ama.dominio.Servicio propio = new ama.dominio.Servicio("CTA-1");
        propio.setSucursal(new Sucursal(1));
        propio.setFechaInicio(java.time.LocalDate.of(2026, 1, 1)); // base de pagoHasta
        ama.dominio.Categoria categoria = new ama.dominio.Categoria(5);
        categoria.setTarifa(10000d);
        propio.setCategoria(categoria);
        when(servicioService.encontrar("CTA-1", 1)).thenReturn(propio);
        return solicitud;
    }
}
