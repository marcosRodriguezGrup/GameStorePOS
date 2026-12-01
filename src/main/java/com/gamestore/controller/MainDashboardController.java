package com.gamestore.controller;

import com.gamestore.dao.InventarioDao;
import com.gamestore.model.Consolas;
import com.gamestore.model.InventarioEjemplar;
import com.gamestore.service.BackupService;
import com.gamestore.service.PrecioService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Controlador principal del Dashboard de stock disponible.
 */
public class MainDashboardController {

    private static final Logger LOGGER = LoggerFactory.getLogger(MainDashboardController.class);
    private static final long DEBOUNCE_VENDER_MS = 1500L;
    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML
    private TextField txtBuscarTitulo;
    @FXML
    private ComboBox<String> comboFiltroConsola;
    @FXML
    private TableView<InventarioEjemplar> tablaInventario;
    @FXML
    private TableColumn<InventarioEjemplar, String> colCodigo;
    @FXML
    private TableColumn<InventarioEjemplar, String> colTitulo;
    @FXML
    private TableColumn<InventarioEjemplar, String> colConsola;
    @FXML
    private TableColumn<InventarioEjemplar, String> colCondicion;
    @FXML
    private TableColumn<InventarioEjemplar, String> colCosto;
    @FXML
    private TableColumn<InventarioEjemplar, String> colPrecioVenta;
    @FXML
    private TableColumn<InventarioEjemplar, Void> colAcciones;
    @FXML
    private Label lblTotalDisponibles;
    @FXML
    private Label lblCapitalInvertido;
    @FXML
    private Label lblValorReventa;
    @FXML
    private Label lblEstado;
    @FXML
    private Label lblBackupEstado;
    @FXML
    private Button btnBackupManual;

    private final InventarioDao inventarioDao = new InventarioDao();
    private final ObservableList<InventarioEjemplar> masterData = FXCollections.observableArrayList();
    private FilteredList<InventarioEjemplar> filteredData;
    private BackupService backupService;
    private long ultimoClickVenderMs = 0L;

    @FXML
    public void initialize() {
        configurarFiltros();
        configurarTabla();
        cargarInventarioDisponible();
    }

    public void setBackupService(BackupService backupService) {
        this.backupService = backupService;
    }

    public void notificarBackupCompletado(Path zipPath) {
        if (lblBackupEstado != null && zipPath != null) {
            lblBackupEstado.setText("Último backup: " + zipPath.getFileName() + " (" + LocalTime.now().format(HORA_FMT) + ")");
        }
    }

    private void configurarFiltros() {
        comboFiltroConsola.setItems(FXCollections.observableArrayList(Consolas.FILTROS_DASHBOARD));
        comboFiltroConsola.getSelectionModel().select(Consolas.TODAS);

        filteredData = new FilteredList<>(masterData, item -> true);

        txtBuscarTitulo.textProperty().addListener((obs, oldVal, newVal) -> aplicarFiltros());
        comboFiltroConsola.valueProperty().addListener((obs, oldVal, newVal) -> aplicarFiltros());
    }

    private void aplicarFiltros() {
        String textoBusqueda = txtBuscarTitulo.getText() == null ? "" : txtBuscarTitulo.getText().trim().toLowerCase();
        String consolaSeleccionada = comboFiltroConsola.getValue();

        filteredData.setPredicate(item -> {
            boolean coincideTitulo = textoBusqueda.isEmpty()
                    || (item.getTitulo() != null && item.getTitulo().toLowerCase().contains(textoBusqueda));

            boolean coincideConsola = consolaSeleccionada == null
                    || Consolas.TODAS.equals(consolaSeleccionada)
                    || consolaSeleccionada.equalsIgnoreCase(item.getPlataforma());

            return coincideTitulo && coincideConsola;
        });

        actualizarKpis();
    }

    private void configurarTabla() {
        tablaInventario.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        colCodigo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCodigoFormateado()));
        colTitulo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getTitulo()));
        colConsola.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getPlataforma()));
        colCondicion.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCondicionEtiqueta()));
        colCosto.setCellValueFactory(data ->
                new SimpleStringProperty(PrecioService.formatearArs(data.getValue().getCostoAdquisicion())));
        colPrecioVenta.setCellValueFactory(data ->
                new SimpleStringProperty(PrecioService.formatearArs(data.getValue().getPrecioReventa())));

        colAcciones.setCellFactory(param -> new TableCell<>() {
            private final Button btnVender = new Button("VENDER");
            private final Button btnEditar = new Button("Editar");
            private final HBox contenedor = new HBox(8.0, btnVender, btnEditar);

            {
                btnVender.getStyleClass().add("btn-vender");
                btnEditar.getStyleClass().add("btn-editar");
                contenedor.setAlignment(Pos.CENTER);

                btnVender.setOnAction(event -> {
                    InventarioEjemplar item = getTableView().getItems().get(getIndex());
                    procesarVentaConDebounce(item, btnVender);
                });

                btnEditar.setOnAction(event -> {
                    InventarioEjemplar item = getTableView().getItems().get(getIndex());
                    abrirModalEdicion(item);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                } else {
                    setGraphic(contenedor);
                }
            }
        });

        SortedList<InventarioEjemplar> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(tablaInventario.comparatorProperty());
        tablaInventario.setItems(sortedData);
    }

    private void cargarInventarioDisponible() {
        try {
            List<InventarioEjemplar> disponibles = inventarioDao.listarDisponibles();
            masterData.setAll(disponibles);
            aplicarFiltros();
            lblEstado.setText("Inventario actualizado • " + masterData.size() + " ejemplares DISPONIBLES");
        } catch (SQLException e) {
            LOGGER.error("Error al listar inventario disponible", e);
            mostrarError("Error de base de datos", "No se pudo cargar el inventario disponible: " + e.getMessage());
        }
    }

    private void actualizarKpis() {
        int total = filteredData.size();
        double capital = filteredData.stream().mapToDouble(InventarioEjemplar::getCostoAdquisicion).sum();
        double potencial = filteredData.stream().mapToDouble(InventarioEjemplar::getPrecioReventa).sum();

        lblTotalDisponibles.setText(String.valueOf(total));
        lblCapitalInvertido.setText(PrecioService.formatearArs(capital));
        lblValorReventa.setText(PrecioService.formatearArs(potencial));
    }

    @FXML
    private void handleNuevaCompra() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    Objects.requireNonNull(getClass().getResource("/fxml/CargaEdicionModal.fxml"))
            );
            Parent root = loader.load();
            CargaEdicionController controller = loader.getController();
            controller.inicializarParaNuevo();

            Stage modalStage = crearModalStage("Nueva Compra / Ingreso", root);
            modalStage.showAndWait();

            if (controller.isGuardadoExitoso() && controller.getEjemplarGuardado() != null) {
                cargarInventarioDisponible();
                lblEstado.setText("Nuevo ingreso guardado: " + controller.getEjemplarGuardado().getTitulo());
                abrirModalDifusionWhatsApp(controller.getEjemplarGuardado(), controller.getCopyWhatsAppGenerado());
            }
        } catch (IOException e) {
            LOGGER.error("Error al abrir modal de nueva compra", e);
            mostrarError("Error de interfaz", "No se pudo abrir el formulario de ingreso.");
        }
    }

    private void abrirModalEdicion(InventarioEjemplar ejemplar) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    Objects.requireNonNull(getClass().getResource("/fxml/CargaEdicionModal.fxml"))
            );
            Parent root = loader.load();
            CargaEdicionController controller = loader.getController();
            controller.inicializarParaEdicion(ejemplar);

            Stage modalStage = crearModalStage("Editar Ejemplar " + ejemplar.getCodigoFormateado(), root);
            modalStage.showAndWait();

            if (controller.isGuardadoExitoso()) {
                cargarInventarioDisponible();
                lblEstado.setText("Ejemplar " + ejemplar.getCodigoFormateado() + " actualizado.");
            }
        } catch (IOException e) {
            LOGGER.error("Error al abrir modal de edición", e);
            mostrarError("Error de interfaz", "No se pudo abrir el formulario de edición.");
        }
    }

    private void abrirModalDifusionWhatsApp(InventarioEjemplar ejemplar, String copyIA) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    Objects.requireNonNull(getClass().getResource("/fxml/DifusionWhatsAppModal.fxml"))
            );
            Parent root = loader.load();
            DifusionWhatsAppController controller = loader.getController();
            controller.cargarEjemplar(ejemplar, copyIA);

            Stage modalStage = crearModalStage("Difusión por WhatsApp", root);
            modalStage.showAndWait();
        } catch (IOException e) {
            LOGGER.error("Error al abrir modal de difusión WhatsApp", e);
            mostrarError("Error de interfaz", "No se pudo abrir el modal de difusión por WhatsApp.");
        }
    }

    private void procesarVentaConDebounce(InventarioEjemplar item, Button btnVender) {
        long ahora = System.currentTimeMillis();
        if (ahora - ultimoClickVenderMs < DEBOUNCE_VENDER_MS) {
            return;
        }
        ultimoClickVenderMs = ahora;

        btnVender.setDisable(true);
        PauseTransition cooldown = new PauseTransition(Duration.millis(DEBOUNCE_VENDER_MS));
        cooldown.setOnFinished(e -> btnVender.setDisable(false));
        cooldown.play();

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.initOwner(tablaInventario.getScene().getWindow());
        confirm.setTitle("Confirmar Venta");
        confirm.setHeaderText("¿Confirmar la venta de " + item.getTitulo() + "?");
        confirm.setContentText(
                "Código: " + item.getCodigoFormateado() + "\n"
                        + "Consola: " + item.getPlataforma() + "\n"
                        + "Condición: " + item.getCondicionEtiqueta() + "\n"
                        + "Precio de venta: " + PrecioService.formatearArs(item.getPrecioReventa()) + "\n\n"
                        + "El ejemplar pasará a estado VENDIDO conservando su historial en la base de datos."
        );

        Optional<ButtonType> decision = confirm.showAndWait();
        if (decision.isPresent() && decision.get() == ButtonType.OK) {
            try {
                boolean actualizado = inventarioDao.marcarComoVendido(item.getIdInventario());
                if (actualizado) {
                    cargarInventarioDisponible();
                    lblEstado.setText("Venta registrada: " + item.getTitulo() + " (" + item.getCodigoFormateado() + ")");
                } else {
                    cargarInventarioDisponible();
                    mostrarError("Operación no aplicada", "El ejemplar ya no figuraba como DISPONIBLE.");
                }
            } catch (SQLException e) {
                LOGGER.error("Error al marcar ejemplar como vendido", e);
                mostrarError("Error al vender", "No se pudo registrar la venta: " + e.getMessage());
            }
        }
    }

    @FXML
    private void handleLimpiarFiltros() {
        txtBuscarTitulo.clear();
        comboFiltroConsola.getSelectionModel().select(Consolas.TODAS);
    }

    @FXML
    private void handleBackupManual() {
        if (backupService == null) {
            return;
        }
        btnBackupManual.setDisable(true);
        lblBackupEstado.setText("Generando backup .zip...");
        backupService.ejecutarBackupEnSegundoPlano(
                zipPath -> Platform.runLater(() -> {
                    notificarBackupCompletado(zipPath);
                    btnBackupManual.setDisable(false);
                }),
                error -> Platform.runLater(() -> {
                    lblBackupEstado.setText("Error al generar backup");
                    btnBackupManual.setDisable(false);
                    mostrarError("Backup", "No se pudo generar el archivo .zip: " + error.getMessage());
                })
        );
    }

    private Stage crearModalStage(String titulo, Parent root) {
        Stage modalStage = new Stage();
        modalStage.initOwner(tablaInventario.getScene().getWindow());
        modalStage.initModality(Modality.WINDOW_MODAL);
        modalStage.setResizable(false);
        modalStage.setTitle(titulo);

        Scene scene = new Scene(root);
        scene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/style.css")).toExternalForm()
        );
        modalStage.setScene(scene);
        return modalStage;
    }

    private void mostrarError(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        if (tablaInventario != null && tablaInventario.getScene() != null) {
            alert.initOwner(tablaInventario.getScene().getWindow());
        }
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
