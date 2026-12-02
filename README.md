# 🎮 GameStore POS — Sistema de Gestión Local e Inferencia IA

> **Trabajo de Fin de Ciclo (Entrega 2 — Nivel 2: Desarrollo en Co-Work)**  
> **Universidad Tecnológica Nacional (UTN · FRBA · Centro de e-Learning)**

![Java](https://img.shields.io/badge/Java-17%2B%20LTS-orange?style=flat-square&logo=openjdk)
![JavaFX](https://img.shields.io/badge/JavaFX-21-007396?style=flat-square)
![SQLite & Flyway](https://img.shields.io/badge/SQLite%203-Flyway%20Core-003B57?style=flat-square&logo=sqlite)
![Gemini](https://img.shields.io/badge/Google%20Gemini-3.5%20Flash%20Lite-4285F4?style=flat-square&logo=google)
![OWASP](https://img.shields.io/badge/Security-OWASP%20Secured-2EA44F?style=flat-square)

---

## 📋 Descripción General y Propuesta de Valor

**GameStore POS** es una aplicación de escritorio diseñada a medida para la operación diaria de un local físico de compra y venta de videojuegos en **Santiago del Estero, Argentina**. Su objetivo es agilizar la toma de stock en mostrador, estandarizar los márgenes de reventa y potenciar la difusión comercial sin depender de conexión permanente a internet.

Capacidades principales de la solución:

- **Control de stock unitario con transacciones ACID:** Registro y trazabilidad por ejemplar físico (`DISPONIBLE` / `VENDIDO`) sobre **SQLite 3** en modo `WAL`, con alta automática de nuevos títulos en catálogo dentro de la misma transacción y migraciones versionadas mediante **Flyway**.
- **Cálculo dinámico de precios por condición física:** Determinación automática del precio de reventa según la condición del ejemplar (`Usado - Calidad A` con factor `1.00`, `Usado - Calidad B` con factor `0.80` y `Nuevo Sellado` con factor `1.00`) y el porcentaje de comisión configurable en base de datos (`35.0%` por defecto).
- **Asistente de tasación y marketing con IA:** Integración asíncrona con **Google Gemini** (`gemini-3.5-flash-lite` con respaldo automático a `gemini-3.8-flash`) para estimar el precio de mercado en ARS, analizar la rotación local y redactar un mensaje vendedor listo para grupos de WhatsApp.
- **Difusión rápida por WhatsApp Web:** Modal automático post-ingreso que prioriza el copy generado por Gemini (o una plantilla local como respaldo), permite copiarlo al portapapeles con un clic y abrir WhatsApp Web.
- **Resiliencia offline y respaldos automáticos:** Si no hay conectividad, falta la clave API o se alcanza el límite de cuota, el sistema opera normalmente con el cálculo estándar del `35%` y la plantilla local, mientras ejecuta backups comprimidos (`.zip`) de la base de datos en segundo plano.

---

## 🏗️ Arquitectura del Sistema

```mermaid
flowchart LR
    UI["JavaFX UI & Controllers\n(Dashboard, CargaEdicion, DifusionWhatsApp)"]

    subgraph Services["Capa de Servicios (com.gamestore.service)"]
        PS["PrecioService"]
        IAS["IAService\n(OWASP LLM01 / API4)"]
        WAS["WhatsAppService"]
        BKS["BackupService"]
    end

    subgraph DAOs["Capa de Acceso a Datos (com.gamestore.dao)"]
        IDAO["InventarioDao"]
        JDAO["JuegoCatalogoDao"]
        CDAO["ConfiguracionDao"]
    end

    DB[("SQLite 3 (WAL + FK)\n+ Flyway Migrations")]
    GEMINI(("Google Gemini API\nHTTPS / HttpClient Java 17"))
    LOG["Auditoría y Telemetría\nlogs/ia_telemetry.log"]

    UI --> PS
    UI --> IAS
    UI --> WAS
    UI --> BKS
    UI --> IDAO
    UI --> JDAO

    PS --> CDAO
    IDAO --> JDAO
    IDAO --> DB
    JDAO --> DB
    CDAO --> DB
    BKS --> DB

    IAS -->|"TLS + JSON Schema\ngemini-3.5-flash-lite -> gemini-3.8-flash"| GEMINI
    IAS -->|"HTTP status, latencia ms, tokens"| LOG
```

---

## 🛠️ Stack Tecnológico

| Capa | Tecnología | Detalle de Implementación |
| :--- | :--- | :--- |
| **Lenguaje / Runtime** | Java 17 LTS | Compilación con `release 17`, `record`, `switch` expressions y API `java.time`. |
| **Interfaz Gráfica** | JavaFX 21 + CSS | Vistas FXML (`Dashboard`, `CargaEdicionModal`, `DifusionWhatsAppModal`), `Task` asíncrono y hoja de estilos oscura. |
| **Persistencia** | SQLite 3 + Flyway Core | Base embebida en `%APPDATA%\GameStorePOS\database\videojuegos.db` con `PRAGMA journal_mode=WAL` y `PRAGMA foreign_keys=ON`. |
| **Motor IA** | Google Gemini API | `gemini-3.5-flash-lite` (con fallback a `gemini-3.8-flash`) vía `java.net.http.HttpClient` nativo y `responseMimeType: "application/json"`. |
| **Seguridad** | Controles OWASP | Carga segura desde `key.env` / `.env` (`EnvConfig`), sanitización anti-Prompt Injection, delimitadores XML y Rate Limiting. |
| **Testing** | JUnit 5 | Pruebas unitarias y de integración offline para cálculo de precios, persistencia SQLite/Flyway y controles de seguridad OWASP. |

---

## 🔐 Seguridad OWASP Implementada

- **OWASP LLM01 (Prompt Injection):** `IAService.sanitizarEntrada(String)` elimina caracteres de control, saltos de línea, bloques markdown, delimitadores `<` / `>` y patrones de evasión (`ignore previous instructions`, `system:`, `assistant:`, etc.), recorta la entrada a un máximo de 150 caracteres y encierra los atributos del juego dentro de etiquetas delimitadoras XML `<datos_juego>...</datos_juego>` tratadas como datos pasivos por `systemInstruction`.
- **OWASP API3 (Exposición de Secretos):** `EnvConfig` resuelve `GEMINI_API_KEY` desde `System.getenv("GEMINI_API_KEY")`, `./key.env` o `./.env`, enmascarando el secreto (`AIzaSy...****`) para no exponer la clave completa en consola ni en `logs/ia_telemetry.log`. El archivo `key.env` está excluido en `.gitignore`, proveyéndose `key.env.example` como plantilla.
- **OWASP API4 (Consumo Sin Límites / DoS):** Rate limiter en memoria con ventana deslizante que restringe el uso a un máximo de **5 consultas por minuto** por sesión y aplica timeouts HTTP estrictos de **10 segundos** por petición.
- **Privacidad de Datos:** El payload enviado a Gemini incluye únicamente metadatos públicos del videojuego (título, plataforma y condición física), sin filtrar costos internos de adquisición, márgenes ni datos de clientes.

---

## 🚀 Instalación y Ejecución Local

### Requisitos previos

- **JDK 17** o superior.
- **Apache Maven 3.8+** (o Maven integrado en Apache NetBeans).

### Paso 1: Clonar el repositorio

```bash
git clone https://github.com/marcosRodriguezGrup/GameStorePOS.git
cd GameStorePOS
```

### Paso 2: Configurar la API Key de Gemini

Copiá la plantilla `key.env.example` a `key.env` en la raíz del proyecto y completá tu clave de Google AI Studio:

```powershell
Copy-Item key.env.example key.env
```

Contenido esperado de `key.env`:

```env
GEMINI_API_KEY=tu_clave_real_de_gemini
```

*(También podés definir `GEMINI_API_KEY` como variable de entorno del sistema o usar `.env` como respaldo).*

### Paso 3: Ejecutar pruebas y levantar la aplicación

Ejecutar la suite completa de pruebas unitarias y de seguridad:

```bash
mvn test
```

Iniciar la aplicación de escritorio JavaFX:

```bash
mvn javafx:run
```

*(También podés ejecutar la clase puente `com.gamestore.Launcher` directamente desde NetBeans o mediante `mvn exec:java` para evitar errores de módulos de JavaFX).*

---

## 👨‍💻 Autor

**Marcos Miguel Rodríguez Grupe**  
Curso de Inteligencia Artificial para Programadores — Universidad Tecnológica Nacional (UTN)
