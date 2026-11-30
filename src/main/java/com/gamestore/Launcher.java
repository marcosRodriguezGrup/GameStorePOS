package com.gamestore;

/**
 * Punto de entrada sin herencia de javafx.application.Application
 * para evitar errores de módulos de JavaFX al ejecutar desde Maven o NetBeans.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        MainApp.main(args);
    }
}
