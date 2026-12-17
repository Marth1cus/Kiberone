package com.kiberzapis.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.util.Log
import dagger.hilt.android.HiltAndroidApp
import ru.rustore.sdk.pushclient.RuStorePushClient
import ru.rustore.sdk.pushclient.common.logger.DefaultLogger
import ru.rustore.sdk.pushclient.common.logger.Logger

@HiltAndroidApp
class KiberzapisApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        if (BuildConfig.RUSTORE_PROJECT_ID.isBlank()) {
            Log.i(TAG, "RuStore Push выключен: не задан RUSTORE_PROJECT_ID")
            return
        }
        runCatching {
            RuStorePushClient.init(
                application = this,
                projectId = BuildConfig.RUSTORE_PROJECT_ID,
                logger = if (BuildConfig.DEBUG) DefaultLogger(TAG) else SilentPushLogger,
                testModeEnabled = BuildConfig.RUSTORE_PUSH_TEST_MODE,
            )
        }.onSuccess {
            Log.i(TAG, "RuStore Push инициализирован (testMode=${BuildConfig.RUSTORE_PUSH_TEST_MODE})")
        }.onFailure {
            if (BuildConfig.DEBUG) Log.e(TAG, "Ошибка инициализации RuStore Push", it)
        }
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        listOf(
            Triple(CHANNEL_LESSONS, "Занятия", "Записи, изменения расписания и напоминания"),
            Triple(CHANNEL_CYBERONS, "Кибероны", "Начисления и списания киберонов"),
            Triple(CHANNEL_REVIEWS, "Отзывы", "Ответы преподавателей на отзывы"),
        ).forEach { (id, name, description) ->
            val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                this.description = description
            }
            manager.createNotificationChannel(channel)
        }
    }

    internal companion object {
        const val CHANNEL_LESSONS = "lessons"
        const val CHANNEL_CYBERONS = "cyberons"
        const val CHANNEL_REVIEWS = "reviews"
        private const val TAG = "KiberzapisPush"
    }
}

private object SilentPushLogger : Logger {
    override fun verbose(message: String, throwable: Throwable?) = Unit
    override fun debug(message: String, throwable: Throwable?) = Unit
    override fun info(message: String, throwable: Throwable?) = Unit
    override fun warn(message: String, throwable: Throwable?) = Unit
    override fun error(message: String, throwable: Throwable?) = Unit
    override fun createLogger(tag: String): Logger = this
}
