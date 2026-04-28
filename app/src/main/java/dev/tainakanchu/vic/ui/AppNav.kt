package dev.tainakanchu.vic.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.tainakanchu.vic.VicApplication
import dev.tainakanchu.vic.ui.detail.DetailScreen
import dev.tainakanchu.vic.ui.home.HomeScreen
import dev.tainakanchu.vic.ui.results.ResultsScreen
import dev.tainakanchu.vic.ui.settings.SettingsScreen
import dev.tainakanchu.vic.ui.verifying.VerifyingScreen

object Routes {
    const val HOME = "home"
    const val VERIFYING = "verifying"
    const val RESULTS = "results"
    const val DETAIL = "detail/{uri}"
    const val SETTINGS = "settings"

    fun detail(uri: String): String =
        "detail/${java.net.URLEncoder.encode(uri, "UTF-8")}"
}

@Composable
fun AppNav() {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val app = (activity?.application ?: context.applicationContext) as VicApplication
    val navController: NavHostController = rememberNavController()
    val viewModel: SessionViewModel = viewModel(factory = SessionViewModel.factory(app))

    val ui by viewModel.ui.collectAsState()

    LaunchedEffect(ui) {
        when (val state = ui) {
            is VerificationUiState.Scanning,
            is VerificationUiState.Running -> {
                if (navController.currentDestination?.route != Routes.VERIFYING) {
                    navController.navigate(Routes.VERIFYING) {
                        launchSingleTop = true
                    }
                }
            }
            is VerificationUiState.Finished -> {
                navController.navigate(Routes.RESULTS) {
                    popUpTo(Routes.HOME)
                    launchSingleTop = true
                }
            }
            else -> Unit
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onOpenSession = { id ->
                    viewModel.setActiveSession(id)
                    navController.navigate(Routes.RESULTS)
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.VERIFYING) {
            VerifyingScreen(
                viewModel = viewModel,
                onCancel = {
                    viewModel.cancelVerification()
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
            )
        }
        composable(Routes.RESULTS) {
            ResultsScreen(
                viewModel = viewModel,
                onSelectResult = { result -> navController.navigate(Routes.detail(result.uri)) },
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.DETAIL) { backStackEntry ->
            val encoded = backStackEntry.arguments?.getString("uri").orEmpty()
            val uri = java.net.URLDecoder.decode(encoded, "UTF-8")
            DetailScreen(
                viewModel = viewModel,
                uri = uri,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
