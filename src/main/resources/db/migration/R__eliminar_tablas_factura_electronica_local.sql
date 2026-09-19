-- La generación, firma, envío, eventos y archivos de factura electrónica son
-- responsabilidad exclusiva de la API SIFEN desacoplada. Recolección conserva
-- solamente el comprobante operativo y la referencia externa usada por la API.
-- Es repetible e idempotente para convivir con las migraciones V4-V7 de la rama
-- del autoimpresor sin alterar su orden. El orden respeta eventos -> documentos.
DROP TABLE IF EXISTS factura_electronica_eventos;
DROP TABLE IF EXISTS factura_electronica_documentos;
