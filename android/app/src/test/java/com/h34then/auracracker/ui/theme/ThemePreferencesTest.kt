package com.h34then.auracracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemePreferencesTest {
    @Test
    fun fromStored_defaultsToCirce() {
        assertEquals(AuraColorway.CIRCE, AuraColorway.fromStored(null))
        assertEquals(AuraColorway.CIRCE, AuraColorway.fromStored("UNKNOWN"))
    }

    @Test
    fun fromStored_resolvesKnownColorway() {
        assertEquals(AuraColorway.NIGHT_CITY, AuraColorway.fromStored("NIGHT_CITY"))
        assertEquals(AuraColorway.TERMINAL_KITTIE, AuraColorway.fromStored("TERMINAL_KITTIE"))
    }

    @Test
    fun lowStimulation_desaturatesPrimary() {
        val normal = paletteFor(AuraColorway.CIRCE, lowStimulation = false)
        val calm = paletteFor(AuraColorway.CIRCE, lowStimulation = true)
        assertNotEquals(normal.primary, calm.primary)
        assertEquals(normal.background, calm.background)
    }

    @Test
    fun allColorways_haveDistinctPrimary() {
        val primaries = AuraColorway.entries.map { paletteFor(it, false).primary }.toSet()
        assertEquals(AuraColorway.entries.size, primaries.size)
    }
}
