package com.gamestore.model;

import java.util.List;

/**
 * Plataformas soportadas en GameStore POS.
 */
public final class Consolas {

    public static final String TODAS = "Todas";
    public static final List<String> PLATAFORMAS = List.of(
            "PS5",
            "PS4",
            "PS3",
            "Nintendo Switch",
            "Xbox Series X",
            "Xbox One"
    );

    public static final List<String> FILTROS_DASHBOARD = List.of(
            TODAS,
            "PS5",
            "PS4",
            "PS3",
            "Nintendo Switch",
            "Xbox Series X",
            "Xbox One"
    );

    private Consolas() {
    }
}
