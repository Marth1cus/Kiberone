package com.kiberzapis.app.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import com.kiberzapis.app.BuildConfig
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kiberzapis.app.KiberzapisApplication.Companion.CHANNEL_CYBERONS
import com.kiberzapis.app.KiberzapisApplication.Companion.CHANNEL_LESSONS
import com.kiberzapis.app.KiberzapisApplication.Companion.CHANNEL_REVIEWS
import com.kiberzapis.app.MainActivity
import com.kiberzapis.app.R
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import ru.rustore.sdk.pushclient.messaging.exception.RuStorePushClientException
import ru.rustore.sdk.pushclient.messaging.model.RemoteMessage
import ru.rustore.sdk.pushclient.messaging.service.RuStoreMessagingService
import java.util.UUID

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MessagingServiceEntryPoint {
    fun tokenRegistrar(): PushTokenRegistrar
}

class KiberzapisMessagingService : RuStoreMessagingService() {
    private val tokenRegistrar by lazy {
        EntryPointAccessors.fromApplication(applicationContext, MessagingServiceEntryPoint::class.java).tokenRegistrar()
    }

    override fun onNewToken(token: String) {
        tokenRegistrar.register(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val sdkNotification = message.notification
        if (BuildConfig.DEBUG) Log.d(TAG, "Получен push: id=${message.messageId}, показ через SDK=${sdkNotification != null}")
        val data = message.data
        val channelId = if (sdkNotification != null) {
            sdkNotification.channelId?.takeIf { it.isNotBlank() } ?: CHANNEL_LESSONS
        } else {
            when (data["channel"]) {
                CHANNEL_LESSONS -> CHANNEL_LESSONS
                CHANNEL_CYBERONS -> CHANNEL_CYBERONS
                CHANNEL_REVIEWS -> CHANNEL_REVIEWS
                else -> {
                    Log.w(TAG, "Пропущен data-push без поддерживаемого канала")
                    return
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "Показ push недоступен: требуется POST_NOTIFICATIONS")
            return
        }

        // minSdk 26: для системного показа канал должен существовать.
        val manager = getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "Уведомления приложения отключены")
            return
        }
        val channel = manager.getNotificationChannel(channelId)
        if (channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) {
            Log.w(TAG, "Канал $channelId отсутствует или отключён")
            return
        }

        // При наличии notification SDK сам публикует его. Иначе публикуем data-push здесь.
        if (sdkNotification != null) return

        val title = data["title"]
        val body = data["body"]
        if (title.isNullOrBlank() || body.isNullOrBlank()) {
            Log.w(TAG, "Пропущен data-push без заголовка или текста")
            return
        }

        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val route = data["route"]
        if (route == "lessons" || route == "progress" || route == "reviews") {
            val uri = Uri.Builder()
                .scheme("kiberzapis")
                .authority("notification")
                .appendQueryParameter("route", route)
            for (key in listOf("lessonId", "childId", "reviewId")) {
                data[key]?.let { uri.appendQueryParameter(key, it) }
            }
            intent.action = Intent.ACTION_VIEW
            intent.data = uri.build()
        } else {
            intent.action = Intent.ACTION_MAIN
        }

        val contentIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(message.messageId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(), 0, notification)
        if (BuildConfig.DEBUG) Log.d(TAG, "Уведомление передано Android: канал $channelId")
    }

    override fun onDeletedMessages() {
        Log.w(TAG, "RuStore сообщил о пропущенных push")
        tokenRegistrar.refreshAfterDeletedMessages()
    }

    override fun onError(errors: List<RuStorePushClientException>) {
        if (BuildConfig.DEBUG) {
            errors.forEach { Log.w(TAG, "RuStore Push: ${it.javaClass.simpleName}", it) }
        }
    }

    private companion object {
        const val TAG = "KiberzapisPush"
    }
}
