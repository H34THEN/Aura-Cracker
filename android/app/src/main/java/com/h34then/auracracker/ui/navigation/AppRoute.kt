package com.h34then.auracracker.ui.navigation

sealed class AppRoute(val route: String) {
    data object Setup : AppRoute("setup")
    data object ConnectionEdit : AppRoute("connection/edit")
    data object Today : AppRoute("today")
    data object Track : AppRoute("track")
    data object Habits : AppRoute("habits")
    data object Nutrition : AppRoute("nutrition")
    data object Fasting : AppRoute("fasting")
    data object Weight : AppRoute("weight")
    data object Workouts : AppRoute("workouts")
    data object Oura : AppRoute("oura")
    data object Sync : AppRoute("sync")
    data object Settings : AppRoute("settings")
    data object Ring : AppRoute("settings/ring")
    data object ConflictDetail : AppRoute("conflict/{conflictId}") {
        fun create(conflictId: Long) = "conflict/$conflictId"
    }

    companion object {
        val bottomNavRoutes: List<AppRoute> = listOf(
            AppRoute.Today,
            AppRoute.Track,
            AppRoute.Sync,
            AppRoute.Settings,
        )
        val trackRoutes: List<AppRoute> = listOf(
            AppRoute.Habits,
            AppRoute.Nutrition,
            AppRoute.Fasting,
            AppRoute.Weight,
            AppRoute.Workouts,
            AppRoute.Oura,
        )
    }
}
