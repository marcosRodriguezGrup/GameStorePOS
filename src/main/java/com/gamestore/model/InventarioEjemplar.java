package com.gamestore.model;

/**
 * Modelo combinado de un ejemplar en stock junto con los datos de su catálogo.
 */
public class InventarioEjemplar {

    private int idInventario;
    private int idJuego;
    private String titulo;
    private String plataforma;
    private boolean esNuevo;
    private String condicionUsado;
    private double costoAdquisicion;
    private double precioReventa;
    private String estado;
    private String fechaIngreso;
    private String fechaVenta;

    public InventarioEjemplar() {
    }

    public int getIdInventario() {
        return idInventario;
    }

    public void setIdInventario(int idInventario) {
        this.idInventario = idInventario;
    }

    public int getIdJuego() {
        return idJuego;
    }

    public void setIdJuego(int idJuego) {
        this.idJuego = idJuego;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getPlataforma() {
        return plataforma;
    }

    public void setPlataforma(String plataforma) {
        this.plataforma = plataforma;
    }

    public boolean isEsNuevo() {
        return esNuevo;
    }

    public void setEsNuevo(boolean esNuevo) {
        this.esNuevo = esNuevo;
    }

    public String getCondicionUsado() {
        return condicionUsado;
    }

    public void setCondicionUsado(String condicionUsado) {
        this.condicionUsado = condicionUsado;
    }

    public double getCostoAdquisicion() {
        return costoAdquisicion;
    }

    public void setCostoAdquisicion(double costoAdquisicion) {
        this.costoAdquisicion = costoAdquisicion;
    }

    public double getPrecioReventa() {
        return precioReventa;
    }

    public void setPrecioReventa(double precioReventa) {
        this.precioReventa = precioReventa;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getFechaIngreso() {
        return fechaIngreso;
    }

    public void setFechaIngreso(String fechaIngreso) {
        this.fechaIngreso = fechaIngreso;
    }

    public String getFechaVenta() {
        return fechaVenta;
    }

    public void setFechaVenta(String fechaVenta) {
        this.fechaVenta = fechaVenta;
    }

    public CondicionEjemplar getCondicionEnum() {
        return CondicionEjemplar.fromDatabase(esNuevo ? 1 : 0, condicionUsado);
    }

    public String getCondicionEtiqueta() {
        return getCondicionEnum().getEtiquetaUi();
    }

    public String getCodigoFormateado() {
        return String.format("#%04d", idInventario);
    }
}
