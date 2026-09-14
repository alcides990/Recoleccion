-- Agrega el rumbo/bearing GPS a los puntos de recorrido.
-- Ejecutar manualmente en la base donde corre el sistema, sin Flyway.

SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;

SET @ddl = IF(
    EXISTS (
        SELECT 1
          FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE()
           AND TABLE_NAME = 'puntos_recorrido_cobrador'
           AND COLUMN_NAME = 'rumbo_grados'
    ),
    'DO 0',
    'ALTER TABLE puntos_recorrido_cobrador
         ADD COLUMN rumbo_grados DECIMAL(6,2) NULL
         AFTER velocidad_metros_segundo'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME = 'puntos_recorrido_cobrador'
   AND COLUMN_NAME = 'rumbo_grados';
