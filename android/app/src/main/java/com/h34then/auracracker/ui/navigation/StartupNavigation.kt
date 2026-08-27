package com.h34then.auracracker.ui.navigation

object StartupNavigation {
    fun startDestination(isConfigured: Boolean): String =
        if (isConfigured) AppRoute.Today.route else AppRoute.Setup.route

    fun shouldHideBottomBar(route: String?): Boolean =
        route == null ||
            route == AppRoute.Setup.route ||
            route.startsWith("conflict/")
}
