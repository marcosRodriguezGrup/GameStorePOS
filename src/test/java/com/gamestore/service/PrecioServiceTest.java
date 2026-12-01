package com.gamestore.service;

import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.ConfiguracionNegocio;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrecioServiceTest {

    private final PrecioService precioService = new PrecioService();
    private final ConfiguracionNegocio defaultConfig = new ConfiguracionNegocio(1, 35.0, 1.0, 0.8);

    @Test
    void calculaPrecioReventaParaBuenEstadoYNuevo() {
        double precioBuenEstado = precioService.calcularPrecioReventa(10000.0, CondicionEjemplar.BUEN_ESTADO, defaultConfig);
        double precioNuevo = precioService.calcularPrecioReventa(10000.0, CondicionEjemplar.NUEVO, defaultConfig);

        assertEquals(13500.0, precioBuenEstado, 0.001);
        assertEquals(13500.0, precioNuevo, 0.001);
    }

    @Test
    void calculaPrecioReventaParaAceptableConFactor080() {
        double precioAceptable = precioService.calcularPrecioReventa(10000.0, CondicionEjemplar.ACEPTABLE, defaultConfig);
        // (10000 * 0.80) * 1.35 = 10800.00
        assertEquals(10800.0, precioAceptable, 0.001);
    }

    @Test
    void sanitizaComillasYEspaciosEnTitulo() {
        String sanitizado = precioService.sanitizarTitulo("  \"The Last 'of' `Us`\"   Part II  ");
        assertEquals("The Last of Us Part II", sanitizado);
    }

    @Test
    void validaCostoEstrictamentePositivoYNumerico() {
        assertTrue(precioService.parseCostoValido("25000").isPresent());
        assertEquals(25000.50, precioService.parseCostoValido("25000,50").orElseThrow(), 0.001);

        assertFalse(precioService.parseCostoValido("0").isPresent());
        assertFalse(precioService.parseCostoValido("-1500").isPresent());
        assertFalse(precioService.parseCostoValido("abc").isPresent());
        assertFalse(precioService.parseCostoValido("").isPresent());
    }
}
