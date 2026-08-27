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
import com.h34then.auracracker.util.NetworkMonitor

class AppContainer(context: Context) {
    val tokenStore = SecureTokenStore(context)
    val networkMonitor = NetworkMonitor(context)
    val healthConnect = HealthConnectAdapter(context)
    val themePreferences = ThemePreferences(context)

    val database: AuraDatabase = Room.databaseBuilder(
        context,
        AuraDatabase::class.java,
        "aura_cracker.db",
    ).fallbackToDestructiveMigration().build()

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

    suspend fun testConnection(serverUrl: String, apiToken: String): Result<String> = runCatching {
        val api = ApiClientFactory.create(serverUrl) { apiToken }
        val bootstrap = api.bootstrap()
        bootstrap.profileDisplayName
    }
}
