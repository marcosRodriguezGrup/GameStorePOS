package com.gamestore.dao;

import com.gamestore.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Operaciones sobre la tabla juegos_catalogo.
 */
public class JuegoCatalogoDao {

    /**
     * Lista títulos únicos ordenados alfabéticamente para autocompletado en el modal.
     */
    public List<String> listarTitulosDistintos() throws SQLException {
        String sql = "SELECT DISTINCT titulo FROM juegos_catalogo ORDER BY titulo COLLATE NOCASE ASC";
        List<String> titulos = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                titulos.add(rs.getString("titulo"));
            }
        }
        return titulos;
    }

    /**
     * Busca un juego por título y plataforma dentro de una transacción activa;
     * si no existe, lo inserta en juegos_catalogo y retorna el id_juego generado.
     */
    public int resolverOInsertar(Connection conn, String titulo, String plataforma, double precioBaseMercado)
            throws SQLException {
        String selectSql = "SELECT id_juego FROM juegos_catalogo "
                + "WHERE LOWER(TRIM(titulo)) = LOWER(?) AND LOWER(TRIM(plataforma)) = LOWER(?) LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
            ps.setString(1, titulo.trim());
            ps.setString(2, plataforma.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id_juego");
                }
            }
        }

        String insertSql = "INSERT INTO juegos_catalogo (titulo, plataforma, precio_base_mercado) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, titulo.trim());
            ps.setString(2, plataforma.trim());
            ps.setDouble(3, precioBaseMercado);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("No se pudo obtener el id_juego generado al insertar en juegos_catalogo.");
    }
}
