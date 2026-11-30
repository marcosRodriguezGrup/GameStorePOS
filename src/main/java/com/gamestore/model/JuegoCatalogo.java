package com.gamestore.model;

/**
 * Representa un título dentro de la tabla juegos_catalogo.
 */
public class JuegoCatalogo {

    private int idJuego;
    private String titulo;
    private String plataforma;
    private double precioBaseMercado;

    public JuegoCatalogo() {
    }

    public JuegoCatalogo(int idJuego, String titulo, String plataforma, double precioBaseMercado) {
        this.idJuego = idJuego;
        this.titulo = titulo;
        this.plataforma = plataforma;
        this.precioBaseMercado = precioBaseMercado;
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

    public double getPrecioBaseMercado() {
        return precioBaseMercado;
    }

    public void setPrecioBaseMercado(double precioBaseMercado) {
        this.precioBaseMercado = precioBaseMercado;
    }
}
