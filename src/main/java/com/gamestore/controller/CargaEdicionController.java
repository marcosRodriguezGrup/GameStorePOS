package com.gamestore.controller;

import com.gamestore.dao.InventarioDao;
import com.gamestore.dao.JuegoCatalogoDao;
import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.ConfiguracionNegocio;
import com.gamestore.model.Consolas;
import com.gamestore.model.InventarioEjemplar;
import com.gamestore.service.IAService;
import com.gamestore.service.PrecioService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Side;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/**
 * Controlador del modal de carga y edición de ejemplares en stock.
 * Integra consulta asíncrona a Gemini IA aplicando heurísticas de usabilidad de Nielsen.
 */
public class CargaEdicionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CargaEdicionController.class);
    private static final long DEBOUNCE_GUARDAR_MS = 1500L;
    private static final String TEXTO_BTN_CONSULTAR_IA = "✨ Consultar Tasación IA";
    private static final String TEXTO_BTN_CANCELAR_IA = "Cancelar consulta IA";

    // Instancia compartida por sesión para sostener el Rate Limiter OWASP API4 (5 req/min)
    private static final IAService IA_SERVICE = new IAService();

    @FXML
    private Label lblModalTitulo;
    @FXML
    private TextField txtTitulo;
    @FXML
    private Label lblErrorTitulo;
    @FXML
    private ComboBox<String> comboConsola;
    @FXML
    private Button btnConsultarIA;
    @FXML
    private ProgressIndicator spinnerIA;
    @FXML
    private Label lblEstadoIA;
    @FXML
    private VBox panelSugerenciaIA;
    @FXML
    private Label lblMetaIA;
    @FXML
    private Label lblPrecioMercadoIA;
    @FXML
    private Label lblDemandaIA;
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

    private final List<String> titulosCatalogo = new ArrayList<>();
    private final ContextMenu sugerenciasTituloMenu = new ContextMenu();
    private ConfiguracionNegocio configActual;

    private InventarioEjemplar ejemplarEnEdicion;
    private InventarioEjemplar ejemplarGuardado;
    private IAService.RespuestaIA respuestaIAActual;
    private Task<IAService.RespuestaIA> consultaIATask;

    private boolean guardadoExitoso = false;
    private boolean seleccionandoSugerenciaTitulo = false;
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
        limpiarSugerenciaIA();
        actualizarPreviewYValidacion();
    }

    public void inicializarParaEdicion(InventarioEjemplar ejemplar) {
        this.ejemplarEnEdicion = ejemplar;
        lblModalTitulo.setText("Editar Ejemplar " + ejemplar.getCodigoFormateado());
        btnGuardar.setText("Guardar Cambios");

        seleccionandoSugerenciaTitulo = true;
        txtTitulo.setText(ejemplar.getTitulo());
        txtTitulo.positionCaret(ejemplar.getTitulo() != null ? ejemplar.getTitulo().length() : 0);
        seleccionandoSugerenciaTitulo = false;
        sugerenciasTituloMenu.hide();

        comboConsola.setValue(ejemplar.getPlataforma());

        switch (ejemplar.getCondicionEnum()) {
            case NUEVO -> rbNuevoSellado.setSelected(true);
            case ACEPTABLE -> rbCalidadB.setSelected(true);
            case BUEN_ESTADO -> rbCalidadA.setSelected(true);
        }

        txtCostoCompra.setText(String.valueOf(ejemplar.getCostoAdquisicion()));
        costoTocado = true;
        tituloTocado = true;
        limpiarSugerenciaIA();
        actualizarPreviewYValidacion();
    }

    public boolean isGuardadoExitoso() {
        return guardadoExitoso;
    }

    public InventarioEjemplar getEjemplarGuardado() {
        return ejemplarGuardado;
    }

    /**
     * Retorna el copy generado por Gemini si el operador consultó a la IA exitosamente,
     * o null si se debe usar la plantilla estática de respaldo.
     */
    public String getCopyWhatsAppGenerado() {
        if (respuestaIAActual != null
                && respuestaIAActual.copyWhatsApp() != null
                && !respuestaIAActual.copyWhatsApp().isBlank()) {
            return respuestaIAActual.copyWhatsApp();
        }
        return null;
    }

    private void configurarAutocompletadoTitulo() {
        try {
            titulosCatalogo.clear();
            titulosCatalogo.addAll(juegoCatalogoDao.listarTitulosDistintos());
        } catch (SQLException e) {
            LOGGER.warn("No se pudieron cargar títulos del catálogo para autocompletar.", e);
        }

        sugerenciasTituloMenu.setAutoHide(true);
        sugerenciasTituloMenu.setHideOnEscape(true);
        // Mantiene el foco en txtTitulo para que la barra espaciadora y la escritura nunca se interrumpan
        sugerenciasTituloMenu.setOnShown(e -> Platform.runLater(() -> txtTitulo.requestFocus()));
        sugerenciasTituloMenu.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.SPACE) {
                event.consume();
                txtTitulo.requestFocus();
                txtTitulo.replaceSelection(" ");
            }
        });

        txtTitulo.textProperty().addListener((obs, oldText, newText) -> {
            tituloTocado = true;
            if (!seleccionandoSugerenciaTitulo) {
                mostrarSugerenciasTitulo(newText);
                limpiarSugerenciaIA();
            }
            actualizarPreviewYValidacion();
        });

        txtTitulo.focusedProperty().addListener((obs, oldFocused, isFocused) -> {
            if (!isFocused) {
                sugerenciasTituloMenu.hide();
            }
        });
    }

    private void mostrarSugerenciasTitulo(String textoActual) {
        String filtro = textoActual == null ? "" : textoActual.trim().toLowerCase();
        if (filtro.isEmpty() || !txtTitulo.isFocused() || titulosCatalogo.isEmpty()) {
            sugerenciasTituloMenu.hide();
            return;
        }

        List<MenuItem> items = new ArrayList<>();
        for (String titulo : titulosCatalogo) {
            if (titulo.toLowerCase().contains(filtro) && !titulo.equalsIgnoreCase(textoActual.trim())) {
                MenuItem item = new MenuItem(titulo);
                item.setOnAction(e -> {
                    seleccionandoSugerenciaTitulo = true;
                    txtTitulo.setText(titulo);
                    txtTitulo.positionCaret(titulo.length());
                    seleccionandoSugerenciaTitulo = false;
                    sugerenciasTituloMenu.hide();
                    limpiarSugerenciaIA();
                    actualizarPreviewYValidacion();
                });
                items.add(item);
                if (items.size() >= 8) {
                    break;
                }
            }
        }

        if (items.isEmpty()) {
            sugerenciasTituloMenu.hide();
        } else {
            sugerenciasTituloMenu.getItems().setAll(items);
            if (!sugerenciasTituloMenu.isShowing()) {
                sugerenciasTituloMenu.show(txtTitulo, Side.BOTTOM, 0, 2);
            }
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

        comboConsola.valueProperty().addListener((obs, oldVal, newVal) -> {
            limpiarSugerenciaIA();
            actualizarPreviewYValidacion();
        });
    }

    private void actualizarPreviewYValidacion() {
        String tituloLimpio = precioService.sanitizarTitulo(txtTitulo.getText());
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

        boolean consultaActiva = consultaIATask != null && consultaIATask.isRunning();
        if (!consultaActiva) {
            btnConsultarIA.setDisable(!tituloValido || !consolaValida);
        }
    }

    @FXML
    private void handleConsultarIA() {
        // Heurística #3 de Nielsen: permitir cancelar la consulta en curso
        if (consultaIATask != null && consultaIATask.isRunning()) {
            consultaIATask.cancel(true);
            finalizarEstadoCargaIA();
            mostrarEstadoIA("Consulta IA cancelada. Podés usar el cálculo estándar del 35%.", false);
            return;
        }

        String titulo = precioService.sanitizarTitulo(txtTitulo.getText());
        String plataforma = comboConsola.getValue();
        CondicionEjemplar condicion = obtenerCondicionSeleccionada();

        if (titulo.isEmpty() || plataforma == null || plataforma.isBlank()) {
            mostrarEstadoIA("Ingresá un título y elegí la consola antes de consultar a la IA.", true);
            return;
        }

        iniciarEstadoCargaIA();

        Task<IAService.RespuestaIA> task = new Task<>() {
            @Override
            protected IAService.RespuestaIA call() {
                return IA_SERVICE.consultarTasacionYCopyIA(titulo, plataforma, condicion.getEtiquetaUi());
            }
        };

        task.setOnSucceeded(event -> {
            if (task.isCancelled()) {
                return;
            }
            IAService.RespuestaIA respuesta = task.getValue();
            respuestaIAActual = respuesta;
            finalizarEstadoCargaIA();
            mostrarPanelSugerenciaIA(respuesta);
            mostrarEstadoIA(
                    String.format("✓ Sugerencia IA lista (%d ms • %d tokens)", respuesta.latenciaMs(), respuesta.tokensTotales()),
                    false
            );
        });

        task.setOnFailed(event -> {
            if (task.isCancelled()) {
                return;
            }
            Throwable error = task.getException();
            LOGGER.warn("Consulta IA fallida o bloqueada por control OWASP: {}",
                    error != null ? error.getMessage() : "desconocido");
            respuestaIAActual = null;
            ocultarPanelSugerenciaIA();
            finalizarEstadoCargaIA();
            mostrarEstadoIA(traducirMensajeErrorIA(error), true);
        });

        task.setOnCancelled(event -> {
            finalizarEstadoCargaIA();
            mostrarEstadoIA("Consulta IA cancelada. Podés usar el cálculo estándar del 35%.", false);
        });

        consultaIATask = task;
        Thread worker = new Thread(task, "gamestore-gemini-ui-task");
        worker.setDaemon(true);
        worker.start();
    }

    private void iniciarEstadoCargaIA() {
        btnConsultarIA.setText(TEXTO_BTN_CANCELAR_IA);
        btnConsultarIA.getStyleClass().remove("btn-ai-accent");
        if (!btnConsultarIA.getStyleClass().contains("btn-ai-cancel")) {
            btnConsultarIA.getStyleClass().add("btn-ai-cancel");
        }
        btnConsultarIA.setDisable(false);

        spinnerIA.setVisible(true);
        spinnerIA.setManaged(true);
        mostrarEstadoIA("Consultando a Gemini AI...", false);
    }

    private void finalizarEstadoCargaIA() {
        consultaIATask = null;
        btnConsultarIA.setText(TEXTO_BTN_CONSULTAR_IA);
        btnConsultarIA.getStyleClass().remove("btn-ai-cancel");
        if (!btnConsultarIA.getStyleClass().contains("btn-ai-accent")) {
            btnConsultarIA.getStyleClass().add("btn-ai-accent");
        }
        spinnerIA.setVisible(false);
        spinnerIA.setManaged(false);
        actualizarPreviewYValidacion();
    }

    private void mostrarPanelSugerenciaIA(IAService.RespuestaIA respuesta) {
        lblPrecioMercadoIA.setText(PrecioService.formatearArs(respuesta.precioMercadoEstimadoArs()));
        lblDemandaIA.setText(respuesta.analisisDemanda().isBlank()
                ? "Demanda estable en el mercado local."
                : respuesta.analisisDemanda());
        lblMetaIA.setText(String.format("HTTP %d • %d ms", respuesta.httpStatus(), respuesta.latenciaMs()));
        panelSugerenciaIA.setVisible(true);
        panelSugerenciaIA.setManaged(true);
        ajustarTamanoVentana();
    }

    private void ocultarPanelSugerenciaIA() {
        boolean estabaVisible = panelSugerenciaIA.isVisible() || panelSugerenciaIA.isManaged();
        panelSugerenciaIA.setVisible(false);
        panelSugerenciaIA.setManaged(false);
        if (estabaVisible) {
            ajustarTamanoVentana();
        }
    }

    private void limpiarSugerenciaIA() {
        respuestaIAActual = null;
        ocultarPanelSugerenciaIA();
        if (lblEstadoIA != null) {
            boolean estabaVisible = lblEstadoIA.isVisible() || lblEstadoIA.isManaged();
            lblEstadoIA.setText("");
            lblEstadoIA.setVisible(false);
            lblEstadoIA.setManaged(false);
            if (estabaVisible) {
                ajustarTamanoVentana();
            }
        }
    }

    private void mostrarEstadoIA(String mensaje, boolean esAdvertencia) {
        lblEstadoIA.getStyleClass().removeAll("ai-status-info", "ai-status-warning");
        lblEstadoIA.getStyleClass().add(esAdvertencia ? "ai-status-warning" : "ai-status-info");
        lblEstadoIA.setText(mensaje);
        lblEstadoIA.setVisible(true);
        lblEstadoIA.setManaged(true);
        ajustarTamanoVentana();
    }

    /**
     * Heurística #9 de Nielsen: mensajes claros de recuperación sin interrumpir el flujo manual.
     */
    private String traducirMensajeErrorIA(Throwable error) {
        if (error == null || error.getMessage() == null) {
            return "⚠ Modo offline / sin respuesta de IA: usando cálculo estándar del 35%.";
        }
        String msg = error.getMessage();
        if (msg.contains("Límite de cuota")) {
            return "⚠ Límite alcanzado (máx. 5 consultas/min): usando cálculo estándar del 35%.";
        }
        if (msg.contains("GEMINI_API_KEY")) {
            return "⚠ Clave API no configurada en key.env / .env: usando cálculo estándar del 35%.";
        }
        return "⚠ Modo offline / error de conexión con Gemini: usando cálculo estándar del 35%.";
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

        String tituloSanitizado = precioService.sanitizarTitulo(txtTitulo.getText());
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

            cancelarConsultaActiva();
            guardadoExitoso = true;
            cerrarVentana();
        } catch (SQLException e) {
            LOGGER.error("Error al guardar ejemplar en SQLite", e);
            mostrarError("Error al guardar", "No se pudo guardar en la base de datos: " + e.getMessage());
        }
    }

    @FXML
    private void handleCancelar() {
        cancelarConsultaActiva();
        guardadoExitoso = false;
        cerrarVentana();
    }

    private void cancelarConsultaActiva() {
        if (consultaIATask != null && consultaIATask.isRunning()) {
            consultaIATask.cancel(true);
        }
    }

    private void cerrarVentana() {
        Platform.runLater(() -> {
            Stage stage = (Stage) btnGuardar.getScene().getWindow();
            stage.close();
        });
    }

    private void mostrarErrorCampo(Label label, String mensaje) {
        boolean cambioVisibilidad = !label.isVisible() || !label.isManaged();
        label.setText(mensaje);
        label.setVisible(true);
        label.setManaged(true);
        if (cambioVisibilidad) {
            ajustarTamanoVentana();
        }
    }

    private void ocultarErrorCampo(Label label) {
        boolean estabaVisible = label.isVisible() || label.isManaged();
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
        if (estabaVisible) {
            ajustarTamanoVentana();
        }
    }

    private void ajustarTamanoVentana() {
        Platform.runLater(() -> {
            if (btnGuardar != null && btnGuardar.getScene() != null && btnGuardar.getScene().getWindow() != null) {
                Window window = btnGuardar.getScene().getWindow();
                window.sizeToScene();
                double maxHeight = Screen.getPrimary().getVisualBounds().getHeight() * 0.90;
                if (window.getHeight() > maxHeight) {
                    window.setHeight(maxHeight);
                }
            }
        });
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
