package ama.controladorMVC;

import ama.dominio.ComprobanteGuardar;
import ama.dominio.Comision;
import ama.dominio.DetalleTimbrado;
import ama.dominio.Servicio;
import ama.dominio.Timbrado;
import ama.dominio.TipoComprobante;
import ama.servicio.ComisionService;
import ama.servicio.ServicioService;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Validaciones de un comprobante por etapas. Cada etapa devuelve el mensaje de error, o null
 * si pasa. Las etapas se llaman en el mismo orden que antes en el controlador, porque algunas
 * mutan el request y el orden de esas mutaciones importa.
 */
final class ValidadorComprobante {

    private final ServicioService servicioService;
    private final ComisionService comisionService;

    ValidadorComprobante(ServicioService servicioService, ComisionService comisionService) {
        this.servicioService = servicioService;
        this.comisionService = comisionService;
    }

    /** Etapa 1: fecha, cuenta corriente y pertenencia a la sucursal, con tarifa válida. */
    String cabecera(ComprobanteGuardar request, Integer codigoSucursal) {
        if (request.getFechaPago() == null) {
            return "Seleccione la fecha de pago.";
        }
        if (request.getCuentaCorriente() == null || request.getCuentaCorriente().isBlank()) {
            return "Seleccione una cuenta corriente.";
        }
        Servicio servicio = servicioService.encontrar(request.getCuentaCorriente().trim(), codigoSucursal);
        if (servicio == null || servicio.getSucursal() == null
                || !codigoSucursal.equals(servicio.getSucursal().getCodigoSucursal())) {
            return "La cuenta seleccionada no pertenece a la sucursal.";
        }
        if (servicio.getCategoria() == null || servicio.getCategoria().getTarifa() == null
                || servicio.getCategoria().getTarifa() <= 0) {
            return "La cuenta no tiene una categoría con tarifa válida.";
        }
        return null;
    }

    /**
     * Etapa 3: el timbrado del punto debe estar seleccionado, existir, corresponder al tipo de
     * comprobante, estar habilitado con la serie solicitada, vigente y con número fiscal.
     * No muta el request: el controlador aplica la serie configurada tras esta etapa.
     */
    String timbrado(ComprobanteGuardar request, DetalleTimbrado detalle, boolean autoimpresor,
            TipoComprobante tipo, LocalDate hoy) {
        if (request.getCodigoTimbrado() == null) {
            return "Seleccione un timbrado para el punto de expedición.";
        }
        if (tipo == null) {
            return "El tipo de comprobante seleccionado no existe.";
        }
        boolean tipoAutoimpresor = tipo.getNombreTipoComprobante() != null
                && tipo.getNombreTipoComprobante().trim().toUpperCase().contains("AUTOIMPRESOR");
        if (detalle != null && tipoAutoimpresor != autoimpresor) {
            return "El timbrado seleccionado no corresponde al tipo de comprobante.";
        }
        Integer serieConfigurada = serieConfigurada(detalle);
        Integer serieSolicitada = request.getCodigoSerie() == null ? 0 : request.getCodigoSerie();
        if (timbradoNoHabilitado(detalle, autoimpresor, serieConfigurada, serieSolicitada)) {
            return "El timbrado y la serie no están habilitados para el punto de expedición.";
        }
        Timbrado vigente = detalle.getTimbrado();
        LocalDate inicio = fechaVigencia(vigente.getFechaInicio());
        LocalDate fin = fechaVigencia(vigente.getFechaFin());
        if (vigente.getEstado() == null || vigente.getEstado().getCodigoEstado() != 1
                || inicio == null || fin == null || hoy.isBefore(inicio) || hoy.isAfter(fin)) {
            return "El timbrado seleccionado no está activo o está fuera de vigencia.";
        }
        if (vigente.getNumeroTimbrado() == null) {
            return "El timbrado seleccionado no tiene número fiscal configurado.";
        }
        return null;
    }

    /** Indica si el timbrado no está habilitado para emitir. Predicado puro. */
    static boolean timbradoNoHabilitado(DetalleTimbrado detalle, boolean autoimpresor,
            Integer serieConfigurada, Integer serieSolicitada) {
        return detalle == null
                || detalle.getEstado() == null || detalle.getEstado().getCodigoEstado() != 1
                || (!autoimpresor && detalle.getSerie() == null)
                || !serieConfigurada.equals(serieSolicitada);
    }

    /**
     * Etapa 4: en modo manual, el número debe estar entre 1 y 9.999.999 y dentro del rango
     * autorizado del detalle. En autoimpresor no aplica: el número lo asigna el numerador.
     * No muta el request.
     */
    String numeracion(ComprobanteGuardar request, DetalleTimbrado detalle, boolean autoimpresor) {
        if (autoimpresor) {
            return null;
        }
        Integer numero = request.getNumeroComprobante();
        if (numero == null || numero < 1 || numero > 9_999_999) {
            return "Ingrese un número válido para el comprobante manual.";
        }
        int desde = detalle.getNumeroDesde() == null ? 1 : detalle.getNumeroDesde();
        int hasta = detalle.getNumeroHasta() == null ? 9_999_999 : detalle.getNumeroHasta();
        if (numero < desde || numero > hasta) {
            return "El número del comprobante está fuera del rango autorizado para el detalle de timbrado ("
                    + detalle.getNumeroDesde() + " a " + detalle.getNumeroHasta() + ").";
        }
        return null;
    }

    /**
     * Etapa 5: la cantidad de pago debe ser un número no negativo. Si es mayor que 0 (no anulado),
     * debe haber al menos un medio de pago. Cantidad 0 es un comprobante anulado y no exige pagos.
     * No muta el request: el controlador vacía los pagos después, si corresponde.
     */
    String cantidadPago(ComprobanteGuardar request) {
        if (request.getCantidadPago() == null || request.getCantidadPago() < 0) {
            return "Ingrese una cantidad de pago válida.";
        }
        boolean anulado = request.getCantidadPago() == 0;
        if (!anulado && (request.getDetallePago() == null || request.getDetallePago().isEmpty())) {
            return "Agregue al menos un medio de pago.";
        }
        return null;
    }

    /**
     * Indica si algún medio de pago está incompleto: sin método, o con importe nulo o no positivo.
     * Predicado puro.
     */
    static boolean hayMedioDePagoInvalido(java.util.List<ama.dominio.DetallePago> pagos) {
        return pagos.stream().anyMatch(pago ->
                pago.getDetallePagoPK() == null || pago.getDetallePagoPK().getCodigoMetodoPago() == null
                        || pago.getImporte() == null || pago.getImporte() <= 0);
    }

    /**
     * Etapa 6: cada medio de pago debe tener método, e importe positivo. No muta el request:
     * la consolidación por método ocurre después, en el controlador.
     */
    String mediosDePago(ComprobanteGuardar request) {
        if (ValidadorComprobante.hayMedioDePagoInvalido(request.getDetallePago())) {
            return "Existe un medio de pago incompleto o inválido.";
        }
        return null;
    }

    /** Serie que corresponde al detalle de timbrado, o 0 si no tiene. Predicado puro. */
    static Integer serieConfigurada(DetalleTimbrado detalle) {
        return detalle == null || detalle.getSerie() == null ? 0 : detalle.getSerie().getCodigoSerie();
    }

    static LocalDate fechaVigencia(java.util.Date fecha) {
        return fecha == null ? null
                : java.time.Instant.ofEpochMilli(fecha.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /**
     * Etapa 2: la comisión debe estar seleccionada y existir.
     */
    String comision(ComprobanteGuardar request) {
        if (request.getCodigoComision() == null) {
            return "Seleccione una comision.";
        }
        Comision comision = comisionService.encontrar(new Comision(request.getCodigoComision()));
        if (comision == null) {
            return "La comision seleccionada no es valida.";
        }
        return null;
    }
}
