-- Las permanencias se almacenan como puntos de llegada y salida en las tablas
-- existentes de recorridos. Se elimina la tabla paralela de la migracion previa.
DROP TABLE IF EXISTS permanencias_dispositivo;
