-- Roles del sistema
INSERT INTO finanzas_asoc.roles (descripcion, estatus) VALUES
('ROLE_SYS_ADMIN', TRUE),
('ROLE_ADMIN', TRUE),
('ROLE_CONSULTA', TRUE);

-- Asociacion inicial por defecto
INSERT INTO finanzas_asoc.asociaciones (nombre, codigo_acceso, rfc) VALUES
('Asociación Civil Unión y Desarrollo', 'ASOC-2026-01', 'AUD260101XYZ');

-- Categorias financieras de Ingresos y Egresos
INSERT INTO finanzas_asoc.categorias (nombre, tipo_aplicable) VALUES
('Cuotas Ordinarias', 'INGRESO'),
('Aportaciones Extraordinarias', 'INGRESO'),
('Donativos y Patrocinios', 'INGRESO'),
('Eventos y Recaudación', 'INGRESO'),
('Gastos Operativos y Oficina', 'EGRESO'),
('Mantenimiento e Infraestructura', 'EGRESO'),
('Servicios Públicos (Luz, Agua, Internet)', 'EGRESO'),
('Honorarios y Servicios Profesionales', 'EGRESO'),
('Proyectos Comunitarios / Ayudas', 'EGRESO');

-- Usuarios iniciales (Contraseñas encriptadas con BCrypt: "12345")
-- Hash BCrypt de "12345": $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
INSERT INTO finanzas_asoc.miembros (nombre, username, password, role_id, tipo_membresia, asociacion_id, is_administrador, activo) VALUES
('Administrador de Sistema', 'sysadmin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
 (SELECT id FROM finanzas_asoc.roles WHERE descripcion = 'ROLE_SYS_ADMIN'), 'DIRECTIVO', 1, FALSE, TRUE),

('Tesorero General (Admin)', 'admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
 (SELECT id FROM finanzas_asoc.roles WHERE descripcion = 'ROLE_ADMIN'), 'APORTADOR', 1, TRUE, TRUE),

('Socio Auditor (Solo Consulta)', 'consulta', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
 (SELECT id FROM finanzas_asoc.roles WHERE descripcion = 'ROLE_CONSULTA'), 'APORTADOR', 1, FALSE, TRUE),

('María Elena Gómez', 'mgomez', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
 (SELECT id FROM finanzas_asoc.roles WHERE descripcion = 'ROLE_CONSULTA'), 'APORTADOR', 1, FALSE, TRUE);

-- Movimientos de ejemplo para visualizar el Balance General inmediatamente
INSERT INTO finanzas_asoc.movimientos (fecha, tipo, miembro_id, categoria_id, descripcion, monto, referencia_comprobante, observaciones, asociacion_id) VALUES
(CURRENT_DATE - INTERVAL '15 days', 'INGRESO', 2, 1, 'Cuota mensual ordinaria - Tesorero', 2500.00, 'REC-001', 'Transferencia SPEI', 1),
(CURRENT_DATE - INTERVAL '12 days', 'INGRESO', 3, 1, 'Cuota mensual ordinaria - Socio Auditor', 2500.00, 'REC-002', 'Depósito bancario', 1),
(CURRENT_DATE - INTERVAL '10 days', 'INGRESO', 4, 2, 'Aportación extraordinaria fondo anual', 3000.00, 'REC-003', 'Transferencia directa', 1),
(CURRENT_DATE - INTERVAL '7 days', 'EGRESO', 2, 7, 'Pago de recibo de energía eléctrica y agua sede', 1450.50, 'FAC-A102', 'Comprobante fiscal adjunto', 1),
(CURRENT_DATE - INTERVAL '3 days', 'EGRESO', 2, 5, 'Compra de papelería y suministros administrativos', 820.00, 'FAC-B210', 'Factura proveedor local', 1);
