-- ============================================================================
-- SCRIPT PARA CORREGIR ENCODING EN KNOWLEDGE_BASE_RECORDS
-- ============================================================================
-- Ejecuta estos comandos en tu MySQL local para convertir a UTF8MB4
-- ============================================================================

-- 1. Verificar charset actual
SELECT @@character_set_database, @@character_set_client, @@character_set_connection;

-- 2. Convertir la base de datos a UTF8MB4
ALTER DATABASE db_testing_kh CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 3. Convertir la tabla completa
ALTER TABLE knowledge_base_records CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 4. Convertir columnas específicas que tienen texto largo
ALTER TABLE knowledge_base_records 
MODIFY titulo VARCHAR(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

ALTER TABLE knowledge_base_records 
MODIFY resultado_esperado LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

ALTER TABLE knowledge_base_records 
MODIFY escenario_gherkin LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

ALTER TABLE knowledge_base_records 
MODIFY resumen_descripcion LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

ALTER TABLE knowledge_base_records 
MODIFY precondiciones LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

ALTER TABLE knowledge_base_records 
MODIFY pasos_prueba LONGTEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 5. Verificar que se cambió correctamente
SHOW CREATE TABLE knowledge_base_records \G

-- 6. Buscar registros con caracteres dañados (Ã, â, etc)
SELECT COUNT(*) as registros_con_encoding_malo 
FROM knowledge_base_records 
WHERE titulo LIKE '%Ã%' 
   OR titulo LIKE '%â%' 
   OR resultado_esperado LIKE '%Ã%' 
   OR resultado_esperado LIKE '%â%';

-- 7. Si encuentras registros dañados, ejecuta esto para corregirlos:
UPDATE knowledge_base_records 
SET titulo = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
    titulo, 'Ã³', 'ó'), 'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã±', 'ñ'), 'Ã§', 'ç')
WHERE titulo LIKE '%Ã%' OR titulo LIKE '%â%';

UPDATE knowledge_base_records 
SET resultado_esperado = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
    resultado_esperado, 'Ã³', 'ó'), 'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã±', 'ñ'), 'Ã§', 'ç')
WHERE resultado_esperado LIKE '%Ã%' OR resultado_esperado LIKE '%â%';

-- 8. Verificar datos después de la corrección
SELECT id, titulo, resultado_esperado 
FROM knowledge_base_records 
WHERE titulo LIKE '%aplicaci%' 
LIMIT 3;
