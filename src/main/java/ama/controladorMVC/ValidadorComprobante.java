package ama.controladorMVC;

import ama.dominio.ComprobanteGuardar;
import ama.dominio.Comision;
import ama.dominio.Servicio;
import ama.servicio.ComisionService;
import ama.servicio.ServicioService;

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

    /** Etapa 2: la comisión debe estar seleccionada y existir. */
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
