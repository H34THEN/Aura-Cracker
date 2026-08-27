package com.h34then.auracracker.ui.navigation

sealed class AppRoute(val route: String) {
    data object Setup : AppRoute("setup")
    data object Today : AppRoute("today")
    data object Sync : AppRoute("sync")
}
