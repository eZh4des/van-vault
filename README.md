# VanVault

[![Plataforma](https://img.shields.io/badge/Plataforma-Android%2010%2B%20(API%2029%2B)-3DDC84?logo=android&logoColor=white)](https://github.com/eZh4des/van-vault/releases)
[![Lenguaje](https://img.shields.io/badge/Lenguaje-Kotlin%202.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20%7C%20Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Distribución](https://img.shields.io/badge/Disponible%20en-GitHub%20Pages%20%7C%20GitHub%20Releases-181717?logo=github&logoColor=white)](https://ezh4des.github.io/van-vault/)
[![Licencia](https://img.shields.io/badge/Licencia-CC%20BY--NC--ND%204.0-lightgrey.svg)](https://creativecommons.org/licenses/by-nc-nd/4.0/deed.es)

**VanVault** es una aplicación móvil nativa para **Android** diseñada para digitalizar de principio a fin la operación de empresas y equipos técnicos dedicados a **sistemas de seguridad electrónica, mantenimiento técnico, cotizaciones personalizadas y venta de equipos en campo** (cámaras CCTV, cámaras inalámbricas EZVIZ, equipos DVR/XVR, discos duros de videovigilancia, sistemas de alarma, infraestructura de red TP-Link/Hikvision y luminarias LED).

La aplicación unifica en una sola plataforma los flujos de **Administrador / Super Administrador**, **Técnico de Campo** y **Cliente**, operando sobre una infraestructura **100 % gratuita ($0) en Firebase Spark** con reglas de seguridad del lado del servidor, facturación local tipo tirilla POS en PDF, escáner de códigos de barras y seguimiento geográfico en tiempo real.

---

## Tabla de contenidos

1. [Propósito de la aplicación](#propósito-de-la-aplicación)
2. [Disponibilidad y canales de distribución](#disponibilidad-y-canales-de-distribución)
3. [Cómo empezar a usar VanVault (Instalación de APK)](#cómo-empezar-a-usar-vanvault-instalación-de-apk)
4. [Lenguaje de desarrollo](#lenguaje-de-desarrollo)
5. [Tecnologías y librerías empleadas](#tecnologías-y-librerías-empleadas)
6. [Arquitectura de software](#arquitectura-de-software)
7. [Base de datos utilizada](#base-de-datos-utilizada)
8. [Estructura del repositorio](#estructura-del-repositorio)
9. [Compilación local (solo uso autorizado)](#compilación-local-solo-uso-autorizado)
10. [Licencia](#licencia)

---

## Propósito de la aplicación

**VanVault** nace para resolver la desconexión operativa entre el inventario físico/móvil de repuestos, la atención de solicitudes técnicas a domicilio, la elaboración de cotizaciones, el cierre comercial en sitio y la trazabilidad de ventas e inversión (ROI):

- **Operación diferenciada por roles (RBAC — 3 roles)**:
  - **Cliente**:
    - **Servicio de mantenimiento**: solicitud independiente con contexto del daño (hasta 300 caracteres), dirección y barrio/condominio, más detalle transparente sobre costos variables en sitio.
    - **Cotización multi-instalación con carrito**: configuración guiada de sistemas de cámaras (con/sin tubería, resoluciones, canales DVR con validación automática según cantidad de cámaras y discos Western Digital Purple `1TB–8TB`), cámaras inalámbricas **EZVIZ** (`Wi-Fi` o cableada), sistemas de alarma, infraestructura de red (**TP-Link** / **Hikvision**, tubería **PVC** o metálica **MT**, puntos de red) y lámparas LED, con aprobación o rechazo de la cotización enviada por el técnico.
    - **Venta de productos en tienda**: catálogo conectado al inventario real con selector de discos **Western Digital Purple**, cámaras con marca y resolución, equipos **DVR** con cláusula de garantía de 1 año y carrito con dirección de entrega.
    - Seguimiento en vivo del estado del servicio y del técnico asignado.
  - **Técnico de Campo**:
    - Cola de trabajos pendientes, cotizaciones por valorar (`PENDING_QUOTE`) y servicios activos.
    - Elaboración de **cotizaciones** y **facturas POS en PDF ($0)** combinando mano de obra, productos reales del inventario (descuento automático de stock en `/inventory`) y materiales externos temporales de ferretería/eléctricos (sin alterar el inventario), enviando la tirilla PDF al correo registrado del cliente y registrando la venta real en `/sales`.
    - Gestión de inventario con escáner de códigos de barras (CameraX + ML Kit), mapa interactivo y métricas personales de ventas y ROI.
  - **Administrador / Super Administrador**:
    - Gestión completa de usuarios (creación de técnicos y administradores mediante instancia secundaria de `FirebaseApp` sin cerrar la sesión activa, edición y desactivación lógica), analítica anual de inversión vs. retorno por técnico, control total de inventario y **transferencia bilateral verificada de Super Administrador** protegida en servidor.
- **Contacto confiable y sincronización offline**:
  - Validación estricta de celular colombiano (`+57`, 10 dígitos iniciando por `3`, formato `^3[0-9]{9}$`) en todos los roles para contacto directo por WhatsApp, incluyendo modal no bloqueante para usuarios existentes con **sincronización silenciosa en segundo plano** cuando el dispositivo recupera conexión.
- **Seguridad, accesibilidad y personalización**:
  - Verificación de correo en Firebase Auth, autenticación en dos pasos real (**2FA TOTP — RFC 6238**) con generador nativo de código QR compatible con Google Authenticator, cambio en caliente de tema (**Claro / Oscuro / Sistema**) e idioma (**Español / Inglés**) sin perder la pantalla activa, y cumplimiento de lineamientos **Material Design 3** y **WCAG 2.2 AA**.

---

## Disponibilidad y canales de distribución

El paquete instalable (`.apk`) de la versión estable de **VanVault** (`com.vanvault.android`) se distribuye de forma directa y gratuita ($0) mediante:

- **Página oficial de descarga (GitHub Pages)**: acceso rápido para que clientes y técnicos descarguen directamente el `.apk` de la última versión estable desde cualquier navegador móvil:  
  👉 [`https://ezh4des.github.io/van-vault/`](https://ezh4des.github.io/van-vault/)
- **GitHub Releases**: historial oficial de versiones estables y archivo `.apk` publicado directamente en este repositorio:  
  👉 [`https://github.com/eZh4des/van-vault/releases/latest`](https://github.com/eZh4des/van-vault/releases/latest)

> **Requisitos mínimos del dispositivo**: Android **10.0 (API 29)** o superior, conexión a internet para sincronización inicial/tiempo real, GPS para seguimiento en mapa y cámara (opcional) para escaneo de códigos de barras.

---

## Cómo empezar a usar VanVault (Instalación de APK)

### Opción 1: Descargar desde GitHub Pages (recomendado para usuarios finales)

1. Abre desde tu teléfono Android la página de descarga del proyecto:  
   [`https://ezh4des.github.io/van-vault/`](https://ezh4des.github.io/van-vault/)
2. Pulsa el botón de descarga para obtener directamente el archivo `.apk` de la **versión estable más reciente** alojada en **GitHub Releases**.
3. Al finalizar la descarga, toca el archivo `.apk` desde la barra de notificaciones o tu gestor de archivos.
4. Si Android lo solicita la primera vez, activa el permiso **«Instalar apps desconocidas»** para tu navegador.
5. Pulsa **Instalar** y luego **Abrir**.

### Opción 2: Descargar directamente desde GitHub Releases

1. Entra a la sección de lanzamientos estables del repositorio:  
   [`https://github.com/eZh4des/van-vault/releases/latest`](https://github.com/eZh4des/van-vault/releases/latest)
2. En la versión etiquetada como **Latest**, despliega **Assets** y descarga el archivo `.apk` de **VanVault** (por ejemplo, `vanvault-v1.0.apk`).
3. Abre el archivo descargado, autoriza **«Instalar apps desconocidas»** si es la primera vez y pulsa **Instalar**.
4. Cuando se publique una nueva versión estable, basta con descargar e instalar el nuevo `.apk` encima del anterior para actualizar conservando tus datos y preferencias locales.

### Primeros pasos dentro de la app

1. **Registro o inicio de sesión**:
   - **Clientes**: pulsa **Regístrate**, ingresa tu nombre completo, **celular de Colombia de 10 dígitos iniciando por `3`** (ej. `3004582910`), correo electrónico y contraseña segura. Verifica el enlace enviado a tu correo electrónico para iniciar sesión.
   - **Técnicos y Administradores**: inicia sesión con el correo registrado por el administrador tras definir tu contraseña desde el enlace recibido por correo.
2. **Permisos recomendados al usar la app**:
   - **Ubicación**: necesaria para el mapa interactivo y seguimiento de rutas técnicas.
   - **Notificaciones** (Android 13+): alertas sobre servicios, cotizaciones y llegada del técnico.
   - **Cámara**: utilizada únicamente al escanear códigos de barras en el módulo de inventario.

---

## Lenguaje de desarrollo

- **Lenguaje principal**: **Kotlin `2.2.10`** (100 % Kotlin tanto en código de producción como en la suite de pruebas unitarias, compilando con objetivo **JVM 11**).
- **Sistema de compilación**: **Gradle Kotlin DSL** con **Android Gradle Plugin (AGP) `9.4.1`** y catálogo centralizado de versiones en [`gradle/libs.versions.toml`](gradle/libs.versions.toml).
- **Compatibilidad Android SDK**: `minSdk = 29` (Android 10) · `compileSdk = 37` · `targetSdk = 37`.

---

## Tecnologías y librerías empleadas

| Categoría | Tecnología / Librería | Versión | Uso dentro de VanVault |
| :--- | :--- | :--- | :--- |
| **Lenguaje** | Kotlin (`kotlin-compose` + KSP) | `2.2.10` / `2.2.10-2.0.2` | Código de dominio, datos, UI y pruebas |
| **Interfaz gráfica** | Jetpack Compose BOM + Material 3 + Material Icons Extended | `2026.02.01` | UI declarativa Material 3, modo claro/oscuro y diseño adaptativo |
| **Navegación** | AndroidX Navigation Compose | `2.7.7` | `NavHost` en actividad única aislado de cambios de tema/idioma |
| **Inyección de dependencias** | Dagger Hilt + Hilt Navigation Compose | `2.59.2` / `1.2.0` | Grafo DI en tiempo de compilación entre Data, Domain y UI |
| **Backend y Autenticación** | Firebase BOM (`firebase-auth`, `firebase-database`, `firebase-analytics`) | `33.1.2` / RTDB `22.0.1` | Autenticación, sincronización en tiempo real y seguridad RBAC ($0 Spark) |
| **Concurrencia y Reactividad** | Kotlin Coroutines + `StateFlow` / `SharedFlow` + `coroutines-play-services` | `1.9.0` | Flujos reactivos, concurrencia estructurada y llamadas asíncronas a Firebase |
| **Persistencia local** | Jetpack DataStore Preferences | `1.1.1` | Preferencias de usuario (tema, idioma, notificaciones) y cola offline de teléfono |
| **Escaneo de códigos** | CameraX (`camera2`, `lifecycle`, `view`) + Google ML Kit Barcode Scanning | `1.6.2` / `17.3.0` | Lectura en tiempo real de códigos de barras / SKU en inventario |
| **Mapas y Ubicación** | Google Play Services Location + LeafletJS + OpenStreetMap + OSRM | `21.0.1` / `1.9.4` | GPS en vivo, visualización cartográfica y rutas sin API keys pagas |
| **Facturación PDF local** | Android `PdfDocument` + `FileProvider` (API nativa Android) | Nativa ($0) | Generación local de factura POS en PDF y envío por correo electrónico |
| **Seguridad 2FA** | Implementación nativa RFC 6238 (HMAC-SHA1 TOTP) + generador QR en `Canvas` | Nativa ($0) | Doble factor compatible con Google Authenticator sin servicios externos |
| **Permisos en Compose** | Accompanist Permissions | `0.37.3` | Solicitud declarativa de permisos de ubicación y cámara |
| **Serialización** | Gson | `2.10.1` | Lectura y serialización JSON de utilidades y catálogo semilla |
| **Pruebas** | JUnit 4, AndroidX JUnit, Espresso, Compose UI Test | `4.13.2` / `1.3.0` / `3.7.0` | Suite de **111 pruebas unitarias** en verde y pruebas instrumentadas |

---

## Arquitectura de software

**VanVault** implementa **Clean Architecture** combinada con el patrón **MVVM (Model–View–ViewModel)** y **Flujo Unidireccional de Datos (UDF — Unidirectional Data Flow)**:

```mermaid
flowchart TD
    UI["Capa de Presentación (Pantallas Jetpack Compose + Componentes Material 3)"]
    VM["Capa de ViewModels (Hilt ViewModels · StateFlow inmutable · Efectos one-shot)"]
    DOM["Capa de Dominio (Modelos Kotlin puros · Reglas de negocio · Contratos de Repositorio · Casos de Uso)"]
    DATA["Capa de Datos (Repositorios Firebase RTDB/Auth · DataStore · PendingPhoneSyncManager · LocationService)"]
    FB["Firebase Spark ($0) — Authentication + Realtime Database + database.rules.json"]

    UI -->|Eventos e intenciones de usuario| VM
    VM -->|UiState inmutable y efectos| UI
    VM --> DOM
    DATA -. Implementa interfaces .-> DOM
    DATA --> FB
```

### Principios arquitectónicos clave

1. **Separación estricta de capas**: las pantallas de Jetpack Compose nunca acceden directamente a Firebase ni a DataStore; toda lectura y escritura atraviesa ViewModels, casos de uso (`domain/usecase/`) e interfaces de repositorio (`domain/repository/`) enlazadas con **Hilt** (`di/`).
2. **Lógica de negocio pura y testeable**: reglas como el parser de especificaciones técnicas ([`CatalogSpecParser.kt`](app/src/main/java/com/vanvault/android/domain/model/CatalogSpecParser.kt)), la política de precios minoristas ([`StorePricingPolicy.kt`](app/src/main/java/com/vanvault/android/domain/model/StorePricingPolicy.kt)) y la validación celular colombiana ([`ColombianPhoneValidator.kt`](app/src/main/java/com/vanvault/android/domain/model/ColombianPhoneValidator.kt)) viven en Kotlin puro sin acoplamiento a Android.
3. **Flujo Unidireccional de Datos (UDF)**: cada vista observa un único estado inmutable (`StateFlow`) mediante `collectAsStateWithLifecycle()` y maneja acciones puntuales (navegación, snackbars, PDF) con `SharedFlow` de eventos one-shot.
4. **Resiliencia sin conexión (Offline-First parcial)**: detección de conectividad en tiempo real (`ConnectivityManager.NetworkCallback`) y sincronización silenciosa en segundo plano para actualizaciones pendientes (`PendingPhoneSyncManager`).
5. **Aislamiento de navegación**: `VanVaultNavHost` en [`MainActivity.kt`](app/src/main/java/com/vanvault/android/MainActivity.kt) permanece aislado de los cambios reactivos de tema e idioma para no reiniciar la pila de navegación al alternar modo claro/oscuro o Español/Inglés.

---

## Base de datos utilizada

La aplicación utiliza **Firebase Realtime Database (NoSQL JSON en tiempo real)** sobre el **Plan Spark ($0 — sin facturación ni Cloud Functions)**, complementada con **Firebase Authentication** y **Jetpack DataStore** en el dispositivo.

### Estructura principal en Firebase Realtime Database

| Nodo RTDB | Propósito | Control de acceso (`database.rules.json`) |
| :--- | :--- | :--- |
| `/users/{uid}` | Perfiles de usuario (`name`, `email`, `phone`, `role`, `twoFactorEnabled`, `location`, `isActive`, `deleted`) | Reglas granulares por campo; validación estricta de teléfono `^3[0-9]{9}$` y bloqueo de cuentas desactivadas |
| `/superAdmin/uid` | Identificador del Super Administrador vigente | Solo lectura autenticada; escritura únicamente tras confirmación bilateral en `/superAdminTransfer` |
| `/superAdminTransfer` | Flujo de traspaso seguro de permisos de Super Admin | Confirmación independiente `fromConfirmed` y `toConfirmed` |
| `/inventory/{productId}` | Catálogo real de productos, referencias, cantidades y costo base | Lectura para usuarios activos; escritura para Técnicos y Administradores |
| `/searchIndex/{token}/{id}` | Índice invertido de tokens para búsqueda rápida `O(log n)` | Actualizado atómicamente junto con `/inventory` mediante `updateChildren` |
| `/services/{serviceId}` | Órdenes de mantenimiento, cotizaciones (`PENDING_QUOTE` → `QUOTED` → `ACCEPTED`) y pedidos de tienda | Creación y respuesta de cotización por el cliente dueño; gestión y cierre por Técnicos/Administradores |
| `/sales/{saleId}` | Registro real de ventas y facturas POS cerradas (ingresos, costos reales e ítems) | Escritura para Técnicos/Administradores; lectura para reportes de **Ventas** y cálculo de **ROI** |

### Persistencia local en el dispositivo (Jetpack DataStore)

- **`settings`**: guarda modo de tema (`system` / `light` / `dark`), idioma (`es` / `en`) y preferencias granulares de notificaciones.
- **`pending_phone_sync`**: cola local dedicada para persistir números de celular ingresados sin conexión y subirlos silenciosamente a `/users/{uid}/phone` en cuanto el dispositivo recupera internet.

---

## Estructura del repositorio

```text
van-vault/
├── README.md                                # Documentación principal del proyecto (español)
├── database.rules.json                      # Reglas RBAC y validación del servidor en Firebase RTDB
├── firebase.json                            # Configuración de despliegue de Firebase RTDB
├── build.gradle.kts                         # Plugins raíz de Gradle
├── settings.gradle.kts                      # Módulos y repositorios del proyecto
├── gradle/
│   └── libs.versions.toml                   # Catálogo centralizado de versiones y librerías
└── app/
    ├── build.gradle.kts                     # Configuración del módulo app, SDK, Compose, Hilt y Firebase
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # Permisos (Internet, GPS, Cámara, Notificaciones) y FileProvider
        │   ├── res/xml/file_paths.xml       # Rutas autorizadas de FileProvider para envío de facturas PDF
        │   ├── assets/
        │   │   ├── map.html                 # Mapa interactivo LeafletJS + OpenStreetMap + OSRM
        │   │   └── stock.json               # Catálogo semilla de referencia de inventario
        │   └── java/com/vanvault/android/
        │       ├── VanVaultApp.kt           # Punto de entrada @HiltAndroidApp y canales de notificación
        │       ├── MainActivity.kt          # Actividad única, NavHost aislado y guard de teléfono/sesión
        │       ├── di/                      # Módulos Hilt (FirebaseModule, RepositoryModule)
        │       ├── domain/
        │       │   ├── model/               # Product, Money, CatalogSpecParser, StorePricingPolicy, ColombianPhoneValidator, ServiceOrder, SaleRecord, UserProfile, UserRole, UserSettings, KpiMetric, SoldItem
        │       │   ├── repository/          # ProductRepository, UserRepository, ServiceRepository, SalesRepository, SettingsRepository
        │       │   └── usecase/             # Casos de uso de Auth, Usuarios, Inventario, Ventas, ROI y Dashboard
        │       ├── data/
        │       │   ├── location/            # LocationService (GPS con FusedLocationProviderClient)
        │       │   ├── migration/           # InventoryOneTimeNormalizer (saneamiento único de inventario)
        │       │   ├── preferences/         # SettingsPreferences (Jetpack DataStore)
        │       │   ├── sync/                # PendingPhoneSyncManager (sincronización silenciosa offline)
        │       │   └── repository/          # ProductRepositoryImpl, UserRepositoryImpl, ServiceRepositoryImpl, SalesRepositoryImpl
        │       └── ui/
        │           ├── theme/               # Color, Dimens, Shape, Theme, Type (Material 3)
        │           ├── i18n/                # AppStrings (ES/EN reactivo vía CompositionLocal)
        │           ├── util/                # PosInvoicePdfGenerator, NetworkObserver, NotificationHelper, QrCodeGenerator, TotpHelper, A11y
        │           ├── components/          # MissingColombianPhoneDialog, BottomNavBar, ConfirmActionDialog, EmptyState, LoadingButton, M3TextField, OfflineBanner, etc.
        │           ├── viewmodel/           # ViewModels Hilt por módulo (Auth, ClientRequest, TechnicianOrderBilling, PhoneCompliance, Dashboard, Inventory, Sales, Map, MyAccount, UserManagement, Settings)
        │           └── screens/
        │               ├── client/          # ClientRequestScreen (Mantenimiento, Cotización y Venta de productos)
        │               ├── technician/      # TechnicianQuoteAndPosScreen (Cotizador y Facturación POS PDF)
        │               ├── admin/           # UserManagementScreen, CreateUserScreen, TransferSuperAdminScreen
        │               ├── map/             # MapScreen (seguimiento GPS y mapa Leaflet)
        │               └── ...              # Login, Register, Dashboard, Inventory, Scanner, Sales, Sold, Roi, Profile, MyAccount, Settings
        └── test/java/com/vanvault/android/  # Suite de 111 pruebas unitarias (JUnit 4)
```

---

## Compilación local (solo uso autorizado)

> Esta sección aplica únicamente para el titular de los derechos o personas con autorización expresa (por ejemplo, evaluación académica).

1. **Prerrequisitos**: JDK 11+ (recomendado JDK 17/21), Android SDK (`compileSdk 37`) y un proyecto gratuito **Firebase Spark** con **Authentication (Correo/Contraseña)** y **Realtime Database** activos.
2. Coloca tu archivo de configuración `app/google-services.json` (ignorado por Git) y publica las reglas de [`database.rules.json`](database.rules.json) en **Firebase Console → Realtime Database → Reglas**.
3. Define la ruta de tu Android SDK en `local.properties` (`sdk.dir=...`).
4. Ejecuta desde la raíz del repositorio:

```bash
# Ejecutar todas las pruebas unitarias
./gradlew testDebugUnitTest

# Compilar el APK de depuración
./gradlew assembleDebug

# Instalar o actualizar en un dispositivo Android conectado vía ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Licencia

Este proyecto y todo su contenido —incluyendo código fuente, diseño de interfaz, arquitectura, recursos gráficos, documentación y compilaciones APK— están protegidos bajo la licencia:

### **Creative Commons Reconocimiento–NoComercial–SinObraDerivada 4.0 Internacional (CC BY-NC-ND 4.0)**

[![Licencia Creative Commons](https://i.creativecommons.org/l/by-nc-nd/4.0/88x31.png)](https://creativecommons.org/licenses/by-nc-nd/4.0/deed.es)

Consulta el texto legal completo en español en: [`https://creativecommons.org/licenses/by-nc-nd/4.0/deed.es`](https://creativecommons.org/licenses/by-nc-nd/4.0/deed.es)

#### Condiciones obligatorias

- **Reconocimiento (BY)**: debes otorgar el crédito correspondiente al autor original, proporcionar un enlace a esta licencia y no sugerir que el autor respalda tu uso.
- **NoComercial (NC)**: **no está permitido** utilizar el código fuente, la aplicación ni ninguno de sus componentes con fines comerciales, lucro directo o indirecto, comercialización, ni para obtener **financiamiento, patrocinios, inversiones o monetización** sin autorización previa y expresa por escrito del titular de los derechos.
- **SinObraDerivada (ND)**: **no está permitido** remezclar, transformar, adaptar, modificar el código fuente ni distribuir versiones derivadas o compilaciones modificadas de la aplicación sin autorización previa y expresa por escrito del autor.

> **Aviso sobre el código fuente**: la publicación de este repositorio tiene fines de consulta, distribución controlada del binario oficial y evaluación autorizada. **No concede licencia de software libre ni autoriza la copia, modificación, reutilización en otros proyectos ni explotación comercial o financiera del código** sin permiso escrito del propietario del repositorio.
