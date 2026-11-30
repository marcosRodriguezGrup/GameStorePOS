package com.gamestore.controller;

import com.gamestore.dao.InventarioDao;
import com.gamestore.dao.JuegoCatalogoDao;
import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.ConfiguracionNegocio;
import com.gamestore.model.Consolas;
import com.gamestore.model.InventarioEjemplar;
import com.gamestore.service.PrecioService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Controlador del modal de carga y edición de ejemplares en stock.
 */
public class CargaEdicionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CargaEdicionController.class);
    private static final long DEBOUNCE_GUARDAR_MS = 1500L;

    @FXML
    private Label lblModalTitulo;
    @FXML
    private ComboBox<String> comboTitulo;
    @FXML
    private Label lblErrorTitulo;
    @FXML
    private ComboBox<String> comboConsola;
    @FXML
    private ToggleGroup grupoCondicion;
    @FXML
    private RadioButton rbCalidadA;
    @FXML
    private RadioButton rbCalidadB;
    @FXML
    private RadioButton rbNuevoSellado;
    @FXML
    private TextField txtCostoCompra;
    @FXML
    private Label lblErrorCosto;
    @FXML
    private Label lblPrecioReventaPreview;
    @FXML
    private Label lblFormulaDetalle;
    @FXML
    private Button btnGuardar;

    private final JuegoCatalogoDao juegoCatalogoDao = new JuegoCatalogoDao();
    private final InventarioDao inventarioDao = new InventarioDao();
    private final PrecioService precioService = new PrecioService();

    private final ObservableList<String> titulosCatalogo = FXCollections.observableArrayList();
    private FilteredList<String> titulosFiltrados;
    private ConfiguracionNegocio configActual;

    private InventarioEjemplar ejemplarEnEdicion;
    private InventarioEjemplar ejemplarGuardado;
    private boolean guardadoExitoso = false;
    private boolean actualizandoFiltroTitulo = false;
    private boolean costoTocado = false;
    private boolean tituloTocado = false;
    private boolean enDebounceGuardar = false;
    private long ultimoGuardarMs = 0L;

    @FXML
    public void initialize() {
        configActual = precioService.obtenerConfiguracionActual();

        comboConsola.setItems(FXCollections.observableArrayList(Consolas.PLATAFORMAS));
        comboConsola.getSelectionModel().selectFirst();

        configurarAutocompletadoTitulo();
        configurarListenersTiempoReal();
        actualizarPreviewYValidacion();
    }

    public void inicializarParaNuevo() {
        this.ejemplarEnEdicion = null;
        lblModalTitulo.setText("Nueva Compra / Ingreso");
        btnGuardar.setText("Guardar Ingreso");
        rbCalidadA.setSelected(true);
        actualizarPreviewYValidacion();
    }

    public void inicializarParaEdicion(InventarioEjemplar ejemplar) {
        this.ejemplarEnEdicion = ejemplar;
        lblModalTitulo.setText("Editar Ejemplar " + ejemplar.getCodigoFormateado());
        btnGuardar.setText("Guardar Cambios");

        actualizandoFiltroTitulo = true;
        comboTitulo.getEditor().setText(ejemplar.getTitulo());
        comboTitulo.setValue(ejemplar.getTitulo());
        actualizandoFiltroTitulo = false;

        comboConsola.setValue(ejemplar.getPlataforma());

        switch (ejemplar.getCondicionEnum()) {
            case NUEVO -> rbNuevoSellado.setSelected(true);
            case ACEPTABLE -> rbCalidadB.setSelected(true);
            case BUEN_ESTADO -> rbCalidadA.setSelected(true);
        }

        txtCostoCompra.setText(String.valueOf(ejemplar.getCostoAdquisicion()));
        costoTocado = true;
        tituloTocado = true;
        actualizarPreviewYValidacion();
    }

    public boolean isGuardadoExitoso() {
        return guardadoExitoso;
    }

    public InventarioEjemplar getEjemplarGuardado() {
        return ejemplarGuardado;
    }

    private void configurarAutocompletadoTitulo() {
        try {
            List<String> existentes = juegoCatalogoDao.listarTitulosDistintos();
            titulosCatalogo.setAll(existentes);
        } catch (SQLException e) {
            LOGGER.warn("No se pudieron cargar títulos del catálogo para autocompletar.", e);
        }

        titulosFiltrados = new FilteredList<>(titulosCatalogo, t -> true);
        comboTitulo.setItems(titulosFiltrados);

        comboTitulo.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            tituloTocado = true;
            if (!actualizandoFiltroTitulo) {
                filtrarSugerenciasTitulo(newText);
            }
            actualizarPreviewYValidacion();
        });

        comboTitulo.setOnAction(event -> {
            String seleccionado = comboTitulo.getSelectionModel().getSelectedItem();
            if (seleccionado != null && !Objects.equals(comboTitulo.getEditor().getText(), seleccionado)) {
                actualizandoFiltroTitulo = true;
                comboTitulo.getEditor().setText(seleccionado);
                comboTitulo.getEditor().positionCaret(seleccionado.length());
                actualizandoFiltroTitulo = false;
            }
            actualizarPreviewYValidacion();
        });
    }

    private void filtrarSugerenciasTitulo(String textoActual) {
        String texto = textoActual == null ? "" : textoActual;
        int caret = comboTitulo.getEditor().getCaretPosition();

        actualizandoFiltroTitulo = true;
        try {
            String filtro = texto.trim().toLowerCase();
            titulosFiltrados.setPredicate(item ->
                    filtro.isEmpty() || item.toLowerCase().contains(filtro)
            );

            if (!Objects.equals(comboTitulo.getEditor().getText(), texto)) {
                comboTitulo.getEditor().setText(texto);
                comboTitulo.getEditor().positionCaret(Math.min(caret, texto.length()));
            }

            if (comboTitulo.getEditor().isFocused() && !filtro.isEmpty() && !titulosFiltrados.isEmpty()) {
                if (!comboTitulo.isShowing()) {
                    comboTitulo.show();
                }
            } else if (titulosFiltrados.isEmpty() && comboTitulo.isShowing()) {
                comboTitulo.hide();
            }
        } finally {
            actualizandoFiltroTitulo = false;
        }
    }

    private void configurarListenersTiempoReal() {
        txtCostoCompra.textProperty().addListener((obs, oldVal, newVal) -> {
            costoTocado = true;
            actualizarPreviewYValidacion();
        });

        grupoCondicion.selectedToggleProperty().addListener((obs, oldToggle, newToggle) ->
                actualizarPreviewYValidacion()
        );

        comboConsola.valueProperty().addListener((obs, oldVal, newVal) ->
                actualizarPreviewYValidacion()
        );
    }

    private void actualizarPreviewYValidacion() {
        String tituloLimpio = precioService.sanitizarTitulo(comboTitulo.getEditor().getText());
        boolean tituloValido = !tituloLimpio.isEmpty();

        if (!tituloValido && tituloTocado) {
            mostrarErrorCampo(lblErrorTitulo, "Ingresá el título del videojuego.");
        } else {
            ocultarErrorCampo(lblErrorTitulo);
        }

        CondicionEjemplar condicion = obtenerCondicionSeleccionada();
        double factor = precioService.obtenerFactorCalidad(condicion, configActual);
        double comision = configActual.getPorcentajeComision();

        OptionalDouble costoOpt = precioService.parseCostoValido(txtCostoCompra.getText());
        boolean costoValido = costoOpt.isPresent();

        if (costoValido) {
            ocultarErrorCampo(lblErrorCosto);
            double precioReventa = precioService.calcularPrecioReventa(costoOpt.getAsDouble(), condicion, configActual);
            lblPrecioReventaPreview.setText(PrecioService.formatearArs(precioReventa));
        } else {
            lblPrecioReventaPreview.setText(PrecioService.formatearArs(0.0));
            if (costoTocado) {
                mostrarErrorCampo(lblErrorCosto, "Ingresá un costo numérico válido mayor a 0.");
            } else {
                ocultarErrorCampo(lblErrorCosto);
            }
        }

        lblFormulaDetalle.setText(String.format(
                "Factor calidad: %.2f  •  Comisión: %.1f%%  •  (Costo × %.2f) × (1 + %.1f%%)",
                factor, comision, factor, comision
        ));

        boolean consolaValida = comboConsola.getValue() != null && !comboConsola.getValue().isBlank();
        boolean formularioValido = tituloValido && consolaValida && costoValido;

        btnGuardar.setDisable(!formularioValido || enDebounceGuardar);
    }

    private CondicionEjemplar obtenerCondicionSeleccionada() {
        if (rbNuevoSellado.isSelected()) {
            return CondicionEjemplar.NUEVO;
        }
        if (rbCalidadB.isSelected()) {
            return CondicionEjemplar.ACEPTABLE;
        }
        return CondicionEjemplar.BUEN_ESTADO;
    }

    @FXML
    private void handleGuardar() {
        long ahora = System.currentTimeMillis();
        if (enDebounceGuardar || (ahora - ultimoGuardarMs < DEBOUNCE_GUARDAR_MS)) {
            return;
        }
        ultimoGuardarMs = ahora;
        enDebounceGuardar = true;
        btnGuardar.setDisable(true);

        PauseTransition debounceTimer = new PauseTransition(Duration.millis(DEBOUNCE_GUARDAR_MS));
        debounceTimer.setOnFinished(e -> {
            enDebounceGuardar = false;
            actualizarPreviewYValidacion();
        });
        debounceTimer.play();

        tituloTocado = true;
        costoTocado = true;

        String tituloSanitizado = precioService.sanitizarTitulo(comboTitulo.getEditor().getText());
        String plataforma = comboConsola.getValue();
        CondicionEjemplar condicion = obtenerCondicionSeleccionada();
        OptionalDouble costoOpt = precioService.parseCostoValido(txtCostoCompra.getText());

        if (tituloSanitizado.isEmpty() || plataforma == null || costoOpt.isEmpty()) {
            actualizarPreviewYValidacion();
            return;
        }

        double costo = costoOpt.getAsDouble();
        double precioReventa = precioService.calcularPrecioReventa(costo, condicion, configActual);

        try {
            if (ejemplarEnEdicion == null) {
                ejemplarGuardado = inventarioDao.registrarIngreso(
                        tituloSanitizado, plataforma, condicion, costo, precioReventa
                );
            } else {
                boolean actualizado = inventarioDao.actualizarEjemplar(
                        ejemplarEnEdicion.getIdInventario(),
                        tituloSanitizado,
                        plataforma,
                        condicion,
                        costo,
                        precioReventa
                );
                if (!actualizado) {
                    mostrarError("No se pudo actualizar", "El ejemplar ya no está en estado DISPONIBLE.");
                    return;
                }
                ejemplarGuardado = inventarioDao.buscarPorId(ejemplarEnEdicion.getIdInventario()).orElse(null);
            }

            guardadoExitoso = true;
            cerrarVentana();
        } catch (SQLException e) {
            LOGGER.error("Error al guardar ejemplar en SQLite", e);
            mostrarError("Error al guardar", "No se pudo guardar en la base de datos: " + e.getMessage());
        }
    }

    @FXML
    private void handleCancelar() {
        guardadoExitoso = false;
        cerrarVentana();
    }

    private void cerrarVentana() {
        Platform.runLater(() -> {
            Stage stage = (Stage) btnGuardar.getScene().getWindow();
            stage.close();
        });
    }

    private void mostrarErrorCampo(Label label, String mensaje) {
        label.setText(mensaje);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void ocultarErrorCampo(Label label) {
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
    }

    private void mostrarError(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(btnGuardar.getScene().getWindow());
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
