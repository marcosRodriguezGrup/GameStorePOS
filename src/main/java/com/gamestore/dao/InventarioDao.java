package com.gamestore.dao;

import com.gamestore.config.DatabaseConfig;
import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.InventarioEjemplar;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Operaciones transaccionales sobre inventario_ejemplares y su enlace con juegos_catalogo.
 */
public class InventarioDao {

    private static final String ESTADO_DISPONIBLE = "DISPONIBLE";
    private static final String ESTADO_VENDIDO = "VENDIDO";

    private final JuegoCatalogoDao juegoCatalogoDao;

    public InventarioDao() {
        this(new JuegoCatalogoDao());
    }

    public InventarioDao(JuegoCatalogoDao juegoCatalogoDao) {
        this.juegoCatalogoDao = juegoCatalogoDao;
    }

    /**
     * Retorna únicamente los ejemplares con estado 'DISPONIBLE'.
     */
    public List<InventarioEjemplar> listarDisponibles() throws SQLException {
        String sql = "SELECT i.id_inventario, i.id_juego, j.titulo, j.plataforma, "
                + "i.es_nuevo, i.condicion_usado, i.costo_adquisicion, i.precio_reventa, "
                + "i.estado, i.fecha_ingreso, i.fecha_venta "
                + "FROM inventario_ejemplares i "
                + "INNER JOIN juegos_catalogo j ON i.id_juego = j.id_juego "
                + "WHERE i.estado = ? "
                + "ORDER BY i.id_inventario DESC";

        List<InventarioEjemplar> resultado = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ESTADO_DISPONIBLE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapRow(rs));
                }
            }
        }
        return resultado;
    }

    public Optional<InventarioEjemplar> buscarPorId(int idInventario) throws SQLException {
        String sql = "SELECT i.id_inventario, i.id_juego, j.titulo, j.plataforma, "
                + "i.es_nuevo, i.condicion_usado, i.costo_adquisicion, i.precio_reventa, "
                + "i.estado, i.fecha_ingreso, i.fecha_venta "
                + "FROM inventario_ejemplares i "
                + "INNER JOIN juegos_catalogo j ON i.id_juego = j.id_juego "
                + "WHERE i.id_inventario = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idInventario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Registra un nuevo ingreso en inventario dentro de una transacción ACID.
     * Si el título/plataforma no existe en juegos_catalogo, lo crea en la misma transacción.
     */
    public InventarioEjemplar registrarIngreso(
            String titulo,
            String plataforma,
            CondicionEjemplar condicion,
            double costoAdquisicion,
            double precioReventa
    ) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int idJuego = juegoCatalogoDao.resolverOInsertar(conn, titulo, plataforma, precioReventa);

                String insertSql = "INSERT INTO inventario_ejemplares "
                        + "(id_juego, es_nuevo, condicion_usado, costo_adquisicion, precio_reventa, estado) "
                        + "VALUES (?, ?, ?, ?, ?, ?)";

                int idInventario;
                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, idJuego);
                    ps.setInt(2, condicion.getEsNuevoInt());
                    ps.setString(3, condicion.getCodigoDb());
                    ps.setDouble(4, costoAdquisicion);
                    ps.setDouble(5, precioReventa);
                    ps.setString(6, ESTADO_DISPONIBLE);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("No se pudo obtener id_inventario generado.");
                        }
                        idInventario = keys.getInt(1);
                    }
                }

                conn.commit();

                InventarioEjemplar creado = new InventarioEjemplar();
                creado.setIdInventario(idInventario);
                creado.setIdJuego(idJuego);
                creado.setTitulo(titulo);
                creado.setPlataforma(plataforma);
                creado.setEsNuevo(condicion.isEsNuevo());
                creado.setCondicionUsado(condicion.getCodigoDb());
                creado.setCostoAdquisicion(costoAdquisicion);
                creado.setPrecioReventa(precioReventa);
                creado.setEstado(ESTADO_DISPONIBLE);
                return creado;
            } catch (SQLException | RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } finally {
                resetAutoCommitQuietly(conn);
            }
        }
    }

    /**
     * Actualiza un ejemplar disponible dentro de una transacción ACID.
     */
    public boolean actualizarEjemplar(
            int idInventario,
            String titulo,
            String plataforma,
            CondicionEjemplar condicion,
            double costoAdquisicion,
            double precioReventa
    ) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int idJuego = juegoCatalogoDao.resolverOInsertar(conn, titulo, plataforma, precioReventa);

                String updateSql = "UPDATE inventario_ejemplares "
                        + "SET id_juego = ?, es_nuevo = ?, condicion_usado = ?, "
                        + "costo_adquisicion = ?, precio_reventa = ? "
                        + "WHERE id_inventario = ? AND estado = ?";

                int rows;
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, idJuego);
                    ps.setInt(2, condicion.getEsNuevoInt());
                    ps.setString(3, condicion.getCodigoDb());
                    ps.setDouble(4, costoAdquisicion);
                    ps.setDouble(5, precioReventa);
                    ps.setInt(6, idInventario);
                    ps.setString(7, ESTADO_DISPONIBLE);
                    rows = ps.executeUpdate();
                }

                conn.commit();
                return rows > 0;
            } catch (SQLException | RuntimeException ex) {
                rollbackQuietly(conn, ex);
                throw ex;
            } finally {
                resetAutoCommitQuietly(conn);
            }
        }
    }

    /**
     * Marca el ejemplar como 'VENDIDO' registrando fecha_venta sin eliminar la fila de la BD.
     */
    public boolean marcarComoVendido(int idInventario) throws SQLException {
        String sql = "UPDATE inventario_ejemplares "
                + "SET estado = ?, fecha_venta = CURRENT_TIMESTAMP "
                + "WHERE id_inventario = ? AND estado = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ESTADO_VENDIDO);
            ps.setInt(2, idInventario);
            ps.setString(3, ESTADO_DISPONIBLE);
            return ps.executeUpdate() > 0;
        }
    }

    private InventarioEjemplar mapRow(ResultSet rs) throws SQLException {
        InventarioEjemplar item = new InventarioEjemplar();
        item.setIdInventario(rs.getInt("id_inventario"));
        item.setIdJuego(rs.getInt("id_juego"));
        item.setTitulo(rs.getString("titulo"));
        item.setPlataforma(rs.getString("plataforma"));
        item.setEsNuevo(rs.getInt("es_nuevo") == 1);
        item.setCondicionUsado(rs.getString("condicion_usado"));
        item.setCostoAdquisicion(rs.getDouble("costo_adquisicion"));
        item.setPrecioReventa(rs.getDouble("precio_reventa"));
        item.setEstado(rs.getString("estado"));
        item.setFechaIngreso(rs.getString("fecha_ingreso"));
        item.setFechaVenta(rs.getString("fecha_venta"));
        return item;
    }

    private void rollbackQuietly(Connection conn, Exception original) {
        try {
            conn.rollback();
        } catch (SQLException suppressed) {
            original.addSuppressed(suppressed);
        }
    }

    private void resetAutoCommitQuietly(Connection conn) {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {
        }
    }
}
