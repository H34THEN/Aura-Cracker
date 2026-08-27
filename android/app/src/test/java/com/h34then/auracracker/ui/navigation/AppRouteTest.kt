package com.h34then.auracracker.ui.navigation

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRouteTest {
    @Test
    fun bottomNavTabs_areFullyDefined() {
        assertTrue(bottomNavTabs.isNotEmpty())
        bottomNavTabs.forEach { tab ->
            assertNotNull(tab.route)
            assertTrue(tab.route.isNotBlank())
            assertNotNull(tab.label)
            assertTrue(tab.label.isNotBlank())
        }
    }
}
