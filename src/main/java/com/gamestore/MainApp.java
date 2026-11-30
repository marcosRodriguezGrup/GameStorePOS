package com.gamestore;

import com.gamestore.config.DatabaseConfig;
import com.gamestore.controller.MainDashboardController;
import com.gamestore.service.BackupService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Objects;

/**
 * Aplicación principal JavaFX de GameStore POS.
 */
public class MainApp extends Application {

    private static final Logger LOGGER = LoggerFactory.getLogger(MainApp.class);
    private BackupService backupService;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void init() {
        DatabaseConfig.initialize();
        backupService = new BackupService();
    }

    @Override
    public void start(Stage primaryStage) throws IOException {
        FXMLLoader loader = new FXMLLoader(
                Objects.requireNonNull(getClass().getResource("/fxml/Dashboard.fxml"), "No se encontró Dashboard.fxml")
        );
        Parent root = loader.load();

        MainDashboardController controller = loader.getController();
        controller.setBackupService(backupService);

        Scene scene = new Scene(root, 1200, 740);
        scene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/style.css"), "No se encontró style.css")
                        .toExternalForm()
        );

        primaryStage.setTitle("GameStore POS — Santiago del Estero (v1.0)");
        primaryStage.setMinWidth(1020);
        primaryStage.setMinHeight(640);
        primaryStage.setScene(scene);
        primaryStage.show();

        // Respaldo inicial en segundo plano y luego cada 30 minutos
        backupService.iniciarRespaldoAutomatico(30, zipPath ->
                Platform.runLater(() -> controller.notificarBackupCompletado(zipPath))
        );
        LOGGER.info("GameStore POS iniciado correctamente.");
    }

    @Override
    public void stop() {
        if (backupService != null) {
            backupService.detener();
        }
    }
}
