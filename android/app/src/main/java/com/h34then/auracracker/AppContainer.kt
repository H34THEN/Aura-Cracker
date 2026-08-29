package com.h34then.auracracker

import android.content.Context
import androidx.room.Room
import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.remote.ApiClientFactory
import com.h34then.auracracker.data.remote.AuraApiService
import com.h34then.auracracker.data.repository.LocalWriteRepository
import com.h34then.auracracker.data.repository.TodayRepository
import com.h34then.auracracker.data.security.SecureTokenStore
import com.h34then.auracracker.data.sync.ChangeApplier
import com.h34then.auracracker.data.sync.ConflictResolver
import com.h34then.auracracker.data.sync.OutboxManager
import com.h34then.auracracker.data.sync.SyncCoordinator
import com.h34then.auracracker.health.HealthConnectAdapter
import com.h34then.auracracker.ui.theme.ThemePreferences
import com.h34then.auracracker.util.ConnectionDiagnostics
import com.h34then.auracracker.util.ConnectionFailure
import com.h34then.auracracker.data.local.AuraMigrations
import com.h34then.auracracker.ring.RingConnectionRepository
import com.h34then.auracracker.ring.security.RingCredentialStore
import com.h34then.auracracker.util.NetworkMonitor

data class ConnectionTestResult(
    val profileDisplayName: String,
    val authRequired: Boolean?,
)

class AppContainer(context: Context) {
    val tokenStore = SecureTokenStore(context)
    val ringCredentialStore = RingCredentialStore(context)
    val networkMonitor = NetworkMonitor(context)
    val healthConnect = HealthConnectAdapter(context)
    val themePreferences = ThemePreferences(context)

    val database: AuraDatabase = Room.databaseBuilder(
        context,
        AuraDatabase::class.java,
        "aura_cracker.db",
    ).addMigrations(AuraMigrations.MIGRATION_1_2).build()

    private var apiService: AuraApiService? = null

    fun api(): AuraApiService? {
        if (!tokenStore.isConfigured()) return null
        val url = tokenStore.getServerUrl() ?: return null
        if (apiService == null) {
            apiService = ApiClientFactory.create(url) { tokenStore.getApiToken() }
        }
        return apiService
    }

    fun resetApi() {
        apiService = null
    }

    val outboxManager = OutboxManager(database.outboxDao())
    val changeApplier = ChangeApplier(database)
    val conflictResolver = ConflictResolver(database, outboxManager, changeApplier)
    val syncCoordinator = SyncCoordinator(
        db = database,
        apiProvider = { api() },
        outboxManager = outboxManager,
        changeApplier = changeApplier,
        conflictResolver = conflictResolver,
    )
    val todayRepository = TodayRepository(database)
    val localWriteRepository = LocalWriteRepository(database, outboxManager)
    val ringConnectionRepository = RingConnectionRepository(
        context = context,
        database = database,
        credentialStore = ringCredentialStore,
    )

    suspend fun testConnection(serverUrl: String, apiToken: String): Result<ConnectionTestResult> {
        val normalizedUrl = serverUrl.trim().removeSuffix("/")
        ConnectionDiagnostics.validateServerUrl(normalizedUrl).getOrElse { error ->
            return Result.failure(
                ConnectionSetupException(ConnectionDiagnostics.classify(error)),
            )
        }

        var reachedServer = false
        return try {
            val healthApi = ApiClientFactory.createHealthClient(normalizedUrl)
            healthApi.health()
            reachedServer = true
            val api = ApiClientFactory.create(normalizedUrl) { apiToken.trim() }
            val bootstrap = api.bootstrap()
            Result.success(
                ConnectionTestResult(
                    profileDisplayName = bootstrap.profileDisplayName,
                    authRequired = null,
                ),
            )
        } catch (error: Exception) {
            if (!reachedServer) {
                reachedServer = runCatching {
                    ApiClientFactory.createHealthClient(normalizedUrl).health()
                }.isSuccess
            }
            Result.failure(
                ConnectionSetupException(ConnectionDiagnostics.classify(error, reachedServer)),
            )
        }
    }
}

class ConnectionSetupException(val failure: ConnectionFailure) : Exception(failure.userMessage)
