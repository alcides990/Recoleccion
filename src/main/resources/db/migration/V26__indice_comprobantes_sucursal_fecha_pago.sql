-- La tabla de comprobantes ordena por fecha de pago dentro de cada sucursal. Sin este índice,
-- cada página lee y ordena toda la sucursal (filesort). Con él, MySQL recorre las filas ya en
-- orden y se detiene al completar la página.
SET @existe := (
    SELECT COUNT(*)
      FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'comprobantes'
       AND INDEX_NAME = 'idx_comprobantes_sucursal_fecha_pago'
);
SET @sql := IF(@existe = 0,
    'CREATE INDEX idx_comprobantes_sucursal_fecha_pago ON comprobantes (codigo_sucursal, fecha_pago)',
    'SELECT 1');
PREPARE sentencia FROM @sql;
EXECUTE sentencia;
DEALLOCATE PREPARE sentencia;
