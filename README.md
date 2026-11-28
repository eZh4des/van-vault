# VanVault

**VanVault** is a modern Android application built with **Kotlin** and **Jetpack Compose** for end-to-end **field service operations, mobile spare-parts inventory management, real-time GPS route tracking, and role-based business analytics**.

Designed for technical service teams (such as CCTV, security systems, and on-site maintenance crews), VanVault unifies three distinct operational roles—**Administrator / Super Admin**, **Field Technician**, and **Client**—on top of a **100% zero-cost ($0) Firebase Spark** architecture with server-enforced Realtime Database security rules.

---

## Purpose & Key Capabilities

VanVault solves the operational gap between warehouse/van inventory control, field job dispatching, and client service visibility:

- **Role-Based Access Control (RBAC — 3 Roles)**
  - **Administrator / Super Admin**: User directory CRUD (using a secondary `FirebaseApp` instance so admin sessions remain active), per-technician annual investment vs. return analytics, full inventory management, and a bilateral password-verified **Super Admin ownership transfer** workflow enforced by RTDB rules.
  - **Field Technician**: Pending and completed service order queues, job detail context modal (accept to launch route / cancel with confirmation), inventory management with ML Kit barcode scanning, and personal sales & ROI KPI dashboards.
  - **Client**: Expandable history of contracted/paid service orders and live technician tracking on an interactive map when a service is active.
- **Inventory & Barcode Scanning**
  - Real-time Firebase Realtime Database synchronization with atomic multi-path writes (`inventory/` + `searchIndex/`).
  - Native Material 3 `FilterChip` stock filters (Available, Low Stock, Out of Stock, All), CameraX + ML Kit barcode scanner, dedicated product deletion screen, inline validation, destructive confirmations, and Snackbar Undo recovery.
- **Interactive Map & Live GPS Tracking (Zero API Key Cost)**
  - Embedded **LeafletJS 1.9.4** + **OpenStreetMap** + **OSRM** road routing inside an isolated WebView (`assets/map.html`), paired with a high-contrast top destination address banner (copy address & launch external Maps) and 10-second live Fused Location GPS broadcasting.
- **Security, Account & Preferences**
  - Firebase Email/Password authentication with email verification, session revocation guard, and real **RFC 6238 TOTP Two-Factor Authentication (2FA)** with an on-device **QR code generator** compatible with Google Authenticator.
  - Persisted Light / Dark / System theme switching and live **Spanish ↔ English** switching without resetting navigation state, plus runtime Android 13+ notification permissions and granular notification category preferences.
- **Accessibility & Material Design 3 (WCAG 2.2 AA)**
  - Standardized 8 dp spacing tokens (`Dimens`), semantic M3 color roles with verified AA contrast ratios, 48 dp minimum touch targets, merged TalkBack semantics, color-independent status indicators (icon + text + color), shimmer loading skeletons, offline connectivity banners, and 200% font-scale reflow layouts.

---

## Tech Stack, Language & Libraries

| Category | Technology / Library | Version | Purpose |
| :--- | :--- | :--- | :--- |
| **Language** | Kotlin (JVM Target 11) | `2.2.10` | Primary application & test language |
| **Build System** | Android Gradle Plugin (Kotlin DSL) | `9.4.1` | Modular build & Version Catalog (`libs.versions.toml`) |
| **SDK Targets** | Android SDK | `minSdk 29` / `compileSdk 37` / `targetSdk 37` | Android 10+ compatibility |
| **UI Toolkit** | Jetpack Compose BOM + Material 3 | `2026.02.01` | Declarative UI, adaptive layouts, M3 components & icons |
| **Navigation** | Navigation Compose | `2.7.7` | Isolated single-activity `NavHost` with state restoration |
| **Dependency Injection** | Dagger Hilt + KSP + Hilt Navigation Compose | `2.59.2` / `2.2.10-2.0.2` / `1.2.0` | Compile-time DI graph across Data, Domain & UI |
| **Backend ($0 Spark)** | Firebase BOM (`Auth`, `Realtime Database`, `Analytics`) | `33.1.2` / `RTDB 22.0.1` | Authentication, live data sync, server-side RBAC rules |
| **Async & Reactivity** | Kotlin Coroutines + `StateFlow` + `coroutines-play-services` | `1.9.0` | Structured concurrency & reactive Firebase streams |
| **Local Persistence** | Jetpack DataStore Preferences | `1.1.1` | Theme, language, and notification preference storage |
| **Barcode Scanning** | CameraX (`camera2`, `lifecycle`, `view`) + ML Kit Barcode | `1.6.2` / `17.3.0` | Real-time SKU / barcode capture |
| **Location & Maps** | Google Play Services Location + LeafletJS + OSRM | `21.0.1` / `1.9.4` | Fused GPS updates & open-source turn-by-turn route display |
| **Permissions** | Accompanist Permissions | `0.37.3` | Compose runtime location & camera permission flows |
| **Serialization** | Gson | `2.10.1` | JSON parsing & asset data helpers |
| **Testing** | JUnit 4, AndroidX JUnit, Espresso, Compose UI Test | `4.13.2` / `1.3.0` / `3.7.0` | Unit tests (70+ passing) & instrumentation harness |

---

## Architecture

VanVault follows **Clean Architecture** combined with **MVVM** and **Unidirectional Data Flow (UDF)**:

```mermaid
flowchart TD
    UI["UI Layer (Jetpack Compose Screens + Material 3 Components)"]
    VM["Presentation Layer (Hilt ViewModels + Immutable StateFlow / One-Shot Effects)"]
    DOM["Domain Layer (Pure Kotlin Models, Repository Contracts & Use Cases)"]
    DATA["Data Layer (Firebase RTDB/Auth Repositories, DataStore, Fused LocationService)"]
    FB["Firebase Spark ($0) — Auth + Realtime Database + database.rules.json"]

    UI -->|User Intents / Events| VM
    VM -->|Immutable UiState| UI
    VM --> DOM
    DATA -. Implements .-> DOM
    DATA --> FB
```

### Architectural Principles
1. **Strict Layer Separation**: Compose screens never access Firebase directly; every read/write flows through ViewModels, Use Cases, and Repository interfaces bound via Hilt (`di/`).
2. **Unidirectional Data Flow**: Each screen consumes a single immutable `UiState` via `collectAsStateWithLifecycle()` and handles transient events (navigation, snackbars) through one-shot effects or cleared state flags.
3. **Zero-Cost Firebase Spark Security**: Privileged actions (admin user creation, soft deletion/blocking, bilateral Super Admin transfer, and inventory writes) are protected both in client repositories and on the server via [`database.rules.json`](database.rules.json)—requiring no Cloud Functions or Blaze billing plan.
4. **Navigation State Isolation**: `VanVaultNavHost` in [`MainActivity.kt`](app/src/main/java/com/vanvault/android/MainActivity.kt) is isolated from reactive theme and language state changes so switching Dark/Light mode or Spanish/English never recreates the `NavGraph` or loses the active screen.

---

## Directory Structure

```text
van-vault/
├── database.rules.json                      # Server-side Firebase RTDB RBAC & validation rules (Spark)
├── firebase.json                            # Firebase Realtime Database deployment config
├── build.gradle.kts                         # Root Gradle plugins configuration
├── settings.gradle.kts                      # Project modules & repositories
├── gradle/
│   └── libs.versions.toml                   # Centralized Gradle Version Catalog
└── app/
    ├── build.gradle.kts                     # App module SDK, Compose, Hilt & Firebase dependencies
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # Permissions (Internet, Location, Camera, Notifications)
        │   ├── assets/
        │   │   ├── map.html                 # LeafletJS 1.9.4 + OpenStreetMap + OSRM interactive map
        │   │   └── stock.json               # Seed inventory reference data
        │   └── java/com/vanvault/android/
        │       ├── VanVaultApp.kt           # @HiltAndroidApp entry point & notification channel setup
        │       ├── MainActivity.kt          # Single-Activity host, isolated NavHost & auth session guard
        │       ├── di/                      # Hilt Dependency Injection modules
        │       │   ├── FirebaseModule.kt
        │       │   └── RepositoryModule.kt
        │       ├── domain/                  # Pure Kotlin business layer
        │       │   ├── model/               # Product, Money, StockStatus, UserProfile, UserRole, UserSettings, ServiceOrder, AdminUser, KpiMetric, SoldItem
        │       │   ├── repository/          # ProductRepository, UserRepository, ServiceRepository, SettingsRepository
        │       │   └── usecase/             # Login, Register, User, Inventory CRUD, Search, Dashboard, ROI & Sold use cases
        │       ├── data/                    # Concrete data sources & infrastructure
        │       │   ├── location/            # LocationService.kt (FusedLocationProviderClient 10s updates)
        │       │   ├── models/              # Legacy RTDB DTO mapping helpers
        │       │   ├── preferences/         # SettingsPreferences.kt (Jetpack DataStore)
        │       │   └── repository/          # ProductRepositoryImpl, UserRepositoryImpl, ServiceRepositoryImpl, ProductSearchLogic, MockAnalyticsRepository
        │       └── ui/                      # Presentation layer (Jetpack Compose)
        │           ├── theme/               # Color.kt, Dimens.kt, Shape.kt, Theme.kt, Type.kt
        │           ├── i18n/                # AppStrings.kt (reactive ES/EN Localization via CompositionLocal)
        │           ├── util/                # A11y.kt, NetworkObserver.kt, NotificationHelper.kt, QrCodeGenerator.kt, TotpHelper.kt, TouchTarget.kt
        │           ├── components/          # BottomNavBar, ConfirmActionDialog, EmptyState, LoadingButton, M3TextField, M3TopBarWithBack, OfflineBanner, ResponsiveUsersTable, RoleGate, ScrollableColumn, SkeletonComponents, VanVaultDialog, AvatarCircle, DashboardKpiCard, RedBanner, VanVaultLogo
        │           ├── viewmodel/           # Hilt ViewModels for Auth, Dashboard, Inventory, Sales, Map, Account, Settings, Admin & Analytics
        │           └── screens/
        │               ├── LoginScreen.kt / RegisterScreen.kt / ForgotPasswordScreen.kt
        │               ├── DashboardScreen.kt / SalesScreen.kt / SoldScreen.kt / RoiScreen.kt
        │               ├── InventoryScreen.kt / AddProductScreen.kt / EditProductScreen.kt / DeleteProductScreen.kt / AvailableScreen.kt / ScannerScreen.kt
        │               ├── ProfileScreen.kt / MyAccountScreen.kt / AccountDetailsScreen.kt / AppearanceScreen.kt / NotificationsScreen.kt / LanguageScreen.kt / HelpScreen.kt
        │               ├── AdminScreen.kt
        │               ├── admin/           # UserManagementScreen.kt, CreateUserScreen.kt, TransferSuperAdminScreen.kt
        │               └── map/             # MapScreen.kt (Leaflet WebView + Top Address Banner + Live GPS)
        └── test/java/com/vanvault/android/  # JUnit 4 unit test suite (70+ tests)
            ├── data/repository/             # LinearSearchTest, NormalizeModelKeyTest, ProductSearchLogicTest
            ├── domain/model/                # UserRoleTest, UserProfileTest, ServiceOrderTest
            ├── domain/usecase/              # FakeUserRepository, RegisterUseCaseTest
            └── ui/util/                     # TotpAndQrTest
```

---

## Getting Started

### Prerequisites
- **JDK 11+** (recommended JDK 17/21)
- **Android SDK** with Platform API `37` (`android-37.0`) and Build-Tools `36.0.0`
- A free **Firebase Spark** project with **Authentication (Email/Password)** and **Realtime Database** enabled

### 1. Configure Firebase
1. Place your Firebase Android configuration file at `app/google-services.json` (git-ignored for security).
2. Publish the security rules from [`database.rules.json`](database.rules.json) in **Firebase Console → Realtime Database → Rules**.
3. Bootstrap your initial Super Admin node in Realtime Database:
   - `/superAdmin/uid`: `"<YOUR_ADMIN_UID>"`
   - `/users/<YOUR_ADMIN_UID>`: `{ "name", "email", "phone", "role": "admin", "isActive": true, "deleted": false, "twoFactorEnabled": false, "createdAt", "createdBy": "self" }`

### 2. Configure Local SDK Path
Create `local.properties` in the `van-vault/` root (git-ignored):
```properties
sdk.dir=C\:\\Android\\SDK
```

### 3. Build, Test & Install via CLI
```bash
# Run all unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Install or update on a connected device (USB or Wireless ADB)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
