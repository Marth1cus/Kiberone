package com.kiberzapis.app.di

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import com.kiberzapis.app.BuildConfig
import com.kiberzapis.app.data.local.AccessCredentials
import com.kiberzapis.app.data.local.SessionManager
import com.kiberzapis.app.data.remote.AuthApi
import com.kiberzapis.app.data.remote.KiberzapisApi
import com.kiberzapis.app.data.remote.RefreshRequest
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideAuthApi(json: Json): AuthApi = Retrofit.Builder()
        .baseUrl(BuildConfig.SERVER_URL)
        .client(baseClient())
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideApi(sessionManager: SessionManager, authApi: AuthApi, json: Json): KiberzapisApi {
        val authenticator = TokenAuthenticator(sessionManager, authApi)
        val client = baseClient().newBuilder()
            .addInterceptor { chain ->
                val credentials = runBlocking { sessionManager.accessCredentials() }
                val request = if (credentials == null) {
                    chain.request()
                } else {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer ${credentials.token}")
                        .tag(AccessCredentials::class.java, credentials)
                        .build()
                }
                chain.proceed(request)
            }
            .authenticator(authenticator)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.SERVER_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(KiberzapisApi::class.java)
    }

    private fun baseClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.BASIC
                else
                    HttpLoggingInterceptor.Level.NONE
                redactHeader("Authorization")
            }
        )
        .build()
}

private class TokenAuthenticator(
    private val sessionManager: SessionManager,
    private val authApi: AuthApi
) : Authenticator {
    private val refreshMutex = Mutex()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null
        val previous = response.request.tag(AccessCredentials::class.java) ?: return null
        val newToken = runBlocking {
            refreshMutex.withLock {
                val current = sessionManager.accessCredentials()
                when {
                    current == null || current.generation != previous.generation -> null
                    current.token != previous.token -> current.token
                    else -> refreshTokens(current.generation)
                }
            }
        }
        return newToken?.let {
            response.request.newBuilder().header("Authorization", "Bearer $it").build()
        }
    }

    private suspend fun refreshTokens(generation: String): String? {
        val refreshToken = sessionManager.refreshToken(generation) ?: return null
        return try {
            val auth = authApi.refresh(RefreshRequest(refreshToken))
            auth.accessToken.takeIf { sessionManager.replaceTokens(generation, it, auth.refreshToken) }
        } catch (error: HttpException) {
            if (error.code() in listOf(400, 401, 403)) sessionManager.clear(generation)
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
