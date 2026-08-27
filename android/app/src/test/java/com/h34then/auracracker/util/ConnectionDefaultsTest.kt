package com.h34then.auracracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import retrofit2.HttpException
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

class ConnectionDefaultsTest {
    @Test
    fun suggestedDevUrl_usesEmulatorHostOnEmulator() {
        assertEquals("http://10.0.2.2:8000", ConnectionDefaults.suggestedDevUrl(isEmulator = true))
    }

    @Test
    fun suggestedDevUrl_usesLoopbackOnPhysicalDevice() {
        assertEquals("http://127.0.0.1:8000", ConnectionDefaults.suggestedDevUrl(isEmulator = false))
    }

    @Test
    fun resolveSetupUrl_rewritesSavedEmulatorHostOnPhysicalDevice() {
        assertEquals(
            "http://127.0.0.1:8000",
            ConnectionDefaults.resolveSetupUrl("http://10.0.2.2:8000", isEmulator = false),
        )
    }

    @Test
    fun resolveSetupUrl_keepsSavedLoopbackOnPhysicalDevice() {
        assertEquals(
            "http://127.0.0.1:8878",
            ConnectionDefaults.resolveSetupUrl("http://127.0.0.1:8878", isEmulator = false),
        )
    }

    @Test
    fun resolveSetupUrl_keepsEmulatorHostOnEmulator() {
        assertEquals(
            "http://10.0.2.2:8000",
            ConnectionDefaults.resolveSetupUrl("http://10.0.2.2:8000", isEmulator = true),
        )
    }

    @Test
    fun devHint_mentionsAdbReverseOnPhysicalDevice() {
        assertTrue(ConnectionDefaults.devHint(isEmulator = false).contains("adb reverse"))
        assertTrue(ConnectionDefaults.devHint(isEmulator = false).contains("127.0.0.1"))
    }
}
