CREATE SCHEMA IF NOT EXISTS finanzas_asoc;

CREATE TABLE IF NOT EXISTS finanzas_asoc.roles (
    id SERIAL PRIMARY KEY,
    descripcion VARCHAR(50) NOT NULL UNIQUE,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    fecha_modificacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    estatus BOOLEAN DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS finanzas_asoc.asociaciones (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    codigo_acceso VARCHAR(50) NOT NULL UNIQUE,
    rfc VARCHAR(20),
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS finanzas_asoc.miembros (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    username VARCHAR(50) UNIQUE,
    password VARCHAR(150),
    role_id INTEGER NOT NULL,
    tipo_membresia VARCHAR(30) NOT NULL,
    asociacion_id BIGINT NOT NULL,
    is_administrador BOOLEAN DEFAULT FALSE,
    activo BOOLEAN DEFAULT TRUE,
    CONSTRAINT fk_miembro_rol FOREIGN KEY (role_id) REFERENCES finanzas_asoc.roles(id),
    CONSTRAINT fk_miembro_asociacion FOREIGN KEY (asociacion_id) REFERENCES finanzas_asoc.asociaciones(id)
);

CREATE TABLE IF NOT EXISTS finanzas_asoc.categorias (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL UNIQUE,
    tipo_aplicable VARCHAR(20) NOT NULL DEFAULT 'AMBOS'
);

CREATE TABLE IF NOT EXISTS finanzas_asoc.movimientos (
    id BIGSERIAL PRIMARY KEY,
    fecha DATE NOT NULL,
    tipo VARCHAR(20) NOT NULL, -- INGRESO o EGRESO
    miembro_id BIGINT NOT NULL,
    categoria_id BIGINT,
    descripcion VARCHAR(255) NOT NULL,
    monto NUMERIC(12, 2) NOT NULL,
    referencia_comprobante VARCHAR(100),
    observaciones TEXT,
    asociacion_id BIGINT NOT NULL,
    CONSTRAINT fk_mov_miembro FOREIGN KEY (miembro_id) REFERENCES finanzas_asoc.miembros(id),
    CONSTRAINT fk_mov_categoria FOREIGN KEY (categoria_id) REFERENCES finanzas_asoc.categorias(id),
    CONSTRAINT fk_mov_asociacion FOREIGN KEY (asociacion_id) REFERENCES finanzas_asoc.asociaciones(id)
);

CREATE INDEX idx_movimientos_fecha ON finanzas_asoc.movimientos(fecha DESC);
CREATE INDEX idx_movimientos_tipo ON finanzas_asoc.movimientos(tipo);
CREATE INDEX idx_movimientos_asociacion ON finanzas_asoc.movimientos(asociacion_id);
