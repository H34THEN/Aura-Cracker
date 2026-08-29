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
    fun bottomBarVisible_whenConfiguredAndRouteUnknownDuringStartup() {
        assertEquals(false, StartupNavigation.shouldHideBottomBar(null, isConfigured = true))
    }

    @Test
    fun bottomBarHidden_whenNotConfigured() {
        assertEquals(true, StartupNavigation.shouldHideBottomBar(null, isConfigured = false))
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.Today.route, isConfigured = false))
    }

    @Test
    fun bottomBarHidden_onSetupConnectionEditAndConflict() {
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.Setup.route, isConfigured = true))
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.ConnectionEdit.route, isConfigured = true))
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.Ring.route, isConfigured = true))
        assertEquals(false, StartupNavigation.shouldHideBottomBar(AppRoute.Today.route, isConfigured = true))
        assertEquals(true, StartupNavigation.shouldHideBottomBar(AppRoute.ConflictDetail.create(1L), isConfigured = true))
    }
}
