package com.h34then.auracracker.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupTokenDefaultsTest {
    @Test
    fun savedToken_winsOverDebugDefault() {
        assertEquals(
            "user-saved-token",
            SetupTokenDefaults.resolveInitialApiToken(
                savedToken = "user-saved-token",
                debugDevToken = "debug-token",
                isDebugBuild = true,
            ),
        )
    }

    @Test
    fun debugPrefill_usedWhenNoSavedTokenInDebugBuild() {
        assertEquals(
            "debug-token",
            SetupTokenDefaults.resolveInitialApiToken(
                savedToken = null,
                debugDevToken = "debug-token",
                isDebugBuild = true,
            ),
        )
    }

    @Test
    fun debugPrefill_notUsedInReleaseBuild() {
        assertEquals(
            "",
            SetupTokenDefaults.resolveInitialApiToken(
                savedToken = null,
                debugDevToken = "debug-token",
                isDebugBuild = false,
            ),
        )
    }

    @Test
    fun emptyWhenNoSavedOrDebugToken() {
        assertEquals(
            "",
            SetupTokenDefaults.resolveInitialApiToken(
                savedToken = "",
                debugDevToken = "",
                isDebugBuild = true,
            ),
        )
    }

    @Test
    fun blankSavedToken_treatedAsMissing() {
        assertEquals(
            "debug-token",
            SetupTokenDefaults.resolveInitialApiToken(
                savedToken = "   ",
                debugDevToken = "debug-token",
                isDebugBuild = true,
            ),
        )
    }
}
