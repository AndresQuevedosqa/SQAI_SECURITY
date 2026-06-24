-- Script de inicialización para MySQL en Docker
-- Crea usuario admin y base db_testing_kh si no existen, y otorga permisos

CREATE DATABASE IF NOT EXISTS db_testing_kh;

CREATE USER IF NOT EXISTS 'admin'@'%' IDENTIFIED BY 'Colombia2025*';
GRANT ALL PRIVILEGES ON db_testing_kh.* TO 'admin'@'%';
FLUSH PRIVILEGES;
