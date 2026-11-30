package com.gamestore.dao;

import com.gamestore.config.DatabaseConfig;
import com.gamestore.model.ConfiguracionNegocio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Acceso a la tabla configuracion_negocio.
 */
public class ConfiguracionDao {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConfiguracionDao.class);

    public ConfiguracionNegocio obtenerConfiguracion() {
        String sql = "SELECT id_config, porcentaje_comision, factor_buen_estado, factor_aceptable "
                + "FROM configuracion_negocio WHERE id_config = 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return new ConfiguracionNegocio(
                        rs.getInt("id_config"),
                        rs.getDouble("porcentaje_comision"),
                        rs.getDouble("factor_buen_estado"),
                        rs.getDouble("factor_aceptable")
                );
            }
        } catch (SQLException e) {
            LOGGER.warn("No se pudo leer configuracion_negocio, usando valores por defecto.", e);
        }
        return new ConfiguracionNegocio();
    }
}
