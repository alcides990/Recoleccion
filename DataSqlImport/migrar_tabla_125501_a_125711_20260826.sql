-- Migra la tabla cuyo nombre literal es `125,501 a 125,711`.
-- Origen:  recoleccion_migracion.`125,501 a 125,711`
-- Destino: recoleccion.comprobantes
--
-- IMPORTANTE: 125,501 y 125,711 son numeros de registro del origen, no son
-- numeros de comprobante. El importe se obtiene de la columna importe y nunca
-- se extrae del texto de la observacion.

SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE recoleccion;

-- Conserva los comprobantes que ya existian antes de esta migracion.
CREATE TABLE IF NOT EXISTS
    backup_comprobantes_tabla_125501_125711_20260826
LIKE comprobantes;

INSERT IGNORE INTO backup_comprobantes_tabla_125501_125711_20260826
SELECT c.*
FROM comprobantes AS c
JOIN (
    SELECT
        CAST(TRIM(nrorecibo) AS UNSIGNED) AS numero_comprobante,
        CASE TRIM(tiporecibo)
            WHEN 'A' THEN 1 WHEN 'B' THEN 2 WHEN 'C' THEN 3
            WHEN 'D' THEN 4 WHEN 'E' THEN 5 WHEN 'F' THEN 6
            WHEN 'G' THEN 7 WHEN '' THEN 2
        END AS codigo_serie
    FROM recoleccion_migracion.`125,501 a 125,711`
) AS o
  ON o.numero_comprobante = c.numero_comprobante
 AND o.codigo_serie = c.codigo_serie
WHERE c.codigo_punto_expedicion = 1
  AND c.codigo_sucursal = 1
  AND c.codigo_tipo_comprobante = 1;

DROP TEMPORARY TABLE IF EXISTS tmp_origen_125501_125711;
CREATE TEMPORARY TABLE tmp_origen_125501_125711 AS
SELECT
    CAST(TRIM(nrorecibo) AS UNSIGNED) AS numero_comprobante,
    CASE TRIM(tiporecibo)
        WHEN 'A' THEN 1 WHEN 'B' THEN 2 WHEN 'C' THEN 3
        WHEN 'D' THEN 4 WHEN 'E' THEN 5 WHEN 'F' THEN 6
        WHEN 'G' THEN 7 WHEN '' THEN 2
    END AS codigo_serie,
    TRIM(cuenta) AS cuenta_corriente,
    STR_TO_DATE(NULLIF(TRIM(fechapago), ''), '%Y-%m-%d') AS fecha_pago,
    CAST(COALESCE(NULLIF(TRIM(cantidadperiodo), ''), '0') AS UNSIGNED)
        AS cantidad_pago,
    CAST(COALESCE(NULLIF(TRIM(importe), ''), '0') AS DECIMAL(12,2))
        AS importe,
    CAST(COALESCE(NULLIF(TRIM(recargo), ''), '0') AS DECIMAL(12,2))
        AS recargo,
    CAST(COALESCE(NULLIF(TRIM(codcob), ''), '0') AS UNSIGNED)
        AS codigo_cobrador,
    CASE
        WHEN TRIM(catego) = 'A240' THEN 1
        WHEN TRIM(catego) = 'FRI' THEN 2
        WHEN TRIM(catego) = '055' THEN 3
        WHEN TRIM(catego) REGEXP '^[0-9]+$'
            THEN CAST(TRIM(catego) AS UNSIGNED)
        ELSE NULL
    END AS codigo_categoria,
    LEFT(TRIM(nombre), 100) AS razon_social,
    LEFT(NULLIF(TRIM(obs), ''), 100) AS obs
FROM recoleccion_migracion.`125,501 a 125,711`;

DROP TEMPORARY TABLE IF EXISTS tmp_faltantes_125501_125711;
CREATE TEMPORARY TABLE tmp_faltantes_125501_125711 AS
SELECT
    o.*,
    s.codigo_usuario,
    cat.tarifa AS tarifa_categoria,
    COALESCE(prev.ultimo_pago_hasta, s.fecha_inicio) AS periodo_base
FROM tmp_origen_125501_125711 AS o
JOIN servicios AS s
  ON BINARY s.cuenta_corriente = BINARY o.cuenta_corriente
JOIN categorias AS cat
  ON cat.codigo_categoria = o.codigo_categoria
 AND cat.codigo_sucursal = 1
LEFT JOIN (
    SELECT cuenta_corriente, MAX(pago_hasta) AS ultimo_pago_hasta
    FROM comprobantes
    WHERE codigo_estado = 1
      AND pago_hasta IS NOT NULL
    GROUP BY cuenta_corriente
) AS prev
  ON BINARY prev.cuenta_corriente = BINARY o.cuenta_corriente
WHERE o.numero_comprobante > 0
  AND o.codigo_serie IS NOT NULL
  AND o.cuenta_corriente <> ''
  AND NOT EXISTS (
      SELECT 1
      FROM comprobantes AS c
      WHERE c.numero_comprobante = o.numero_comprobante
        AND c.codigo_serie = o.codigo_serie
        AND c.codigo_punto_expedicion = 1
        AND c.codigo_sucursal = 1
        AND c.codigo_tipo_comprobante = 1
  );

DROP TEMPORARY TABLE IF EXISTS tmp_periodos_125501_125711;
CREATE TEMPORARY TABLE tmp_periodos_125501_125711 AS
SELECT
    f.*,
    SUM(f.cantidad_pago) OVER (
        PARTITION BY f.cuenta_corriente
        ORDER BY f.fecha_pago, f.numero_comprobante, f.codigo_serie
        ROWS UNBOUNDED PRECEDING
    ) - f.cantidad_pago AS meses_previos
FROM tmp_faltantes_125501_125711 AS f;

START TRANSACTION;

-- Sincroniza los datos del origen en los comprobantes que ya existian.
-- Conserva pago_hasta y periodo_pago porque ya estaban calculados.
UPDATE comprobantes AS c
JOIN tmp_origen_125501_125711 AS o
  ON o.numero_comprobante = c.numero_comprobante
 AND o.codigo_serie = c.codigo_serie
SET
    c.cuenta_corriente = o.cuenta_corriente,
    c.razon_social = o.razon_social,
    c.fecha_emision = o.fecha_pago,
    c.fecha_pago = o.fecha_pago,
    c.tarifa = CASE
        WHEN o.cantidad_pago > 0 THEN o.importe / o.cantidad_pago
        ELSE c.tarifa
    END,
    c.cantidad_pago = o.cantidad_pago,
    c.recargo = o.recargo,
    c.total_importe = o.importe,
    c.codigo_cobrador = o.codigo_cobrador,
    c.codigo_categoria = o.codigo_categoria,
    c.codigo_estado = CASE WHEN o.cantidad_pago = 0 THEN 3 ELSE 1 END,
    c.obs = o.obs
WHERE c.codigo_punto_expedicion = 1
  AND c.codigo_sucursal = 1
  AND c.codigo_tipo_comprobante = 1;

SET @comprobantes_actualizados = ROW_COUNT();

INSERT INTO comprobantes (
    numero_comprobante, codigo_tipo_comprobante, codigo_serie,
    codigo_punto_expedicion, codigo_sucursal, codigo_timbrado,
    cuenta_corriente, razon_social, fecha_emision, fecha_pago,
    cantidad_deuda, tarifa, cantidad_pago, recargo, saldo, total_importe,
    pago_hasta, periodo_pago, codigo_condicion_venta, codigo_usuario,
    codigo_cobrador, codigo_usuario_sistema, codigo_estado,
    codigo_categoria, codigo_comision, obs
)
SELECT
    p.numero_comprobante, 1, p.codigo_serie, 1, 1, 1,
    p.cuenta_corriente, p.razon_social, p.fecha_pago, p.fecha_pago, 0,
    CASE
        WHEN p.cantidad_pago > 0 THEN p.importe / p.cantidad_pago
        ELSE COALESCE(p.tarifa_categoria, 0)
    END,
    p.cantidad_pago, p.recargo, 0, p.importe,
    CASE
        WHEN p.cantidad_pago > 0 THEN
            DATE_ADD(
                p.periodo_base,
                INTERVAL (p.meses_previos + p.cantidad_pago) MONTH
            )
        ELSE NULL
    END,
    CASE
        WHEN p.cantidad_pago <= 0 THEN NULL
        WHEN p.cantidad_pago = 1 THEN
            DATE_FORMAT(
                DATE_ADD(p.periodo_base, INTERVAL p.meses_previos MONTH),
                '%m-%Y'
            )
        ELSE CONCAT(
            DATE_FORMAT(
                DATE_ADD(p.periodo_base, INTERVAL p.meses_previos MONTH),
                '%m-%Y'
            ),
            ' / ',
            DATE_FORMAT(
                DATE_ADD(
                    p.periodo_base,
                    INTERVAL (p.meses_previos + p.cantidad_pago - 1) MONTH
                ),
                '%m-%Y'
            )
        )
    END,
    1, p.codigo_usuario, p.codigo_cobrador, 1,
    CASE WHEN p.cantidad_pago = 0 THEN 3 ELSE 1 END,
    p.codigo_categoria, 1, p.obs
FROM tmp_periodos_125501_125711 AS p;

SET @comprobantes_insertados = ROW_COUNT();

COMMIT;

SELECT
    @comprobantes_actualizados AS comprobantes_actualizados,
    @comprobantes_insertados AS comprobantes_insertados,
    (
        SELECT COUNT(*)
        FROM backup_comprobantes_tabla_125501_125711_20260826
    ) AS comprobantes_respaldados,
    (
        SELECT COUNT(*)
        FROM tmp_origen_125501_125711 AS o
        WHERE NOT EXISTS (
            SELECT 1
            FROM comprobantes AS c
            WHERE c.numero_comprobante = o.numero_comprobante
              AND c.codigo_serie = o.codigo_serie
              AND c.codigo_punto_expedicion = 1
              AND c.codigo_sucursal = 1
              AND c.codigo_tipo_comprobante = 1
        )
    ) AS comprobantes_pendientes;
