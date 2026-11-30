package com.gamestore.service;

import com.gamestore.dao.ConfiguracionDao;
import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.ConfiguracionNegocio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.OptionalDouble;

/**
 * Servicio de cálculo de precios de reventa, formato monetario y validaciones de entrada.
 */
public class PrecioService {

    private final ConfiguracionDao configuracionDao;

    public PrecioService() {
        this(new ConfiguracionDao());
    }

    public PrecioService(ConfiguracionDao configuracionDao) {
        this.configuracionDao = configuracionDao;
    }

    public ConfiguracionNegocio obtenerConfiguracionActual() {
        return configuracionDao.obtenerConfiguracion();
    }

    /**
     * Calcula el precio de reventa usando la configuración persistida en la base de datos.
     */
    public double calcularPrecioReventa(double costoAdquisicion, CondicionEjemplar condicion) {
        return calcularPrecioReventa(costoAdquisicion, condicion, obtenerConfiguracionActual());
    }

    /**
     * Calcula el precio de reventa según la fórmula:
     * PrecioReventa = (CostoAdquisicion * FactorCalidad) * (1 + (Comision / 100))
     */
    public double calcularPrecioReventa(
            double costoAdquisicion,
            CondicionEjemplar condicion,
            ConfiguracionNegocio config
    ) {
        if (costoAdquisicion <= 0 || Double.isNaN(costoAdquisicion) || Double.isInfinite(costoAdquisicion)) {
            return 0.0;
        }
        ConfiguracionNegocio efectiva = (config != null) ? config : new ConfiguracionNegocio();
        double factorCalidad = obtenerFactorCalidad(condicion, efectiva);
        double comision = efectiva.getPorcentajeComision();

        double bruto = (costoAdquisicion * factorCalidad) * (1.0 + (comision / 100.0));
        return BigDecimal.valueOf(bruto)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public double obtenerFactorCalidad(CondicionEjemplar condicion, ConfiguracionNegocio config) {
        if (condicion == null) {
            return 1.0;
        }
        return switch (condicion) {
            case NUEVO -> 1.00;
            case BUEN_ESTADO -> config.getFactorBuenEstado() > 0 ? config.getFactorBuenEstado() : 1.00;
            case ACEPTABLE -> config.getFactorAceptable() > 0 ? config.getFactorAceptable() : 0.80;
        };
    }

    /**
     * Sanitiza comillas simples, dobles y backticks del título y normaliza espacios.
     */
    public String sanitizarTitulo(String rawTitulo) {
        if (rawTitulo == null) {
            return "";
        }
        return rawTitulo
                .replace("'", "")
                .replace("\"", "")
                .replace("`", "")
                .replace("´", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * Valida que el texto ingresado represente un monto numérico estrictamente mayor a cero.
     * Acepta punto decimal (o coma si no hay punto) sin separadores ambiguos.
     */
    public OptionalDouble parseCostoValido(String rawTexto) {
        if (rawTexto == null) {
            return OptionalDouble.empty();
        }
        String limpio = rawTexto.trim().replace(",", ".");
        if (!limpio.matches("^\\d+(\\.\\d{1,2})?$")) {
            return OptionalDouble.empty();
        }
        try {
            double valor = Double.parseDouble(limpio);
            if (valor > 0 && Double.isFinite(valor)) {
                return OptionalDouble.of(valor);
            }
        } catch (NumberFormatException ignored) {
        }
        return OptionalDouble.empty();
    }

    /**
     * Formatea montos en pesos argentinos (ej: $ 40.500,00).
     */
    public static String formatearArs(double monto) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("es", "AR"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("$ #,##0.00", symbols);
        return df.format(monto);
    }
}
