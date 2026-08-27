package com.h34then.auracracker.data.remote

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface AuraApiService {
    @GET("api/v1/health")
    suspend fun health(): HealthResponse

    @GET("api/v1/sync/bootstrap")
    suspend fun bootstrap(): SyncBootstrapResponse

    @GET("api/v1/sync/status")
    suspend fun status(): SyncStatusResponse

    @POST("api/v1/sync/pull")
    suspend fun pull(@Body request: SyncPullRequest): SyncPullResponse

    @POST("api/v1/sync/push")
    suspend fun push(@Body request: SyncPushRequest): SyncPushResponse

    @GET("api/v1/daily/{date}")
    suspend fun dailySummary(@Path("date") date: String): DailySummaryResponse

    @GET("api/v1/profiles/primary")
    suspend fun primaryProfile(): ProfileResponse
}

class AuthInterceptor(private val tokenProvider: () -> String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain) = chain.proceed(
        chain.request().newBuilder().apply {
            tokenProvider()?.let { token ->
                header("Authorization", "Bearer $token")
            }
        }.build(),
    )
}

object ApiClientFactory {
    fun create(baseUrl: String, tokenProvider: () -> String?): AuraApiService =
        buildRetrofit(baseUrl, tokenProvider).create(AuraApiService::class.java)

    /** Health probe without bearer token injection. */
    fun createHealthClient(baseUrl: String): AuraApiService =
        buildRetrofit(baseUrl, tokenProvider = { null }).create(AuraApiService::class.java)

    private fun buildRetrofit(baseUrl: String, tokenProvider: () -> String?): Retrofit {
        val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(normalizedBase)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(com.h34then.auracracker.util.JsonCodec.moshi))
            .build()
    }
}
