package com.h34then.auracracker.ui.navigation

object StartupNavigation {
    fun startDestination(isConfigured: Boolean): String =
        if (isConfigured) AppRoute.Today.route else AppRoute.Setup.route

    fun shouldHideBottomBar(route: String?, isConfigured: Boolean): Boolean {
        if (!isConfigured) return true
        return route == AppRoute.Setup.route ||
            route == AppRoute.ConnectionEdit.route ||
            route == AppRoute.Ring.route ||
            route?.startsWith("conflict/") == true
    }
}
