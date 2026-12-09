-- V3__miembro_asociacion_unica.sql
-- Ajustes de datos e índice para reforzar la relación única de miembros con su asociación

-- 1. Asegurar índice en asociacion_id para consultas por asociación
CREATE INDEX IF NOT EXISTS idx_miembros_asociacion
    ON finanzas_asoc.miembros(asociacion_id);

-- 2. Ejemplo de UPDATE si necesitas reasignar un miembro existente a otra asociación
-- (Descomenta y ajusta el ID de asociación o username según lo que necesites)
-- UPDATE finanzas_asoc.miembros
-- SET asociacion_id = 2
-- WHERE username = 'mgomez';