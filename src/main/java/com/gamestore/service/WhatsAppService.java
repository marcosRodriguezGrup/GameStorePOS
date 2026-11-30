package com.gamestore.service;

import com.gamestore.model.CondicionEjemplar;
import com.gamestore.model.InventarioEjemplar;

import java.awt.Desktop;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.net.URI;

/**
 * Servicio para generar mensajes de difusión por WhatsApp, copiarlos al portapapeles
 * y abrir WhatsApp Web en el navegador predeterminado.
 */
public class WhatsAppService {

    public static final String WHATSAPP_WEB_URL = "https://web.whatsapp.com/";

    /**
     * Genera una plantilla formateada con emojis lista para difundir un nuevo ingreso.
     */
    public String generarPlantillaIngreso(InventarioEjemplar ejemplar) {
        CondicionEjemplar condicion = ejemplar.getCondicionEnum();
        String estadoTexto = switch (condicion) {
            case NUEVO -> "✨ Nuevo Sellado";
            case BUEN_ESTADO -> "⭐ Usado - Calidad A (Excelente estado)";
            case ACEPTABLE -> "👍 Usado - Calidad B (Aceptable / 100% funcional)";
        };

        String precioFormateado = PrecioService.formatearArs(ejemplar.getPrecioReventa());

        return String.join("\n",
                "🎮 *¡NUEVO INGRESO EN GAMESTORE!* 🔥",
                "",
                "🕹️ *Título:* " + ejemplar.getTitulo(),
                "🎯 *Consola:* " + ejemplar.getPlataforma(),
                "📦 *Estado:* " + estadoTexto,
                "💰 *Precio:* " + precioFormateado,
                "🏷️ *Código:* " + ejemplar.getCodigoFormateado(),
                "",
                "📍 Retirá hoy por nuestro local en Santiago del Estero.",
                "💳 Aceptamos efectivo, transferencia y tarjetas.",
                "📩 ¡Escribinos para reservarlo antes de que vuele! 🚀"
        );
    }

    /**
     * Copia el texto al portapapeles del sistema usando AWT Toolkit.
     */
    public void copiarAlPortapapeles(String texto) {
        StringSelection selection = new StringSelection(texto != null ? texto : "");
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
    }

    /**
     * Abre https://web.whatsapp.com/ en el navegador predeterminado del usuario.
     */
    public void abrirWhatsAppWeb() throws IOException {
        URI uri = URI.create(WHATSAPP_WEB_URL);
        if (Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.BROWSE)) {
                desktop.browse(uri);
                return;
            }
        }
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            new ProcessBuilder("cmd", "/c", "start", "", WHATSAPP_WEB_URL).start();
            return;
        }
        throw new IOException("No se pudo abrir el navegador predeterminado en este sistema.");
    }
}
