package com.h34then.auracracker.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class StartupNavigationTest {
    @Test
    fun startDestination_isSetupWhenNotConfigured() {
        assertEquals(AppRoute.Setup.route, StartupNavigation.startDestination(isConfigured = false))
    }

    @Test
    fun startDestination_isTodayWhenConfigured() {
        assertEquals(AppRoute.Today.route, StartupNavigation.startDestination(isConfigured = true))
    }

    @Test
    fun bottomBarHidden_whenRouteUnknownDuringStartup() {
        assertEquals(true, StartupNavigation.shouldHideBottomBar(null))
    }

    @Test
    fun bottomBarHidden_onlyOnFirstRunSetup() {
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.Setup.route))
        assertEquals(false, StartupNavigation.shouldHideBottomBar(AppRoute.ConnectionEdit.route))
        assertEquals(false, StartupNavigation.shouldHideBottomBar(AppRoute.Today.route))
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.ConflictDetail.create(1L)))
    }
}
