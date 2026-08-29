package com.h34then.auracracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.FitnessCenter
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.h34then.auracracker.ui.fasting.FastingScreen
import com.h34then.auracracker.ui.fasting.FastingViewModel
import com.h34then.auracracker.ui.habits.HabitsScreen
import com.h34then.auracracker.ui.habits.HabitsViewModel
import com.h34then.auracracker.ui.navigation.AppRoute
import com.h34then.auracracker.ui.navigation.StartupNavigation
import com.h34then.auracracker.ui.navigation.bottomNavTabs
import com.h34then.auracracker.ui.nutrition.NutritionScreen
import com.h34then.auracracker.ui.nutrition.NutritionViewModel
import com.h34then.auracracker.ui.oura.OuraScreen
import com.h34then.auracracker.ui.oura.OuraViewModel
import com.h34then.auracracker.ui.ring.RingScreen
import com.h34then.auracracker.ui.ring.RingViewModel
import com.h34then.auracracker.ui.settings.SettingsScreen
import com.h34then.auracracker.ui.settings.SettingsViewModel
import com.h34then.auracracker.ui.setup.SetupMode
import com.h34then.auracracker.ui.setup.SetupScreen
import com.h34then.auracracker.ui.setup.SetupViewModel
import com.h34then.auracracker.ui.sync.ConflictDetailScreen
import com.h34then.auracracker.ui.sync.ConflictDetailViewModel
import com.h34then.auracracker.ui.sync.SyncScreen
import com.h34then.auracracker.ui.sync.SyncViewModel
import com.h34then.auracracker.ui.theme.AuraCrackerTheme
import com.h34then.auracracker.ui.theme.ThemeSettings
import com.h34then.auracracker.ui.today.TodayScreen
import com.h34then.auracracker.ui.today.TodayViewModel
import com.h34then.auracracker.ui.track.TrackHubScreen
import com.h34then.auracracker.ui.weight.WeightScreen
import com.h34then.auracracker.ui.weight.WeightViewModel
import com.h34then.auracracker.ui.workouts.WorkoutsScreen
import com.h34then.auracracker.ui.workouts.WorkoutsViewModel
import com.h34then.auracracker.worker.SyncWorker
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AuraCrackerApp).container
        setContent {
            val themeSettings by container.themePreferences.settings.collectAsState(
                initial = ThemeSettings(),
            )
            AuraCrackerTheme(
                colorway = themeSettings.colorway,
                lowStimulation = themeSettings.lowStimulation,
            ) {
                AuraApp(container = container, activity = this)
            }
        }
    }
}

@Composable
fun AuraApp(container: AppContainer, activity: ComponentActivity) {
    val isConfigured = container.tokenStore.isConfigured()
    val startDestination = StartupNavigation.startDestination(isConfigured)
    val navController = rememberNavController()
    var bottomTab by remember { mutableStateOf(AppRoute.Today.route) }

    val profileId by container.database.profileDao().observeProfile()
        .map { it?.id }
        .collectAsState(initial = null)

    val pendingCount by container.database.outboxDao().observePendingCount()
        .collectAsState(initial = 0)

    Scaffold(
        bottomBar = {
            val route = navController.currentDestination?.route
            if (!StartupNavigation.shouldHideBottomBar(route, isConfigured)) {
                NavigationBar {
                    bottomNavTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = bottomTab == tab.route,
                            onClick = {
                                bottomTab = tab.route
                                navController.navigate(tab.route) {
                                    launchSingleTop = true
                                    popUpTo(AppRoute.Today.route) { saveState = true }
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    when (tab.route) {
                                        AppRoute.Today.route -> Icons.Default.CalendarToday
                                        AppRoute.Track.route -> Icons.Default.FitnessCenter
                                        AppRoute.Sync.route -> Icons.Default.Sync
                                        AppRoute.Settings.route -> Icons.Default.Settings
                                        else -> Icons.Default.CalendarToday
                                    },
                                    contentDescription = tab.route,
                                )
                            },
                            label = {
                                Text(
                                    when (tab.route) {
                                        AppRoute.Today.route -> tab.label
                                        AppRoute.Sync.route ->
                                            if (pendingCount > 0) "Sync ($pendingCount)" else tab.label
                                        else -> tab.label
                                    },
                                )
                            },
                        )
                    }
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
                val vm: SetupViewModel = viewModel(
                    factory = setupFactory(container, SetupMode.FirstRun),
                )
                SetupScreen(
                    viewModel = vm,
                    mode = SetupMode.FirstRun,
                    onConfigured = {
                        navController.navigate(AppRoute.Today.route) {
                            popUpTo(AppRoute.Setup.route) { inclusive = true }
                        }
                        bottomTab = AppRoute.Today.route
                        SyncWorker.enqueue(activity)
                    },
                )
            }
            composable(AppRoute.ConnectionEdit.route) {
                val vm: SetupViewModel = viewModel(
                    factory = setupFactory(container, SetupMode.Edit),
                )
                SetupScreen(
                    viewModel = vm,
                    mode = SetupMode.Edit,
                    onConfigured = {
                        bottomTab = AppRoute.Settings.route
                        navController.popBackStack()
                        SyncWorker.enqueue(activity)
                    },
                    onBack = { navController.popBackStack() },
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
                    onNavigateTrack = { route -> navController.navigate(route) },
                )
            }
            composable(AppRoute.Track.route) {
                TrackHubScreen(onNavigate = { navController.navigate(it) })
            }
            composable(AppRoute.Habits.route) {
                val vm: HabitsViewModel = viewModel(factory = containerFactory(container) { HabitsViewModel(it) })
                HabitsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Nutrition.route) {
                val vm: NutritionViewModel = viewModel(factory = containerFactory(container) { NutritionViewModel(it) })
                NutritionScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Fasting.route) {
                val vm: FastingViewModel = viewModel(factory = containerFactory(container) { FastingViewModel(it) })
                FastingScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Weight.route) {
                val vm: WeightViewModel = viewModel(factory = containerFactory(container) { WeightViewModel(it) })
                WeightScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Workouts.route) {
                val vm: WorkoutsViewModel = viewModel(factory = containerFactory(container) { WorkoutsViewModel(it) })
                WorkoutsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Oura.route) {
                val vm: OuraViewModel = viewModel(factory = containerFactory(container) { OuraViewModel(it) })
                OuraScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Sync.route) {
                val vm: SyncViewModel = viewModel(factory = containerFactory(container) { SyncViewModel(it) })
                SyncScreen(
                    viewModel = vm,
                    profileId = profileId,
                    onBack = {
                        bottomTab = AppRoute.Today.route
                        navController.navigate(AppRoute.Today.route) { launchSingleTop = true }
                    },
                    onOpenConflict = { id ->
                        navController.navigate(AppRoute.ConflictDetail.create(id))
                    },
                )
            }
            composable(
                AppRoute.ConflictDetail.route,
                arguments = listOf(navArgument("conflictId") { type = NavType.LongType }),
            ) { entry ->
                val conflictId = entry.arguments?.getLong("conflictId") ?: return@composable
                val vm: com.h34then.auracracker.ui.sync.ConflictDetailViewModel = viewModel(
                    factory = conflictDetailFactory(container, conflictId),
                )
                ConflictDetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppRoute.Settings.route) {
                val vm: SettingsViewModel = viewModel(factory = containerFactory(container) { SettingsViewModel(it) })
                SettingsScreen(
                    viewModel = vm,
                    onEditConnection = {
                        navController.navigate(AppRoute.ConnectionEdit.route)
                    },
                    onOpenRing = {
                        navController.navigate(AppRoute.Ring.route)
                    },
                )
            }
            composable(AppRoute.Ring.route) {
                val vm: RingViewModel = viewModel(factory = containerFactory(container) { RingViewModel(it) })
                RingScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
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

private fun setupFactory(
    container: AppContainer,
    mode: SetupMode,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        SetupViewModel(container, mode) as T
}

private fun conflictDetailFactory(
    container: AppContainer,
    conflictId: Long,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        com.h34then.auracracker.ui.sync.ConflictDetailViewModel(container, conflictId) as T
}
