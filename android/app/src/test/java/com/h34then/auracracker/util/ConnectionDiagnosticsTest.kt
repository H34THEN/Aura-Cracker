package com.h34then.auracracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.UnknownHostException
import retrofit2.HttpException
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

class ConnectionDiagnosticsTest {
    @Test
    fun validateServerUrl_rejectsMissingScheme() {
        val result = ConnectionDiagnostics.validateServerUrl("127.0.0.1:8000")
        assertTrue(result.isFailure)
        val failure = ConnectionDiagnostics.classify(result.exceptionOrNull()!!)
        assertEquals(ConnectionFailureKind.MALFORMED_URL, failure.kind)
    }

    @Test
    fun validateServerUrl_acceptsLoopbackUrl() {
        val result = ConnectionDiagnostics.validateServerUrl("http://127.0.0.1:8000")
        assertTrue(result.isSuccess)
    }

    @Test
    fun validateServerUrl_acceptsEmulatorAlias() {
        val result = ConnectionDiagnostics.validateServerUrl("http://10.0.2.2:8000")
        assertTrue(result.isSuccess)
    }

    @Test
    fun classify_unknownHostIsUnreachable() {
        val failure = ConnectionDiagnostics.classify(UnknownHostException("10.0.2.2"))
        assertEquals(ConnectionFailureKind.HOST_UNREACHABLE, failure.kind)
    }

    @Test
    fun classify_connectExceptionIsUnreachable() {
        val failure = ConnectionDiagnostics.classify(ConnectException("Connection refused"))
        assertEquals(ConnectionFailureKind.HOST_UNREACHABLE, failure.kind)
    }

    @Test
    fun classify_http401IsAuthentication() {
        val response = Response.error<String>(
            401,
            "Unauthorized".toResponseBody(null),
        )
        val failure = ConnectionDiagnostics.classify(HttpException(response), reachedServer = true)
        assertEquals(ConnectionFailureKind.AUTHENTICATION, failure.kind)
    }

    @Test
    fun classify_http500AfterHealthIsBootstrapFailure() {
        val response = Response.error<String>(
            500,
            "Server error".toResponseBody(null),
        )
        val failure = ConnectionDiagnostics.classify(HttpException(response), reachedServer = true)
        assertEquals(ConnectionFailureKind.BOOTSTRAP_FAILED, failure.kind)
    }
}
