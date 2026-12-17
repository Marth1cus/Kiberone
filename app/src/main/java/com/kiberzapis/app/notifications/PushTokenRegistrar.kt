package com.kiberzapis.app.notifications

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.kiberzapis.app.BuildConfig
import com.kiberzapis.app.data.repository.KiberzapisRepository
import ru.rustore.sdk.core.feature.model.FeatureAvailabilityResult
import ru.rustore.sdk.pushclient.RuStorePushClient
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PushTokenRegistrar @Inject constructor(
    private val repository: KiberzapisRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun registerCurrentToken() {
        if (BuildConfig.RUSTORE_PROJECT_ID.isBlank()) return
        runCatching {
            RuStorePushClient.checkPushAvailability()
                .addOnSuccessListener { result ->
                    when (result) {
                        FeatureAvailabilityResult.Available -> requestToken()
                        is FeatureAvailabilityResult.Unavailable ->
                            if (BuildConfig.DEBUG) Log.w(TAG, "Push-дистрибьютор недоступен: ${result.cause.message}")
                    }
                }
                .addOnFailureListener { if (BuildConfig.DEBUG) Log.w(TAG, "Не удалось проверить доступность push", it) }
        }.onFailure { if (BuildConfig.DEBUG) Log.w(TAG, "RuStore Push ещё не инициализирован", it) }
    }

    fun register(token: String) {
        if (token.isBlank()) return
        scope.launch {
            runCatching { repository.updatePushToken(token) }
                .onFailure { if (BuildConfig.DEBUG) Log.w(TAG, "Push-токен будет отправлен повторно при следующем входе", it) }
        }
    }

    fun refreshAfterDeletedMessages() {
        scope.launch {
            runCatching { repository.refresh() }
                .onFailure { if (BuildConfig.DEBUG) Log.w(TAG, "Не удалось синхронизировать данные после пропущенных push", it) }
        }
    }

    private fun requestToken() {
        RuStorePushClient.getToken()
            .addOnSuccessListener { token -> register(token) }
            .addOnFailureListener { if (BuildConfig.DEBUG) Log.w(TAG, "Не удалось получить push-токен", it) }
    }

    private companion object {
        const val TAG = "KiberzapisPush"
    }
}
