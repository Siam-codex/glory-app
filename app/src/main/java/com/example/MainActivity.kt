package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.LoginRole
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ConsoleScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.SiamCodexGloryTheme
import com.example.viewmodel.SiamCodexViewModel

private const val ROUTE_SPLASH = "splash"
private const val ROUTE_LOGIN = "login"
private const val ROUTE_CONSOLE = "console"
private const val ROUTE_ADMIN = "admin"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            SiamCodexGloryTheme {
                SiamCodexGloryApp()
            }
        }
    }
}

@Composable
fun SiamCodexGloryApp(
    viewModel: SiamCodexViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current

    // Reactively route after splash & login/logout transitions
    LaunchedEffect(uiState.isSplashComplete, uiState.loggedInRole) {
        if (!uiState.isSplashComplete) return@LaunchedEffect

        val targetRoute = when (uiState.loggedInRole) {
            LoginRole.ADMIN -> ROUTE_ADMIN
            LoginRole.USER -> ROUTE_CONSOLE
            null -> ROUTE_LOGIN
        }
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (currentRoute == ROUTE_SPLASH || currentRoute == ROUTE_LOGIN || targetRoute == ROUTE_LOGIN) {
            if (currentRoute != targetRoute) {
                navController.navigate(targetRoute) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_SPLASH
    ) {
        composable(ROUTE_SPLASH) {
            SplashScreen()
        }

        composable(ROUTE_LOGIN) {
            LoginScreen(
                isVerifying = uiState.isVerifyingKey,
                errorMessage = uiState.loginError,
                onUnlockClick = { key -> viewModel.verifyAndUnlock(key) },
                onClearError = { viewModel.clearLoginError() }
            )
        }

        composable(ROUTE_CONSOLE) {
            ConsoleScreen(
                uiState = uiState,
                onStart = { viewModel.startRunner() },
                onStop = { viewModel.stopRunner() },
                onRestart = { viewModel.restartRunner() },
                onSubmitInput = { text -> viewModel.submitConsoleInput(text) },
                onGetLogsText = { viewModel.getAllLogsAsText() },
                onClearWorkspace = { viewModel.clearLocalWorkspaceCache() },
                onEnterFloating = { viewModel.enterFloatingMode() },
                onMinimizeFloating = { viewModel.minimizeFloatingMode() },
                onExpandFloating = { viewModel.expandFloatingMode() },
                onCloseFloating = { viewModel.closeFloatingMode() },
                onOpenAdminPanel = if (uiState.loggedInRole == LoginRole.ADMIN) {
                    {
                        navController.navigate(ROUTE_ADMIN) {
                            launchSingleTop = true
                        }
                    }
                } else {
                    null
                },
                onLogout = { viewModel.logout() }
            )
        }

        composable(ROUTE_ADMIN) {
            AdminPanelScreen(
                uiState = uiState,
                onSaveGitHubSettings = { repo, branch, pat ->
                    viewModel.saveGitHubSettings(repo, branch, pat)
                },
                onTestGitHubConnection = { repo, branch, pat ->
                    viewModel.testGitHubConnection(repo, branch, pat)
                },
                onSyncFromGitHub = { viewModel.syncAdminFromGitHub() },
                onFilePicked = { uri -> viewModel.loadPickedFile(context, uri) },
                onClearPendingUpload = { viewModel.clearPendingUpload() },
                onVersionChange = { viewModel.updateAdminVersionInput(it) },
                onBumpVersion = { viewModel.bumpNextVersion() },
                onRequirementsChange = { viewModel.updateAdminRequirementsInput(it) },
                onSaveAndPublish = { viewModel.saveAndPublish() },
                onCreateUserKey = { viewModel.createUserKey(it) },
                onDeleteUserKey = { viewModel.deleteUserKey(it) },
                onOpenConsole = {
                    navController.navigate(ROUTE_CONSOLE) {
                        launchSingleTop = true
                    }
                },
                onLogout = { viewModel.logout() }
            )
        }
    }
}
