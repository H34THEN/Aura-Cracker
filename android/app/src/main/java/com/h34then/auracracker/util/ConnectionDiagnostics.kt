package com.h34then.auracracker.util

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException
import retrofit2.HttpException
import javax.net.ssl.SSLException

enum class ConnectionFailureKind {
    MALFORMED_URL,
    HOST_UNREACHABLE,
    AUTHENTICATION,
    BOOTSTRAP_FAILED,
    TIMEOUT,
    UNKNOWN,
}

data class ConnectionFailure(
    val kind: ConnectionFailureKind,
    val userMessage: String,
)

object ConnectionDiagnostics {
    fun validateServerUrl(raw: String): Result<URI> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotBlank()) { "Server URL is required." }
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Server URL must include http:// or https://."
        }
        val uri = URI(trimmed)
        require(!uri.host.isNullOrBlank()) { "Server URL must include a host." }
        uri
    }

    fun classify(error: Throwable, reachedServer: Boolean = false): ConnectionFailure {
        val root = generateSequence(error as Throwable?) { it.cause }.last()
        val message = root.message.orEmpty()

        when (root) {
            is IllegalArgumentException -> {
                if (message.contains("http", ignoreCase = true) || message.contains("host", ignoreCase = true)) {
                    return ConnectionFailure(
                        ConnectionFailureKind.MALFORMED_URL,
                        root.message ?: "Server URL is not valid.",
                    )
                }
            }
            is UnknownHostException -> return ConnectionFailure(
                ConnectionFailureKind.HOST_UNREACHABLE,
                "Host could not be resolved. Check the URL and network.",
            )
            is ConnectException -> return ConnectionFailure(
                ConnectionFailureKind.HOST_UNREACHABLE,
                "Could not connect to the server. Check the URL, port, and adb reverse if using USB.",
            )
            is SocketTimeoutException, is TimeoutException -> return ConnectionFailure(
                ConnectionFailureKind.TIMEOUT,
                "Connection timed out. Verify the server is running and reachable.",
            )
            is SSLException -> return ConnectionFailure(
                ConnectionFailureKind.HOST_UNREACHABLE,
                "Secure connection failed. Check HTTPS configuration and certificates.",
            )
            is HttpException -> {
                return when (root.code()) {
                    401, 403 -> ConnectionFailure(
                        ConnectionFailureKind.AUTHENTICATION,
                        "Authentication failed. Check the API token.",
                    )
                    503 -> ConnectionFailure(
                        ConnectionFailureKind.AUTHENTICATION,
                        "Server authentication is not configured.",
                    )
                    else -> if (reachedServer) {
                        ConnectionFailure(
                            ConnectionFailureKind.BOOTSTRAP_FAILED,
                            "Server responded but bootstrap failed (HTTP ${root.code()}).",
                        )
                    } else {
                        ConnectionFailure(
                            ConnectionFailureKind.HOST_UNREACHABLE,
                            "Server returned HTTP ${root.code()}.",
                        )
                    }
                }
            }
        }

        if (reachedServer) {
            return ConnectionFailure(
                ConnectionFailureKind.BOOTSTRAP_FAILED,
                "Server reachable but bootstrap failed.",
            )
        }

        return ConnectionFailure(
            ConnectionFailureKind.UNKNOWN,
            root.message?.takeIf { it.isNotBlank() } ?: "Connection failed.",
        )
    }
}
