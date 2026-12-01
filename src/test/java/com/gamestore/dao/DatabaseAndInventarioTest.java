package com.gamestore.dao;

import com.gamestore.config.DatabaseConfig;
import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.InventarioEjemplar;
import com.gamestore.service.BackupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseAndInventarioTest {

    @TempDir
    Path tempDir;

    @Test
    void inicializaFlywayPragmasCrudYBackupZip() throws Exception {
        DatabaseConfig.setCustomAppBaseDirForTesting(tempDir);
        DatabaseConfig.initialize();

        assertTrue(Files.exists(DatabaseConfig.getDatabaseFilePath()));

        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement()) {
            try (ResultSet rsWal = stmt.executeQuery("PRAGMA journal_mode;")) {
                assertTrue(rsWal.next());
                assertEquals("wal", rsWal.getString(1).toLowerCase());
            }
            try (ResultSet rsFk = stmt.executeQuery("PRAGMA foreign_keys;")) {
                assertTrue(rsFk.next());
                assertEquals(1, rsFk.getInt(1));
            }
        }

        InventarioDao dao = new InventarioDao();
        InventarioEjemplar nuevo = dao.registrarIngreso(
                "Elden Ring",
                "PS5",
                CondicionEjemplar.BUEN_ESTADO,
                30000.0,
                40500.0
        );
        assertTrue(nuevo.getIdInventario() > 0);

        List<InventarioEjemplar> disponibles = dao.listarDisponibles();
        assertEquals(1, disponibles.size());
        assertEquals("Elden Ring", disponibles.get(0).getTitulo());

        assertTrue(dao.marcarComoVendido(nuevo.getIdInventario()));
        assertEquals(0, dao.listarDisponibles().size());

        // Verifica que el registro no se eliminó de la BD y tiene estado VENDIDO + fecha_venta
        InventarioEjemplar vendido = dao.buscarPorId(nuevo.getIdInventario()).orElseThrow();
        assertEquals("VENDIDO", vendido.getEstado());
        assertNotNull(vendido.getFechaVenta());

        // Verifica creación de .zip de respaldo en backups_temp
        BackupService backupService = new BackupService();
        Path zipPath = backupService.ejecutarBackupSincrono();
        assertTrue(Files.exists(zipPath));
        assertTrue(zipPath.getParent().equals(DatabaseConfig.getBackupsTempDirectory()));
        try (ZipFile zipFile = new ZipFile(zipPath.toFile())) {
            assertNotNull(zipFile.getEntry("videojuegos.db"));
        }
    }
}
