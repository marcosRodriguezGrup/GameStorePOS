package com.gamestore.model;

/**
 * Configuración de reglas de cálculo almacenada en configuracion_negocio.
 */
public class ConfiguracionNegocio {

    public static final double DEFAULT_COMISION = 35.0;
    public static final double DEFAULT_FACTOR_BUEN_ESTADO = 1.0;
    public static final double DEFAULT_FACTOR_ACEPTABLE = 0.8;

    private int idConfig;
    private double porcentajeComision;
    private double factorBuenEstado;
    private double factorAceptable;

    public ConfiguracionNegocio() {
        this(1, DEFAULT_COMISION, DEFAULT_FACTOR_BUEN_ESTADO, DEFAULT_FACTOR_ACEPTABLE);
    }

    public ConfiguracionNegocio(int idConfig, double porcentajeComision, double factorBuenEstado, double factorAceptable) {
        this.idConfig = idConfig;
        this.porcentajeComision = porcentajeComision;
        this.factorBuenEstado = factorBuenEstado;
        this.factorAceptable = factorAceptable;
    }

    public int getIdConfig() {
        return idConfig;
    }

    public void setIdConfig(int idConfig) {
        this.idConfig = idConfig;
    }

    public double getPorcentajeComision() {
        return porcentajeComision;
    }

    public void setPorcentajeComision(double porcentajeComision) {
        this.porcentajeComision = porcentajeComision;
    }

    public double getFactorBuenEstado() {
        return factorBuenEstado;
    }

    public void setFactorBuenEstado(double factorBuenEstado) {
        this.factorBuenEstado = factorBuenEstado;
    }

    public double getFactorAceptable() {
        return factorAceptable;
    }

    public void setFactorAceptable(double factorAceptable) {
        this.factorAceptable = factorAceptable;
    }
}
