package com.gamestore.model;

/**
 * Condición física del ejemplar en inventario y su mapeo al esquema SQLite.
 */
public enum CondicionEjemplar {
    BUEN_ESTADO("BUEN_ESTADO", "Usado - Calidad A", false),
    ACEPTABLE("ACEPTABLE", "Usado - Calidad B", false),
    NUEVO("NUEVO", "Nuevo Sellado", true);

    private final String codigoDb;
    private final String etiquetaUi;
    private final boolean esNuevo;

    CondicionEjemplar(String codigoDb, String etiquetaUi, boolean esNuevo) {
        this.codigoDb = codigoDb;
        this.etiquetaUi = etiquetaUi;
        this.esNuevo = esNuevo;
    }

    public String getCodigoDb() {
        return codigoDb;
    }

    public String getEtiquetaUi() {
        return etiquetaUi;
    }

    public boolean isEsNuevo() {
        return esNuevo;
    }

    public int getEsNuevoInt() {
        return esNuevo ? 1 : 0;
    }

    /**
     * Reconstruye el enum a partir de las columnas persistidas en inventario_ejemplares.
     */
    public static CondicionEjemplar fromDatabase(int esNuevo, String condicionUsado) {
        if (esNuevo == 1 || "NUEVO".equalsIgnoreCase(condicionUsado)) {
            return NUEVO;
        }
        if ("ACEPTABLE".equalsIgnoreCase(condicionUsado)) {
            return ACEPTABLE;
        }
        return BUEN_ESTADO;
    }
}
