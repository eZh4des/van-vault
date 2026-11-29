package com.vanvault.android

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.ui.components.MissingColombianPhoneDialog
import com.vanvault.android.ui.components.NavItem
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.i18n.stringsFor
import com.vanvault.android.ui.screens.AccountDetailsScreen
import com.vanvault.android.ui.screens.AddProductScreen
import com.vanvault.android.ui.screens.AdminScreen
import com.vanvault.android.ui.screens.AppearanceScreen
import com.vanvault.android.ui.screens.AvailableScreen
import com.vanvault.android.ui.screens.DashboardScreen
import com.vanvault.android.ui.screens.DeleteProductScreen
import com.vanvault.android.ui.screens.EditProductScreen
import com.vanvault.android.ui.screens.ForgotPasswordScreen
import com.vanvault.android.ui.screens.HelpScreen
import com.vanvault.android.ui.screens.InventoryScreen
import com.vanvault.android.ui.screens.LanguageScreen
import com.vanvault.android.ui.screens.LoginScreen
import com.vanvault.android.ui.screens.MyAccountScreen
import com.vanvault.android.ui.screens.NotificationsScreen
import com.vanvault.android.ui.screens.ProfileScreen
import com.vanvault.android.ui.screens.RegisterScreen
import com.vanvault.android.ui.screens.RoiScreen
import com.vanvault.android.ui.screens.SalesScreen
import com.vanvault.android.ui.screens.ScannerScreen
import com.vanvault.android.ui.screens.SoldScreen
import com.vanvault.android.ui.screens.admin.CreateUserScreen
import com.vanvault.android.ui.screens.admin.TransferSuperAdminScreen
import com.vanvault.android.ui.screens.admin.UserManagementScreen
import com.vanvault.android.ui.screens.client.ClientRequestScreen
import com.vanvault.android.ui.screens.map.MapScreen
import com.vanvault.android.ui.screens.technician.TechnicianQuoteAndPosScreen
import com.vanvault.android.ui.theme.VanVaultTheme
import com.vanvault.android.ui.util.NotificationHelper
import com.vanvault.android.ui.viewmodel.BillingMode
import com.vanvault.android.ui.viewmodel.PhoneComplianceViewModel
import com.vanvault.android.ui.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * MainActivity con `@AndroidEntryPoint` — host de navegacion, tema e idioma.
 *
 * Correccion de bug (Tema / Idioma):
 *  - `navController` y `startDestination` se recuerdan fuera del cambio reactivo
 *    de tema/idioma y [VanVaultNavHost] es un Composable separado cuyos parametros
 *    no cambian al alternar modo oscuro/claro o ES/EN.
 *  - Asi `NavHost` nunca recrea el NavGraph ni devuelve al usuario a `"home"`
 *    al cambiar el tema o el idioma.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val isDarkTheme = settings.isDarkThemeActive(isSystemInDarkTheme())
            val appStrings = remember(settings.language) { stringsFor(settings.language) }

            val navController = rememberNavController()
            val startDestination = remember {
                val currentUser = firebaseAuth.currentUser
                if (currentUser != null && currentUser.isEmailVerified) "home" else "login"
            }

            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                VanVaultTheme(darkTheme = isDarkTheme) {
                    VanVaultNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        settingsViewModel = settingsViewModel,
                        firebaseAuth = firebaseAuth
                    )
                }
            }
        }
    }
}

private val AUTH_ROUTES = setOf("login", "register", "forgot_password")

/**
 * Composable aislado del estado de tema/idioma para que cambiar `ThemeMode` o
 * `Language` recomponga solo los consumidores de `MaterialTheme` / `LocalAppStrings`
 * sin reconstruir el `NavGraph` ni perder la pantalla activa.
 */
@Composable
private fun VanVaultNavHost(
    navController: NavHostController,
    startDestination: String,
    settingsViewModel: SettingsViewModel,
    firebaseAuth: FirebaseAuth
) {
    val phoneComplianceViewModel: PhoneComplianceViewModel = hiltViewModel()
    val phoneComplianceState by phoneComplianceViewModel.uiState.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showPhoneModal = phoneComplianceState.shouldShowModal &&
        currentRoute != null &&
        currentRoute !in AUTH_ROUTES

    val context = LocalContext.current
    var hasPromptedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.ensureChannel(context)
        }
    }

    LaunchedEffect(currentRoute, hasPromptedNotificationPermission) {
        if (!hasPromptedNotificationPermission &&
            currentRoute != null &&
            currentRoute !in AUTH_ROUTES &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            hasPromptedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Si la sesión expira o es revocada mientras se navega en rutas protegidas, redirigir a login.
    DisposableEffect(firebaseAuth, navController) {
        val authListener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            val currentRoute = navController.currentDestination?.route
            if ((user == null || !user.isEmailVerified) &&
                currentRoute != null &&
                currentRoute !in AUTH_ROUTES
            ) {
                navController.navigate("login") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        firebaseAuth.addAuthStateListener(authListener)
        onDispose { firebaseAuth.removeAuthStateListener(authListener) }
    }
    val navigateToTab: (NavItem) -> Unit = remember(navController) {
        { navItem ->
            val route = when (navItem) {
                NavItem.HOME -> "home"
                NavItem.INVENTORY -> "inventory"
                NavItem.SALES -> "sales"
                NavItem.MAP -> "map"
                NavItem.PROFILE -> "profile"
            }
            if (navController.currentDestination?.route != route) {
                navController.navigate(route) {
                    popUpTo("home") {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() }
    ) {
        composable("login") {
            LoginScreen(
                onRegisterClick = { navController.navigate("register") },
                onForgotPasswordClick = { navController.navigate("forgot_password") },
                onLoginSuccess = {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }
        composable("register") {
            RegisterScreen(
                onBackClick = { navController.navigateUp() },
                onLoginClick = {
                    navController.navigate("login") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }
        composable("forgot_password") {
            ForgotPasswordScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("home") {
            DashboardScreen(
                onOpenInventory = { navigateToTab(NavItem.INVENTORY) },
                onOpenSold = { navController.navigate("sold") },
                onOpenRoi = { navController.navigate("roi") },
                onOpenAdmin = { navController.navigate("admin") },
                onOpenMap = { serviceId ->
                    if (serviceId.isNotBlank()) {
                        navController.navigate("map/$serviceId")
                    } else {
                        navController.navigate("map")
                    }
                },
                onOpenClientRequest = { requestType ->
                    navController.navigate("client_request/${requestType.key}")
                },
                onOpenTechQuote = { serviceId ->
                    navController.navigate("tech_quote/${Uri.encode(serviceId)}")
                },
                onOpenTechPos = { serviceId ->
                    navController.navigate("tech_pos/${Uri.encode(serviceId)}")
                },
                onOpenUserManagement = { navController.navigate("user_management") },
                onOpenCreateUser = { navController.navigate("create_user") },
                onOpenTransferSuperAdmin = { navController.navigate("transfer_super_admin") },
                onOpenNotifications = { navController.navigate("notifications") },
                onNavigate = navigateToTab,
                onSeeAllSales = { navigateToTab(NavItem.SALES) }
            )
        }
        composable(
            route = "client_request/{mode}",
            arguments = listOf(navArgument("mode") { type = NavType.StringType })
        ) { backStackEntry ->
            val modeKey = backStackEntry.arguments?.getString("mode")
            ClientRequestScreen(
                initialMode = ServiceRequestType.fromKey(modeKey),
                onBackClick = { navController.navigateUp() },
                onRequestSubmitted = { navController.navigateUp() }
            )
        }
        composable(
            route = "tech_quote/{serviceId}",
            arguments = listOf(navArgument("serviceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val serviceId = backStackEntry.arguments?.getString("serviceId")?.let { Uri.decode(it) }.orEmpty()
            TechnicianQuoteAndPosScreen(
                serviceId = serviceId,
                mode = BillingMode.QUOTE,
                onBackClick = { navController.navigateUp() },
                onCompleted = { navController.navigateUp() }
            )
        }
        composable(
            route = "tech_pos/{serviceId}",
            arguments = listOf(navArgument("serviceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val serviceId = backStackEntry.arguments?.getString("serviceId")?.let { Uri.decode(it) }.orEmpty()
            TechnicianQuoteAndPosScreen(
                serviceId = serviceId,
                mode = BillingMode.POS_INVOICE,
                onBackClick = { navController.navigateUp() },
                onCompleted = {
                    navController.popBackStack("home", inclusive = false)
                }
            )
        }
        composable("inventory") {
            InventoryScreen(
                onNavigate = navigateToTab,
                onAddProductClick = { navController.navigate("add_product") },
                onEditProductClick = { navController.navigate("edit_product") },
                onEditProductById = { productId ->
                    navController.navigate("edit_product/${Uri.encode(productId)}")
                },
                onDeleteProductClick = { navController.navigate("delete_product") }
            )
        }
        composable("delete_product") {
            DeleteProductScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("available") {
            AvailableScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("edit_product") {
            EditProductScreen(
                navController = navController,
                onBackClick = { navController.navigateUp() }
            )
        }
        composable(
            route = "edit_product/{productId}",
            arguments = listOf(navArgument("productId") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedId = backStackEntry.arguments?.getString("productId")
            val decodedId = encodedId?.let { Uri.decode(it) }
            EditProductScreen(
                navController = navController,
                onBackClick = { navController.navigateUp() },
                productId = decodedId
            )
        }
        composable("sales") {
            SalesScreen(
                onNavigate = navigateToTab,
                onOpenSold = { navController.navigate("sold") },
                onOpenRoi = { navController.navigate("roi") }
            )
        }
        composable("map") {
            MapScreen(
                serviceId = null,
                showBottomBar = true,
                onNavigate = navigateToTab,
                onBackClick = { navController.navigateUp() },
                onOpenPosInvoice = { id ->
                    navController.navigate("tech_pos/${Uri.encode(id)}")
                }
            )
        }
        composable(
            route = "map/{serviceId}",
            arguments = listOf(navArgument("serviceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val serviceId = backStackEntry.arguments?.getString("serviceId")
            MapScreen(
                serviceId = serviceId,
                showBottomBar = false,
                onNavigate = navigateToTab,
                onBackClick = { navController.navigateUp() },
                onOpenPosInvoice = { id ->
                    navController.navigate("tech_pos/${Uri.encode(id)}")
                }
            )
        }
        composable("profile") {
            ProfileScreen(
                onNavigate = navigateToTab,
                onAccountClick = { navController.navigate("my_account") },
                onLogoutClick = {
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onAppearanceClick = { navController.navigate("appearance") },
                onNotificationsClick = { navController.navigate("notifications") },
                onLanguageClick = { navController.navigate("language") },
                onHelpClick = { navController.navigate("help") },
                onUserManagementClick = { navController.navigate("user_management") },
                onTransferSuperAdminClick = { navController.navigate("transfer_super_admin") }
            )
        }
        composable("account_details") {
            AccountDetailsScreen(
                onBackClick = { navController.navigateUp() },
                onChangePasswordClick = { navController.navigate("forgot_password") },
                onTwoFactorClick = { navController.navigate("my_account") }
            )
        }
        composable("my_account") {
            MyAccountScreen(
                onBackClick = { navController.navigateUp() },
                onLogout = {
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onChangePassword = {
                    navController.navigate("forgot_password")
                }
            )
        }
        composable("appearance") {
            val currentSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            AppearanceScreen(
                themeMode = currentSettings.themeMode,
                onThemeModeChange = { settingsViewModel.setThemeMode(it) },
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("notifications") {
            val currentSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            NotificationsScreen(
                isNotificationsEnabled = currentSettings.isNotificationsEnabled,
                onNotificationsChange = { settingsViewModel.setNotificationsEnabled(it) },
                onBackClick = { navController.navigateUp() },
                notifyProblemReported = currentSettings.notifyProblemReported,
                onNotifyProblemReportedChange = { settingsViewModel.setNotifyProblemReported(it) },
                notifyTechOnWay = currentSettings.notifyTechOnWay,
                onNotifyTechOnWayChange = { settingsViewModel.setNotifyTechOnWay(it) },
                notifyTechArrived = currentSettings.notifyTechArrived,
                onNotifyTechArrivedChange = { settingsViewModel.setNotifyTechArrived(it) }
            )
        }
        composable("language") {
            val currentSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            LanguageScreen(
                currentLanguage = currentSettings.language,
                onLanguageChange = { settingsViewModel.setLanguage(it) },
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("help") {
            HelpScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("add_product") {
            AddProductScreen(
                navController = navController,
                onBackClick = { navController.navigateUp() },
                onScannerClick = { navController.navigate("scanner") }
            )
        }
        composable("scanner") {
            ScannerScreen(
                onBackClick = { navController.navigateUp() },
                onBarcodeScanned = { barcode ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("scanned_barcode", barcode)
                    navController.navigateUp()
                }
            )
        }
        composable("sold") {
            SoldScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("roi") {
            RoiScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("admin") {
            AdminScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
        composable("user_management") {
            UserManagementScreen(
                onBackClick = { navController.navigateUp() },
                onCreateUserClick = { navController.navigate("create_user") },
                onTransferSuperAdminClick = { navController.navigate("transfer_super_admin") }
            )
        }
        composable("create_user") {
            CreateUserScreen(
                onBackClick = { navController.navigateUp() },
                onUserCreated = { navController.navigateUp() }
            )
        }
        composable("transfer_super_admin") {
            TransferSuperAdminScreen(
                onBackClick = { navController.navigateUp() },
                onCreateAdminClick = { navController.navigate("create_user") }
            )
        }
    }

    if (showPhoneModal) {
        val isEnglish = LocalAppStrings.current == EnglishStrings
        MissingColombianPhoneDialog(
            showDialog = true,
            displayName = phoneComplianceState.displayName,
            phoneInput = phoneComplianceState.phoneInput,
            phoneError = phoneComplianceState.phoneError,
            onPhoneChange = phoneComplianceViewModel::onPhoneInputChange,
            onConfirm = { phoneComplianceViewModel.onSubmitPhone(isEnglish = isEnglish) }
        )
    }
}
