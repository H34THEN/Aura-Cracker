package com.h34then.auracracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.h34then.auracracker.ui.navigation.AppRoute
import com.h34then.auracracker.ui.setup.SetupScreen
import com.h34then.auracracker.ui.setup.SetupViewModel
import com.h34then.auracracker.ui.sync.SyncScreen
import com.h34then.auracracker.ui.sync.SyncViewModel
import com.h34then.auracracker.ui.theme.AuraCrackerTheme
import com.h34then.auracracker.ui.today.TodayScreen
import com.h34then.auracracker.ui.today.TodayViewModel
import com.h34then.auracracker.worker.SyncWorker
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AuraCrackerApp).container
        setContent {
            AuraCrackerTheme {
                AuraApp(container = container, activity = this)
            }
        }
    }
}

@Composable
fun AuraApp(container: AppContainer, activity: ComponentActivity) {
    val startDestination = if (container.tokenStore.isConfigured()) {
        AppRoute.Today.route
    } else {
        AppRoute.Setup.route
    }
    val navController = rememberNavController()
    var bottomTab by remember { mutableStateOf(AppRoute.Today.route) }

    val profileId by container.database.profileDao().observeProfile()
        .map { it?.id }
        .collectAsState(initial = null)

    Scaffold(
        bottomBar = {
            if (navController.currentDestination?.route != AppRoute.Setup.route) {
                NavigationBar {
                    NavigationBarItem(
                        selected = bottomTab == AppRoute.Today.route,
                        onClick = {
                            bottomTab = AppRoute.Today.route
                            navController.navigate(AppRoute.Today.route) {
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                        label = { Text("Today") },
                    )
                    NavigationBarItem(
                        selected = bottomTab == AppRoute.Sync.route,
                        onClick = {
                            bottomTab = AppRoute.Sync.route
                            navController.navigate(AppRoute.Sync.route) {
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Default.Sync, contentDescription = null) },
                        label = { Text("Sync") },
                    )
                    NavigationBarItem(
                        selected = bottomTab == AppRoute.Setup.route,
                        onClick = {
                            bottomTab = AppRoute.Setup.route
                            navController.navigate(AppRoute.Setup.route) {
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Setup") },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding),
        ) {
            composable(AppRoute.Setup.route) {
                val vm: SetupViewModel = viewModel(factory = containerFactory(container) { SetupViewModel(it) })
                SetupScreen(
                    viewModel = vm,
                    onConfigured = {
                        navController.navigate(AppRoute.Today.route) {
                            popUpTo(AppRoute.Setup.route) { inclusive = true }
                        }
                        bottomTab = AppRoute.Today.route
                        SyncWorker.enqueue(activity)
                    },
                )
            }
            composable(AppRoute.Today.route) {
                val vm: TodayViewModel = viewModel(factory = containerFactory(container) { TodayViewModel(it) })
                TodayScreen(
                    viewModel = vm,
                    onNavigateSync = {
                        bottomTab = AppRoute.Sync.route
                        navController.navigate(AppRoute.Sync.route)
                    },
                    onRequestSync = { SyncWorker.enqueue(activity) },
                )
            }
            composable(AppRoute.Sync.route) {
                val vm: SyncViewModel = viewModel(factory = containerFactory(container) { SyncViewModel(it) })
                SyncScreen(
                    viewModel = vm,
                    profileId = profileId,
                    onBack = {
                        bottomTab = AppRoute.Today.route
                        navController.navigate(AppRoute.Today.route) {
                            launchSingleTop = true
                        }
                    },
                )
            }
        }
    }
}

private inline fun <reified VM : ViewModel> containerFactory(
    container: AppContainer,
    crossinline creator: (AppContainer) -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = creator(container) as T
}
