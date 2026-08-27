package com.h34then.auracracker.ui.navigation

/** Bottom navigation tabs as plain values — avoids data-object list initialization issues on device. */
data class BottomNavTab(
    val route: String,
    val label: String,
)

val bottomNavTabs: List<BottomNavTab> = listOf(
    BottomNavTab(AppRoute.Today.route, "Today"),
    BottomNavTab(AppRoute.Track.route, "Track"),
    BottomNavTab(AppRoute.Sync.route, "Sync"),
    BottomNavTab(AppRoute.Settings.route, "Settings"),
)
