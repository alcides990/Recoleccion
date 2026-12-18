package ama.modulos.facturacionmovil;

/** Regla de comprobantes anulados: período e importe pueden ser 0 solo si queda anulado. */
final class ComprobanteAnulado {
    /** Estado ANULADO del comprobante (mismo código que usa el resto del sistema). */
    static final int CODIGO_ESTADO_ANULADO = 3;

    private ComprobanteAnulado() { }

    /** true si el comprobante se registra como anulado, en cuyo caso período e importe pueden ser 0. */
    static boolean permitePeriodoEImporteCero(boolean anulado) {
        return anulado;
    }
}
