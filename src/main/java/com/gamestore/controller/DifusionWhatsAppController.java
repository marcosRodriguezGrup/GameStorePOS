package com.gamestore.controller;

import com.gamestore.model.InventarioEjemplar;
import com.gamestore.service.WhatsAppService;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * Controlador del modal de difusión automática por WhatsApp tras guardar un nuevo ingreso.
 */
public class DifusionWhatsAppController {

    private static final Logger LOGGER = LoggerFactory.getLogger(DifusionWhatsAppController.class);

    @FXML
    private TextArea txtMensajeWhatsApp;
    @FXML
    private Label lblFeedbackCopia;
    @FXML
    private Button btnCerrar;

    private final WhatsAppService whatsAppService = new WhatsAppService();

    public void cargarEjemplar(InventarioEjemplar ejemplar) {
        cargarEjemplar(ejemplar, null);
    }

    public void cargarEjemplar(InventarioEjemplar ejemplar, String copyPersonalizadoIA) {
        String plantilla = (copyPersonalizadoIA != null && !copyPersonalizadoIA.isBlank())
                ? copyPersonalizadoIA
                : whatsAppService.generarPlantillaIngreso(ejemplar);
        txtMensajeWhatsApp.setText(plantilla);
        lblFeedbackCopia.setVisible(false);
        lblFeedbackCopia.setManaged(false);
    }

    @FXML
    private void handleCopiarTexto() {
        try {
            whatsAppService.copiarAlPortapapeles(txtMensajeWhatsApp.getText());
            lblFeedbackCopia.setText("¡Texto copiado al portapapeles!");
            lblFeedbackCopia.setVisible(true);
            lblFeedbackCopia.setManaged(true);
        } catch (Exception e) {
            LOGGER.error("Error al copiar texto al portapapeles", e);
            mostrarError("Portapapeles", "No se pudo copiar al portapapeles: " + e.getMessage());
        }
    }

    @FXML
    private void handleAbrirWhatsAppWeb() {
        try {
            whatsAppService.abrirWhatsAppWeb();
        } catch (IOException e) {
            LOGGER.error("Error al abrir WhatsApp Web", e);
            mostrarError("Navegador", "No se pudo abrir WhatsApp Web: " + e.getMessage());
        }
    }

    @FXML
    private void handleCerrar() {
        Stage stage = (Stage) btnCerrar.getScene().getWindow();
        stage.close();
    }

    private void mostrarError(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(btnCerrar.getScene().getWindow());
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
