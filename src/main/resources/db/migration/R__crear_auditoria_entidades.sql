CREATE TABLE IF NOT EXISTS auditoria_entidades (
    codigo_auditoria BIGINT NOT NULL AUTO_INCREMENT,
    entidad VARCHAR(20) NOT NULL,
    accion VARCHAR(30) NOT NULL,
    identificador VARCHAR(100) NOT NULL,
    codigo_sucursal INT NOT NULL,
    codigo_usuario_sistema INT NULL,
    fecha_evento DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    datos_antes JSON NULL,
    datos_despues JSON NULL,
    motivo VARCHAR(500) NULL,
    PRIMARY KEY (codigo_auditoria),
    INDEX idx_auditoria_entidad_sucursal_fecha
        (codigo_sucursal, entidad, fecha_evento, codigo_auditoria),
    INDEX idx_auditoria_entidad_registro
        (entidad, identificador, fecha_evento, codigo_auditoria),
    INDEX idx_auditoria_entidad_usuario
        (codigo_usuario_sistema, fecha_evento),
    CONSTRAINT chk_auditoria_entidad
        CHECK (entidad IN ('USUARIO', 'CUENTA', 'CATEGORIA')),
    CONSTRAINT chk_auditoria_entidad_accion
        CHECK (accion IN ('ALTA', 'MODIFICACION', 'ELIMINACION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
