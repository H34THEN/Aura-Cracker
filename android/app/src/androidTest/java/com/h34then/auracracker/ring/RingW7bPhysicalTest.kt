package com.h34then.auracracker.ring

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.h34then.auracracker.AuraCrackerApp
import com.h34then.auracracker.ring.transport.RingAuthState
import com.h34then.auracracker.ring.transport.RingConnectionState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * W7B physical acceptance on a paired Oura Ring 4 device.
 * Bypasses UI/keyguard; exercises [RingConnectionRepository] directly.
 */
@RunWith(AndroidJUnit4::class)
class RingW7bPhysicalTest {
    private lateinit var repository: RingConnectionRepository

    @Before
    fun setUp() {
        grantBluetoothPermissions()
        forceStopOuraAppIfPresent()
        val app = ApplicationProvider.getApplicationContext<AuraCrackerApp>()
        repository = app.container.ringConnectionRepository
        repository.refreshPermissionState()
    }

    @Test
    fun ring4_transport_and_auth_discovery() = runBlocking {
        repository.startScan()
        val found = awaitState(
            RingConnectionState.CANDIDATE_FOUND,
            RingConnectionState.ERROR,
            timeoutMs = 20_000L,
        )
        assertTrue(
            "Expected ring candidate (state=${found.connectionState}, error=${found.probe.lastErrorCategory})",
            found.connectionState == RingConnectionState.CANDIDATE_FOUND,
        )
        assertTrue(
            "Candidate should match service UUID or manufacturer data",
            found.candidate?.matchServiceUuid == true || found.candidate?.matchManufacturer == true,
        )

        repository.connectCandidate()
        val afterProbes = awaitState(
            RingConnectionState.AUTH_REQUIRED,
            RingConnectionState.READY,
            RingConnectionState.ERROR,
            timeoutMs = 60_000L,
        )
        assertTrue(
            "GATT transport failed (state=${afterProbes.connectionState}, error=${afterProbes.probe.lastErrorCategory})",
            afterProbes.connectionState in setOf(
                RingConnectionState.AUTH_REQUIRED,
                RingConnectionState.READY,
            ),
        )
        assertTrue("Expected Oura GATT service", afterProbes.probe.expectedServicePresent)
        assertTrue("Expected notify subscription", afterProbes.probe.notifySubscribed)
        assertNotNull("Firmware probe should complete or auth block", afterProbes.probe.lastRequestType)

        repository.disconnect()
        awaitState(RingConnectionState.DISCONNECTED, timeoutMs = 10_000L)

        repository.startScan()
        awaitState(RingConnectionState.CANDIDATE_FOUND, RingConnectionState.ERROR, timeoutMs = 25_000L)
        repository.connectCandidate()
        val second = awaitState(
            RingConnectionState.AUTH_REQUIRED,
            RingConnectionState.READY,
            RingConnectionState.ERROR,
            timeoutMs = 60_000L,
        )
        assertTrue(
            "Reconnect failed (state=${second.connectionState})",
            second.connectionState != RingConnectionState.ERROR,
        )
        repository.disconnect()
        awaitState(RingConnectionState.DISCONNECTED, timeoutMs = 10_000L)

        // Auth discovery: credential missing is an acceptable W7B outcome.
        if (afterProbes.probe.authState == RingAuthState.CREDENTIAL_MISSING) {
            assertTrue(afterProbes.probe.credentialPresent == false)
        }
    }

    private suspend fun awaitState(vararg states: String, timeoutMs: Long) =
        withTimeout(timeoutMs) {
            repository.snapshot.first { it.connectionState in states.toSet() }
        }

    private fun grantBluetoothPermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        ).forEach { permission ->
            if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                automation.grantRuntimePermission(context.packageName, permission)
            }
        }
    }

    private fun forceStopOuraAppIfPresent() {
        val pm = InstrumentationRegistry.getInstrumentation().targetContext.packageManager
        runCatching {
            pm.getPackageInfo("com.ouraring.oura", 0)
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                "am force-stop com.ouraring.oura",
            ).close()
        }
    }
}
