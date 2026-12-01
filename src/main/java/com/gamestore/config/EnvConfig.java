package com.gamestore.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;

/**
 * Carga segura de variables de entorno para GameStore POS.
 * Cumple OWASP API3 evitando exponer credenciales completas en logs o consola.
 */
public final class EnvConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(EnvConfig.class);
    private static final String GEMINI_KEY_NAME = "GEMINI_API_KEY";
    private static final Path KEY_ENV_PATH = Paths.get("key.env");
    private static final Path FALLBACK_DOT_ENV_PATH = Paths.get(".env");

    private EnvConfig() {
    }

    /**
     * Obtiene la clave GEMINI_API_KEY desde variables de entorno del sistema,
     * desde ./key.env en la raíz del proyecto o desde ./.env como respaldo.
     *
     * @return clave API limpia sin comillas
     * @throws IllegalStateException si no se encuentra configurada o está vacía
     */
    public static String getGeminiApiKey() {
        return getGeminiApiKey(KEY_ENV_PATH);
    }

    /**
     * Sobrecarga útil para pruebas o rutas explícitas de archivo .env / key.env.
     */
    public static String getGeminiApiKey(Path envFilePath) {
        String fromSystem = limpiarValor(System.getenv(GEMINI_KEY_NAME));
        if (fromSystem != null && !fromSystem.isEmpty()) {
            LOGGER.debug("GEMINI_API_KEY cargada desde variable de entorno del sistema ({})", enmascararClave(fromSystem));
            return fromSystem;
        }

        Optional<String> fromPrimaryFile = leerClaveDesdeArchivo(envFilePath, GEMINI_KEY_NAME);
        if (fromPrimaryFile.isPresent()) {
            String key = fromPrimaryFile.get();
            LOGGER.debug("GEMINI_API_KEY cargada desde {} ({})", envFilePath, enmascararClave(key));
            return key;
        }

        if (KEY_ENV_PATH.equals(envFilePath) && Files.isRegularFile(FALLBACK_DOT_ENV_PATH)) {
            Optional<String> fromFallback = leerClaveDesdeArchivo(FALLBACK_DOT_ENV_PATH, GEMINI_KEY_NAME);
            if (fromFallback.isPresent()) {
                String key = fromFallback.get();
                LOGGER.debug("GEMINI_API_KEY cargada desde {} ({})", FALLBACK_DOT_ENV_PATH, enmascararClave(key));
                return key;
            }
        }

        throw new IllegalStateException("GEMINI_API_KEY no configurada en key.env ni en .env");
    }

    /**
     * Enmascara una clave API para auditoría segura (ej: AIzaSy...****).
     */
    public static String enmascararClave(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return "****";
        }
        String trimmed = apiKey.trim();
        if (trimmed.length() <= 6) {
            return "****";
        }
        return trimmed.substring(0, 6) + "...****";
    }

    private static Optional<String> leerClaveDesdeArchivo(Path path, String targetKey) {
        if (path == null || !Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                if (rawLine == null) {
                    continue;
                }
                String line = rawLine.trim();
                // Eliminar BOM UTF-8 si existiera
                if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1).trim();
                }
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("export ")) {
                    line = line.substring("export ".length()).trim();
                }
                int eqIndex = line.indexOf('=');
                if (eqIndex <= 0) {
                    continue;
                }
                String key = line.substring(0, eqIndex).trim();
                if (!targetKey.equals(key)) {
                    continue;
                }
                String value = limpiarValor(line.substring(eqIndex + 1));
                if (value != null && !value.isEmpty()) {
                    return Optional.of(value);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("No se pudo leer el archivo de entorno {}: {}", path, e.getMessage());
        }
        return Optional.empty();
    }

    private static String limpiarValor(String rawValue) {
        if (rawValue == null) {
            return null;
        }
        String value = rawValue.trim();
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                value = value.substring(1, value.length() - 1).trim();
            }
        }
        // También quitar comillas sueltas residuales si quedaran en los extremos
        value = value.replaceAll("^[\"']+|[\"']+$", "").trim();
        return value;
    }
}
