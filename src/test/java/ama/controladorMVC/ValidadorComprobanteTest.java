package ama.controladorMVC;

import ama.dominio.Categoria;
import ama.dominio.Comision;
import ama.dominio.ComprobanteGuardar;
import ama.dominio.DetallePago;
import ama.dominio.DetallePagoPK;
import ama.dominio.DetalleTimbrado;
import ama.dominio.Estado;
import ama.dominio.Serie;
import ama.dominio.Servicio;
import ama.dominio.Sucursal;
import ama.dominio.Timbrado;
import ama.dominio.TipoComprobante;
import ama.servicio.ComisionService;
import ama.servicio.ServicioService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Caracterización de cada etapa de ValidadorComprobante. Cada test ejerce una rama concreta
 * y fija el mensaje que el usuario verá. Un test que pase aunque todo devuelva null no aporta.
 */
@ExtendWith(MockitoExtension.class)
class ValidadorComprobanteTest {

    private static final int SUCURSAL = 1;
    private static final LocalDate HOY = LocalDate.of(2026, 8, 31);

    @Mock private ServicioService servicioService;
    @Mock private ComisionService comisionService;

    private ValidadorComprobante validador;

    @org.junit.jupiter.api.BeforeEach
    void crearValidador() {
        validador = new ValidadorComprobante(servicioService, comisionService);
    }

    // ---------- Etapa 1: cabecera ----------

    @Test
    void cabeceraRechazaFechaDePagoAusente() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setCuentaCorriente("CTA-1");

        assertThat(validador.cabecera(req, SUCURSAL)).isEqualTo("Seleccione la fecha de pago.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void cabeceraRechazaCuentaVaciaOEnBlanco(String cuenta) {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente(cuenta);

        assertThat(validador.cabecera(req, SUCURSAL)).isEqualTo("Seleccione una cuenta corriente.");
    }

    @Test
    void cabeceraRechazaCuentaNula() {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente(null);

        assertThat(validador.cabecera(req, SUCURSAL)).isEqualTo("Seleccione una cuenta corriente.");
    }

    @Test
    void cabeceraRechazaCuentaInexistente() {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente("CTA-X");
        when(servicioService.encontrar("CTA-X", SUCURSAL)).thenReturn(null);

        assertThat(validador.cabecera(req, SUCURSAL))
                .isEqualTo("La cuenta seleccionada no pertenece a la sucursal.");
    }

    @Test
    void cabeceraRechazaCuentaDeOtraSucursal() {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente("CTA-2");
        when(servicioService.encontrar("CTA-2", SUCURSAL)).thenReturn(servicioEnSucursal(99, 500.0));

        assertThat(validador.cabecera(req, SUCURSAL))
                .isEqualTo("La cuenta seleccionada no pertenece a la sucursal.");
    }

    @Test
    void cabeceraRechazaCategoriaSinTarifa() {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente("CTA-3");
        Servicio sinTarifa = servicioEnSucursal(SUCURSAL, null);
        when(servicioService.encontrar("CTA-3", SUCURSAL)).thenReturn(sinTarifa);

        assertThat(validador.cabecera(req, SUCURSAL))
                .isEqualTo("La cuenta no tiene una categoría con tarifa válida.");
    }

    @Test
    void cabeceraRechazaTarifaNoPositiva() {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente("CTA-4");
        when(servicioService.encontrar("CTA-4", SUCURSAL)).thenReturn(servicioEnSucursal(SUCURSAL, 0.0));

        assertThat(validador.cabecera(req, SUCURSAL))
                .isEqualTo("La cuenta no tiene una categoría con tarifa válida.");
    }

    @Test
    void cabeceraAceptaCuentaValidaDeLaSucursal() {
        ComprobanteGuardar req = requestConFecha();
        req.setCuentaCorriente("  CTA-5  ");
        when(servicioService.encontrar("CTA-5", SUCURSAL)).thenReturn(servicioEnSucursal(SUCURSAL, 250.0));

        assertThat(validador.cabecera(req, SUCURSAL)).isNull();
    }

    // ---------- Etapa 2: comisión ----------

    @Test
    void comisionRechazaCodigoAusente() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());

        assertThat(validador.comision(req)).isEqualTo("Seleccione una comision.");
    }

    @Test
    void comisionRechazaCodigoInexistente() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setCodigoComision(42);
        when(comisionService.encontrar(any(Comision.class))).thenReturn(null);

        assertThat(validador.comision(req)).isEqualTo("La comision seleccionada no es valida.");
    }

    @Test
    void comisionAceptaCodigoExistente() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setCodigoComision(3);
        when(comisionService.encontrar(any(Comision.class))).thenReturn(new Comision(3));

        assertThat(validador.comision(req)).isNull();
    }

    // ---------- Etapa 4: numeración ----------

    @Test
    void numeracionEnAutoimpresorSiempreAcepta() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setNumeroComprobante(null);

        assertThat(validador.numeracion(req, detalleConRango(1, 10), true)).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5, 10_000_000})
    void numeracionManualRechazaFueraDeLimitesGenerales(int numero) {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setNumeroComprobante(numero);

        assertThat(validador.numeracion(req, detalleConRango(1, 100), false))
                .isEqualTo("Ingrese un número válido para el comprobante manual.");
    }

    @Test
    void numeracionManualRechazaNumeroNulo() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setNumeroComprobante(null);

        assertThat(validador.numeracion(req, detalleConRango(1, 100), false))
                .isEqualTo("Ingrese un número válido para el comprobante manual.");
    }

    @Test
    void numeracionManualRechazaFueraDelRangoAutorizado() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setNumeroComprobante(150);

        assertThat(validador.numeracion(req, detalleConRango(1, 100), false))
                .isEqualTo("El número del comprobante está fuera del rango autorizado para el detalle de timbrado (1 a 100).");
    }

    @Test
    void numeracionManualAceptaDentroDelRango() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setNumeroComprobante(100);

        assertThat(validador.numeracion(req, detalleConRango(1, 100), false)).isNull();
    }

    @Test
    void numeracionManualUsaLimitesPorDefectoSiDetalleNoTieneRango() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setNumeroComprobante(5_000_000);
        // Anular el rango explícitamente: el valor por defecto del campo es 1..9999999,
        // así que sin esto no se ejercería la rama de límites por defecto.
        DetalleTimbrado sinRango = new DetalleTimbrado();
        sinRango.setNumeroDesde(null);
        sinRango.setNumeroHasta(null);

        assertThat(validador.numeracion(req, sinRango, false)).isNull();
    }

    // ---------- Etapa 5: cantidad de pago ----------

    @Test
    void cantidadPagoRechazaCantidadAusenteONegativa() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setCantidadPago(null);

        assertThat(validador.cantidadPago(req)).isEqualTo("Ingrese una cantidad de pago válida.");

        req.setCantidadPago(-1);
        assertThat(validador.cantidadPago(req)).isEqualTo("Ingrese una cantidad de pago válida.");
    }

    @Test
    void cantidadPagoExigeMedioDePagoSiNoEstaAnulado() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setCantidadPago(2);

        assertThat(validador.cantidadPago(req)).isEqualTo("Agregue al menos un medio de pago.");
    }

    @Test
    void cantidadPagoCeroEsAnuladoYNoExigePagos() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setCantidadPago(0);

        assertThat(validador.cantidadPago(req)).isNull();
    }

    @Test
    void cantidadPagoAceptaConMedioDePago() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of(pagoValido(1, 5000.0)));
        req.setCantidadPago(1);

        assertThat(validador.cantidadPago(req)).isNull();
    }

    // ---------- Etapa 6: medios de pago ----------

    @Test
    void mediosDePagoRechazaSinMetodo() {
        DetallePago sinMetodo = new DetallePago();
        sinMetodo.setDetallePagoPK(new DetallePagoPK());
        sinMetodo.setImporte(100.0);
        ComprobanteGuardar req = new ComprobanteGuardar(List.of(sinMetodo));

        assertThat(validador.mediosDePago(req)).isEqualTo("Existe un medio de pago incompleto o inválido.");
    }

    @Test
    void mediosDePagoRechazaImporteNoPositivo() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of(pagoValido(1, 0.0)));

        assertThat(validador.mediosDePago(req)).isEqualTo("Existe un medio de pago incompleto o inválido.");
    }

    @Test
    void mediosDePagoRechazaImporteNulo() {
        DetallePago sinImporte = pagoValido(1, 1.0);
        sinImporte.setImporte(null);
        ComprobanteGuardar req = new ComprobanteGuardar(List.of(sinImporte));

        assertThat(validador.mediosDePago(req)).isEqualTo("Existe un medio de pago incompleto o inválido.");
    }

    @Test
    void mediosDePagoAceptaTodosCompletos() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of(pagoValido(1, 100.0), pagoValido(2, 50.0)));

        assertThat(validador.mediosDePago(req)).isNull();
    }

    // ---------- Predicados puros ----------

    @Test
    void timbradoNoHabilitadoSiNoHayDetalle() {
        assertThat(ValidadorComprobante.timbradoNoHabilitado(null, false, 0, 0)).isTrue();
    }

    @Test
    void timbradoNoHabilitadoSiDetalleNoEstaActivo() {
        DetalleTimbrado inactivo = detalleConEstado(2);

        assertThat(ValidadorComprobante.timbradoNoHabilitado(inactivo, false, 1, 1)).isTrue();
    }

    @Test
    void timbradoNoHabilitadoManualSinSerieConfigurada() {
        DetalleTimbrado sinSerie = detalleConEstado(1);

        assertThat(ValidadorComprobante.timbradoNoHabilitado(sinSerie, false, 0, 0)).isTrue();
    }

    @Test
    void timbradoNoHabilitadoSiSerieNoCoincide() {
        DetalleTimbrado activo = detalleConEstado(1);
        activo.setSerie(new Serie(5));

        assertThat(ValidadorComprobante.timbradoNoHabilitado(activo, false, 5, 6)).isTrue();
    }

    @Test
    void timbradoHabilitadoConEstadoActivoYSerieCoincidente() {
        DetalleTimbrado activo = detalleConEstado(1);
        activo.setSerie(new Serie(5));

        assertThat(ValidadorComprobante.timbradoNoHabilitado(activo, false, 5, 5)).isFalse();
    }

    @Test
    void serieConfiguradaEsCeroSinDetalleOSinSerie() {
        assertThat(ValidadorComprobante.serieConfigurada(null)).isZero();
        assertThat(ValidadorComprobante.serieConfigurada(new DetalleTimbrado())).isZero();
    }

    @Test
    void fechaVigenciaConvierteYAceptaNulo() {
        assertThat(ValidadorComprobante.fechaVigencia(null)).isNull();
        java.util.Date fecha = java.util.Date.from(HOY.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        assertThat(ValidadorComprobante.fechaVigencia(fecha)).isEqualTo(HOY);
    }

    // ---------- Helpers ----------

    private static ComprobanteGuardar requestConFecha() {
        ComprobanteGuardar req = new ComprobanteGuardar(List.of());
        req.setFechaPago(HOY);
        return req;
    }

    private static Servicio servicioEnSucursal(int codigoSucursal, Double tarifa) {
        Servicio servicio = new Servicio();
        Sucursal sucursal = new Sucursal(codigoSucursal);
        servicio.setSucursal(sucursal);
        Categoria categoria = new Categoria();
        categoria.setTarifa(tarifa);
        servicio.setCategoria(categoria);
        return servicio;
    }

    private static DetalleTimbrado detalleConRango(int desde, int hasta) {
        DetalleTimbrado detalle = new DetalleTimbrado();
        detalle.setNumeroDesde(desde);
        detalle.setNumeroHasta(hasta);
        return detalle;
    }

    private static DetalleTimbrado detalleConEstado(int codigoEstado) {
        DetalleTimbrado detalle = new DetalleTimbrado();
        detalle.setEstado(new Estado(codigoEstado));
        return detalle;
    }

    private static DetallePago pagoValido(int codigoMetodo, double importe) {
        DetallePago pago = new DetallePago();
        DetallePagoPK clave = new DetallePagoPK();
        clave.setCodigoMetodoPago(codigoMetodo);
        pago.setDetallePagoPK(clave);
        pago.setImporte(importe);
        return pago;
    }
}
