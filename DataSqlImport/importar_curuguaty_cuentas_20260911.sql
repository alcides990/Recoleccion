-- Importacion manual de Curuguaty desde recoleccion_migracion.curuguaty_cuentas.
-- No es Flyway. Es idempotente: no duplica usuarios, manzanas ni servicios.

SET NAMES utf8mb4;

SET @codigo_ciudad_curuguaty := (
    SELECT codigo_ciudad
      FROM recoleccion.ciudades
     WHERE UPPER(TRIM(ciudad)) = 'CURUGUATY'
     LIMIT 1
);

SET @codigo_empresa_base := (
    SELECT codigo_empresa
      FROM recoleccion.empresas
     ORDER BY codigo_empresa
     LIMIT 1
);

SET @codigo_sucursal_curuguaty := (
    SELECT codigo_sucursal
      FROM (
          SELECT us.codigo_sucursal, 0 AS orden
            FROM recoleccion.usuarios_sistema us
           WHERE UPPER(TRIM(us.usuario)) LIKE 'CURU%'
          UNION ALL
          SELECT s.codigo_sucursal, 1 AS orden
            FROM recoleccion.sucursales s
            JOIN recoleccion.ciudades c ON c.codigo_ciudad = s.codigo_ciudad
           WHERE UPPER(TRIM(c.ciudad)) = 'CURUGUATY'
          UNION ALL
          SELECT s.codigo_sucursal, 2 AS orden
            FROM recoleccion.sucursales s
           WHERE UPPER(TRIM(s.sucursal)) = 'CURUGUATY'
      ) candidatos
     ORDER BY orden, codigo_sucursal
     LIMIT 1
);

SET @codigo_sucursal_curuguaty := COALESCE(
    @codigo_sucursal_curuguaty,
    (SELECT COALESCE(MAX(codigo_sucursal), 0) + 1 FROM recoleccion.sucursales)
);

INSERT INTO recoleccion.sucursales (
    codigo_sucursal,
    sucursal,
    celular,
    telefono,
    direccion,
    codigo_ciudad,
    codigo_empresa
)
SELECT @codigo_sucursal_curuguaty,
       'CURUGUATY',
       '',
       '',
       'CURUGUATY',
       @codigo_ciudad_curuguaty,
       @codigo_empresa_base
  FROM DUAL
 WHERE @codigo_ciudad_curuguaty IS NOT NULL
   AND @codigo_empresa_base IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
         FROM recoleccion.sucursales
        WHERE codigo_sucursal = @codigo_sucursal_curuguaty
   );

SELECT CONCAT('Sucursal Curuguaty: ', @codigo_sucursal_curuguaty) AS estado_importacion;

SELECT COUNT(*) AS cuentas_origen_curuguaty
  FROM recoleccion_migracion.curuguaty_cuentas c
 WHERE c.cuenta_corriente IS NOT NULL
   AND TRIM(c.cuenta_corriente) <> '';

CREATE TEMPORARY TABLE tmp_curuguaty_origen AS
SELECT LEFT(TRIM(c.cuenta_corriente), 45) AS cuenta_corriente,
       LEFT(COALESCE(NULLIF(TRIM(c.documento), ''), '0'), 45) AS numero_documento,
       LEFT(COALESCE(NULLIF(TRIM(c.titular), ''), 'SIN NOMBRE'), 100) AS nombre,
       '' AS celular,
       LEFT(COALESCE(NULLIF(TRIM(c.distrito), ''), 'CURUGUATY'), 75) AS barrio,
       LEFT(CONCAT(
           'Zona ', COALESCE(c.zona, 0),
           ', Manzana ', COALESCE(c.manzana, 0),
           ', Lote ', COALESCE(c.lote, 0)
       ), 150) AS direccion,
       CURRENT_DATE AS fecha_inicio,
       LEFT(CONCAT(
           'Origen Curuguaty. Situacion: ', COALESCE(c.situacion, ''),
           '. Estado: ', COALESCE(c.estado, '')
       ), 150) AS observacion,
       COALESCE(
           c.manzana,
           CAST(NULLIF(SUBSTRING_INDEX(SUBSTRING_INDEX(TRIM(c.cuenta_corriente), '-', 2), '-', -1), '') AS UNSIGNED),
           0
       ) AS codigo_manzana
  FROM recoleccion_migracion.curuguaty_cuentas c
 WHERE c.cuenta_corriente IS NOT NULL
   AND TRIM(c.cuenta_corriente) <> ''
 GROUP BY LEFT(TRIM(c.cuenta_corriente), 45),
          LEFT(COALESCE(NULLIF(TRIM(c.documento), ''), '0'), 45),
          LEFT(COALESCE(NULLIF(TRIM(c.titular), ''), 'SIN NOMBRE'), 100),
          LEFT(COALESCE(NULLIF(TRIM(c.distrito), ''), 'CURUGUATY'), 75),
          LEFT(CONCAT(
              'Zona ', COALESCE(c.zona, 0),
              ', Manzana ', COALESCE(c.manzana, 0),
              ', Lote ', COALESCE(c.lote, 0)
          ), 150),
          LEFT(CONCAT(
              'Origen Curuguaty. Situacion: ', COALESCE(c.situacion, ''),
              '. Estado: ', COALESCE(c.estado, '')
          ), 150),
          COALESCE(
              c.manzana,
              CAST(NULLIF(SUBSTRING_INDEX(SUBSTRING_INDEX(TRIM(c.cuenta_corriente), '-', 2), '-', -1), '') AS UNSIGNED),
              0
          );

CREATE TABLE IF NOT EXISTS recoleccion.backup_curuguaty_usuarios_20260911 AS
SELECT u.*
  FROM recoleccion.usuarios u
 WHERE u.codigo_sucursal = @codigo_sucursal_curuguaty
   AND EXISTS (
       SELECT 1
         FROM tmp_curuguaty_origen c
        WHERE BINARY c.cuenta_corriente = BINARY u.cuenta_temporal
   );

CREATE TABLE IF NOT EXISTS recoleccion.backup_curuguaty_servicios_20260911 AS
SELECT s.*
  FROM recoleccion.servicios s
 WHERE s.codigo_sucursal = @codigo_sucursal_curuguaty
   AND EXISTS (
       SELECT 1
         FROM tmp_curuguaty_origen c
        WHERE BINARY c.cuenta_corriente = BINARY s.cuenta_corriente
   );

INSERT INTO recoleccion.categorias (
    codigo_categoria,
    categoria,
    tarifa,
    fecha_modificacion,
    codigo_sucursal
)
SELECT 0,
       'SIN ASIGNAR',
       0,
       CURRENT_DATE,
       @codigo_sucursal_curuguaty
  FROM DUAL
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
         FROM recoleccion.categorias
        WHERE codigo_categoria = 0
   );

SET @codigo_cobrador_sin_asignar := (
    SELECT codigo_cobrador
      FROM recoleccion.cobradores
     WHERE codigo_sucursal = @codigo_sucursal_curuguaty
       AND UPPER(TRIM(CONCAT(COALESCE(nombre, ''), ' ', COALESCE(apellido, '')))) LIKE '%SIN ASIGNAR%'
     ORDER BY codigo_cobrador
     LIMIT 1
);

SET @codigo_cobrador_sin_asignar := COALESCE(
    @codigo_cobrador_sin_asignar,
    (SELECT COALESCE(MAX(codigo_cobrador), 0) + 1 FROM recoleccion.cobradores)
);

INSERT INTO recoleccion.cobradores (
    codigo_cobrador,
    nombre,
    apellido,
    celular,
    direccion,
    codigo_estado,
    codigo_sucursal
)
SELECT @codigo_cobrador_sin_asignar,
       'SIN ASIGNAR',
       '',
       '',
       '',
       1,
       @codigo_sucursal_curuguaty
  FROM DUAL
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
         FROM recoleccion.cobradores
        WHERE codigo_cobrador = @codigo_cobrador_sin_asignar
   );

SET @codigo_zona_sin_asignar := (
    SELECT codigo_zona
      FROM recoleccion.zonas
     WHERE codigo_sucursal = @codigo_sucursal_curuguaty
       AND UPPER(TRIM(zona)) = 'SIN ASIGNAR'
     ORDER BY codigo_zona
     LIMIT 1
);

SET @codigo_zona_sin_asignar := COALESCE(
    @codigo_zona_sin_asignar,
    (SELECT COALESCE(MAX(codigo_zona), 0) + 1 FROM recoleccion.zonas)
);

INSERT INTO recoleccion.zonas (
    codigo_zona,
    zona,
    codigo_cobrador,
    codigo_sucursal
)
SELECT @codigo_zona_sin_asignar,
       'SIN ASIGNAR',
       @codigo_cobrador_sin_asignar,
       @codigo_sucursal_curuguaty
  FROM DUAL
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
         FROM recoleccion.zonas
        WHERE codigo_zona = @codigo_zona_sin_asignar
   );

INSERT INTO recoleccion.manzanas (
    codigo_manzana,
    codigo_zona,
    codigo_sucursal
)
SELECT origen.codigo_manzana,
       @codigo_zona_sin_asignar,
       @codigo_sucursal_curuguaty
  FROM (
      SELECT DISTINCT codigo_manzana
        FROM tmp_curuguaty_origen
       WHERE codigo_manzana IS NOT NULL
  ) origen
  LEFT JOIN recoleccion.manzanas existente
    ON existente.codigo_sucursal = @codigo_sucursal_curuguaty
   AND existente.codigo_manzana = origen.codigo_manzana
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND existente.codigo_manzana IS NULL;

SELECT ROW_COUNT() AS manzanas_insertadas_curuguaty;

SET @codigo_usuario_base := (
    SELECT COALESCE(MAX(codigo_usuario), 0)
      FROM recoleccion.usuarios
);

INSERT INTO recoleccion.usuarios (
    codigo_usuario,
    codigo_tipo_documento,
    numero_documento,
    nombre,
    apellido,
    celular,
    barrio,
    direccion,
    codigo_sucursal,
    codigo_estado,
    observacion,
    cuenta_temporal
)
SELECT @codigo_usuario_base + ROW_NUMBER() OVER (ORDER BY origen.cuenta_corriente),
       1,
       origen.numero_documento,
       origen.nombre,
       '',
       origen.celular,
       origen.barrio,
       origen.direccion,
       @codigo_sucursal_curuguaty,
       1,
       '',
       origen.cuenta_corriente
  FROM tmp_curuguaty_origen origen
  LEFT JOIN recoleccion.usuarios existente
    ON existente.codigo_sucursal = @codigo_sucursal_curuguaty
   AND BINARY existente.cuenta_temporal = BINARY origen.cuenta_corriente
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND existente.codigo_usuario IS NULL;

SELECT ROW_COUNT() AS usuarios_insertados_curuguaty;

INSERT INTO recoleccion.servicios (
    cuenta_corriente,
    direccion,
    fecha_inicio,
    ocupado,
    codigo_usuario,
    codigo_categoria,
    codigo_sucursal,
    codigo_manzana,
    codigo_estado,
    observacion
)
SELECT origen.cuenta_corriente,
       origen.direccion,
       origen.fecha_inicio,
       'OCUPADO',
       usuario.codigo_usuario,
       0,
       @codigo_sucursal_curuguaty,
       origen.codigo_manzana,
       1,
       origen.observacion
  FROM tmp_curuguaty_origen origen
  JOIN recoleccion.usuarios usuario
    ON usuario.codigo_sucursal = @codigo_sucursal_curuguaty
   AND BINARY usuario.cuenta_temporal = BINARY origen.cuenta_corriente
  JOIN recoleccion.categorias categoria
    ON categoria.codigo_categoria = 0
  JOIN recoleccion.manzanas manzana
    ON manzana.codigo_sucursal = @codigo_sucursal_curuguaty
   AND manzana.codigo_manzana = origen.codigo_manzana
  LEFT JOIN recoleccion.servicios existente
    ON existente.codigo_sucursal = @codigo_sucursal_curuguaty
   AND BINARY existente.cuenta_corriente = BINARY origen.cuenta_corriente
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND existente.cuenta_corriente IS NULL;

SELECT ROW_COUNT() AS servicios_insertados_curuguaty;

SELECT origen.cuenta_corriente,
       origen.codigo_manzana,
       CASE
           WHEN usuario.codigo_usuario IS NULL THEN 'FALTA USUARIO'
           WHEN categoria.codigo_categoria IS NULL THEN 'FALTA CATEGORIA SIN ASIGNAR'
           WHEN manzana.codigo_manzana IS NULL THEN 'FALTA MANZANA'
           WHEN existente.cuenta_corriente IS NOT NULL THEN 'YA EXISTE SERVICIO EN CURUGUATY'
           ELSE 'LISTO PARA INSERTAR'
       END AS motivo
  FROM tmp_curuguaty_origen origen
  LEFT JOIN recoleccion.usuarios usuario
    ON usuario.codigo_sucursal = @codigo_sucursal_curuguaty
   AND BINARY usuario.cuenta_temporal = BINARY origen.cuenta_corriente
  LEFT JOIN recoleccion.categorias categoria
    ON categoria.codigo_categoria = 0
  LEFT JOIN recoleccion.manzanas manzana
    ON manzana.codigo_sucursal = @codigo_sucursal_curuguaty
   AND manzana.codigo_manzana = origen.codigo_manzana
  LEFT JOIN recoleccion.servicios existente
    ON existente.codigo_sucursal = @codigo_sucursal_curuguaty
   AND BINARY existente.cuenta_corriente = BINARY origen.cuenta_corriente
 WHERE @codigo_sucursal_curuguaty IS NOT NULL
   AND (
       usuario.codigo_usuario IS NULL
       OR categoria.codigo_categoria IS NULL
       OR manzana.codigo_manzana IS NULL
       OR existente.cuenta_corriente IS NOT NULL
   )
 LIMIT 100;

SELECT 'sucursal_curuguaty' AS tabla, COUNT(*) AS total
  FROM recoleccion.sucursales
 WHERE codigo_sucursal = @codigo_sucursal_curuguaty
UNION ALL
SELECT 'categoria_sin_asignar', COUNT(*)
  FROM recoleccion.categorias
 WHERE codigo_categoria = 0
UNION ALL
SELECT 'zona_sin_asignar_curuguaty', COUNT(*)
  FROM recoleccion.zonas
 WHERE codigo_sucursal = @codigo_sucursal_curuguaty
   AND codigo_zona = @codigo_zona_sin_asignar
UNION ALL
SELECT 'manzanas_curuguaty', COUNT(*)
  FROM recoleccion.manzanas
 WHERE codigo_sucursal = @codigo_sucursal_curuguaty
UNION ALL
SELECT 'usuarios_curuguaty', COUNT(*)
  FROM recoleccion.usuarios
 WHERE codigo_sucursal = @codigo_sucursal_curuguaty
UNION ALL
SELECT 'servicios_curuguaty', COUNT(*)
  FROM recoleccion.servicios
 WHERE codigo_sucursal = @codigo_sucursal_curuguaty;
