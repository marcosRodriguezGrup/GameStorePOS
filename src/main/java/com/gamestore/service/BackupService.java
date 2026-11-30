package com.gamestore.service;

import com.gamestore.config.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Servicio de respaldo en segundo plano que comprime videojuegos.db a .zip
 * dentro de %APPDATA%\GameStorePOS\backups_temp\ y deja preparada la
 * integración con Google Drive API.
 */
public class BackupService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BackupService.class);
    private static final DateTimeFormatter TS_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final int MAX_BACKUPS_LOCALES = 10;

    private final GoogleDriveBackupUploader driveUploader;
    private ScheduledExecutorService scheduler;

    /**
     * Contrato preparado para conectar Google Drive API v3 (OAuth2 / Service Account).
     */
    public interface GoogleDriveBackupUploader {
        void subirBackup(Path zipFile) throws IOException;
    }

    /**
     * Implementación stub lista para reemplazar por el cliente oficial de Google Drive API.
     */
    public static class GoogleDriveUploaderStub implements GoogleDriveBackupUploader {
        @Override
        public void subirBackup(Path zipFile) {
            // Punto de extensión preparado para Google Drive API v3:
            // 1. Cargar credenciales OAuth2 (credentials.json / token guardado en APPDATA)
            // 2. Crear metadata File(name=zipFile.getFileName(), parents=[folderId])
            // 3. Ejecutar driveService.files().create(metadata, FileContent("application/zip", zipFile.toFile())).execute()
            LOGGER.info("Backup listo para sincronización con Google Drive API: {}", zipFile.toAbsolutePath());
        }
    }

    public BackupService() {
        this(new GoogleDriveUploaderStub());
    }

    public BackupService(GoogleDriveBackupUploader driveUploader) {
        this.driveUploader = driveUploader;
    }

    /**
     * Inicia un hilo demonio en segundo plano para respaldar periódicamente la base de datos.
     */
    public synchronized void iniciarRespaldoAutomatico(long intervaloMinutos, Consumer<Path> onBackupExitoso) {
        if (scheduler != null && !scheduler.isShutdown()) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "gamestore-backup-worker");
            thread.setDaemon(true);
            return thread;
        });

        scheduler.scheduleWithFixedDelay(() -> {
            try {
                Path zip = ejecutarBackupSincrono();
                if (onBackupExitoso != null) {
                    onBackupExitoso.accept(zip);
                }
            } catch (Exception e) {
                LOGGER.error("Error en respaldo automático de base de datos", e);
            }
        }, 0, Math.max(1, intervaloMinutos), TimeUnit.MINUTES);
    }

    /**
     * Dispara un respaldo inmediato en un hilo secundario sin bloquear la UI.
     */
    public void ejecutarBackupEnSegundoPlano(Consumer<Path> onBackupExitoso, Consumer<Throwable> onError) {
        Thread worker = new Thread(() -> {
            try {
                Path zip = ejecutarBackupSincrono();
                if (onBackupExitoso != null) {
                    onBackupExitoso.accept(zip);
                }
            } catch (Exception e) {
                LOGGER.error("Error ejecutando respaldo manual", e);
                if (onError != null) {
                    onError.accept(e);
                }
            }
        }, "gamestore-manual-backup");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * Crea una copia consistente de videojuegos.db y la comprime en backups_temp/.
     */
    public synchronized Path ejecutarBackupSincrono() throws IOException, SQLException {
        Path backupsDir = DatabaseConfig.getBackupsTempDirectory();
        Files.createDirectories(backupsDir);

        String timestamp = LocalDateTime.now().format(TS_FORMATTER);
        Path snapshotTemp = backupsDir.resolve("snapshot_" + timestamp + ".db");
        Path zipTarget = backupsDir.resolve("videojuegos_backup_" + timestamp + ".zip");

        try {
            // VACUUM INTO genera una instantánea consistente incluso con WAL activo
            String escapedSnapshotPath = snapshotTemp.toAbsolutePath().toString().replace("'", "''");
            try (Connection conn = DatabaseConfig.getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.execute("VACUUM INTO '" + escapedSnapshotPath + "';");
            }

            comprimirEnZip(snapshotTemp, zipTarget, "videojuegos.db");
            limpiarBackupsAntiguos(backupsDir);

            if (driveUploader != null) {
                driveUploader.subirBackup(zipTarget);
            }
            return zipTarget;
        } finally {
            Files.deleteIfExists(snapshotTemp);
        }
    }

    public synchronized void detener() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    private void comprimirEnZip(Path origen, Path destinoZip, String nombreEntrada) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(destinoZip));
             InputStream fis = Files.newInputStream(origen)) {
            ZipEntry entry = new ZipEntry(nombreEntrada);
            zos.putNextEntry(entry);
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                zos.write(buffer, 0, bytesRead);
            }
            zos.closeEntry();
        }
    }

    private void limpiarBackupsAntiguos(Path backupsDir) throws IOException {
        List<Path> zips;
        try (Stream<Path> stream = Files.list(backupsDir)) {
            zips = stream
                    .filter(p -> p.getFileName().toString().endsWith(".zip"))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList();
        }
        for (int i = MAX_BACKUPS_LOCALES; i < zips.size(); i++) {
            Files.deleteIfExists(zips.get(i));
        }
    }
}
