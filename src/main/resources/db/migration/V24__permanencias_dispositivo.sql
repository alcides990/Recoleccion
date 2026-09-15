CREATE TABLE IF NOT EXISTS permanencias_dispositivo (
    codigo_permanencia BIGINT NOT NULL AUTO_INCREMENT,
    id_sincronizacion CHAR(36) NOT NULL,
    id_dispositivo VARCHAR(64) NOT NULL,
    codigo_cobrador INT NOT NULL,
    codigo_sucursal INT NOT NULL,
    latitud DECIMAL(10,7) NOT NULL,
    longitud DECIMAL(10,7) NOT NULL,
    fecha_llegada DATETIME NOT NULL,
    fecha_salida DATETIME NOT NULL,
    duracion_segundos BIGINT NOT NULL,
    fecha_recepcion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (codigo_permanencia),
    UNIQUE KEY uq_permanencia_sincronizacion (id_sincronizacion),
    KEY idx_permanencia_cobrador_fecha (codigo_cobrador, fecha_llegada),
    KEY idx_permanencia_sucursal_fecha (codigo_sucursal, fecha_llegada),
    CONSTRAINT chk_permanencia_duracion CHECK (duracion_segundos >= 1200)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
