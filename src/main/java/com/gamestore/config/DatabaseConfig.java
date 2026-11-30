package com.gamestore.config;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Configuración centralizada de SQLite 3 y migraciones Flyway.
 * Crea automáticamente la base en %APPDATA%\GameStorePOS\database\videojuegos.db
 * y habilita WAL y Foreign Keys en cada conexión.
 */
public final class DatabaseConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseConfig.class);
    private static final String APP_FOLDER = "GameStorePOS";
    private static final String DB_SUBFOLDER = "database";
    private static final String BACKUPS_SUBFOLDER = "backups_temp";
    private static final String DB_FILENAME = "videojuegos.db";

    private static volatile Path customAppBaseDir;
    private static volatile boolean initialized = false;

    private DatabaseConfig() {
    }

    /**
     * Permite sobrescribir el directorio base (útil para pruebas unitarias aisladas).
     */
    public static synchronized void setCustomAppBaseDirForTesting(Path baseDir) {
        customAppBaseDir = baseDir;
        initialized = false;
    }

    /**
     * Resuelve el directorio raíz de datos de la aplicación dentro de %APPDATA%\GameStorePOS.
     */
    public static Path getAppDataDirectory() {
        if (customAppBaseDir != null) {
            return customAppBaseDir;
        }
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Paths.get(appData, APP_FOLDER);
        }
        String userHome = System.getProperty("user.home", ".");
        return Paths.get(userHome, "AppData", "Roaming", APP_FOLDER);
    }

    public static Path getDatabaseDirectory() {
        return getAppDataDirectory().resolve(DB_SUBFOLDER);
    }

    public static Path getDatabaseFilePath() {
        return getDatabaseDirectory().resolve(DB_FILENAME);
    }

    public static Path getBackupsTempDirectory() {
        return getAppDataDirectory().resolve(BACKUPS_SUBFOLDER);
    }

    public static String getJdbcUrl() {
        return "jdbc:sqlite:" + getDatabaseFilePath().toAbsolutePath();
    }

    /**
     * Inicializa carpetas necesarias y ejecuta las migraciones automáticas de Flyway.
     */
    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        try {
            Files.createDirectories(getDatabaseDirectory());
            Files.createDirectories(getBackupsTempDirectory());
        } catch (IOException e) {
            throw new IllegalStateException("No se pudieron crear los directorios de datos en " + getAppDataDirectory(), e);
        }

        String jdbcUrl = getJdbcUrl();
        LOGGER.info("Inicializando base de datos SQLite en: {}", getDatabaseFilePath());

        Flyway flyway = Flyway.configure()
                .dataSource(jdbcUrl, null, null)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();

        flyway.migrate();

        // Verifica y deja habilitado WAL desde el arranque
        try (Connection conn = getConnection()) {
            LOGGER.info("Conexión SQLite verificada con WAL y Foreign Keys activos.");
        } catch (SQLException e) {
            throw new IllegalStateException("Error al verificar la conexión inicial SQLite", e);
        }

        initialized = true;
    }

    /**
     * Abre una nueva conexión SQLite aplicando los PRAGMA obligatorios en cada sesión.
     */
    public static Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(getJdbcUrl());
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA busy_timeout=5000;");
            stmt.execute("PRAGMA journal_mode=WAL;");
            stmt.execute("PRAGMA foreign_keys=ON;");
        } catch (SQLException ex) {
            try {
                connection.close();
            } catch (SQLException suppressed) {
                ex.addSuppressed(suppressed);
            }
            throw ex;
        }
        return connection;
    }
}
