-- ============================================================================
-- GameStore POS - Migración inicial (SQLite 3)
-- ============================================================================

CREATE TABLE IF NOT EXISTS juegos_catalogo (
    id_juego INTEGER PRIMARY KEY AUTOINCREMENT,
    titulo TEXT NOT NULL,
    plataforma TEXT NOT NULL,
    precio_base_mercado REAL NOT NULL DEFAULT 0.0
);

CREATE INDEX IF NOT EXISTS idx_juegos_catalogo_titulo_plat
    ON juegos_catalogo (titulo, plataforma);

CREATE TABLE IF NOT EXISTS inventario_ejemplares (
    id_inventario INTEGER PRIMARY KEY AUTOINCREMENT,
    id_juego INTEGER NOT NULL,
    es_nuevo INTEGER NOT NULL CHECK (es_nuevo IN (0, 1)),
    condicion_usado TEXT NOT NULL,
    costo_adquisicion REAL NOT NULL CHECK (costo_adquisicion > 0),
    precio_reventa REAL NOT NULL CHECK (precio_reventa > 0),
    estado TEXT NOT NULL DEFAULT 'DISPONIBLE' CHECK (estado IN ('DISPONIBLE', 'VENDIDO')),
    fecha_ingreso DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_venta DATETIME,
    FOREIGN KEY (id_juego) REFERENCES juegos_catalogo(id_juego) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_inventario_estado
    ON inventario_ejemplares (estado);

CREATE INDEX IF NOT EXISTS idx_inventario_juego
    ON inventario_ejemplares (id_juego);

CREATE TABLE IF NOT EXISTS configuracion_negocio (
    id_config INTEGER PRIMARY KEY,
    porcentaje_comision REAL NOT NULL DEFAULT 35.0,
    factor_buen_estado REAL NOT NULL DEFAULT 1.0,
    factor_aceptable REAL NOT NULL DEFAULT 0.8
);

INSERT OR IGNORE INTO configuracion_negocio (
    id_config,
    porcentaje_comision,
    factor_buen_estado,
    factor_aceptable
) VALUES (1, 35.0, 1.0, 0.8);
