package com.kiberzapis.app.notifications

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class PushDestination(
    val route: String,
    val lessonId: Long? = null,
    val childId: Long? = null,
    val reviewId: Long? = null,
)

@Singleton
class PushNavigationStore @Inject constructor() {
    private val _destination = MutableStateFlow<PushDestination?>(null)
    val destination: StateFlow<PushDestination?> = _destination.asStateFlow()

    fun accept(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "kiberzapis" || uri.encodedAuthority != "notification" || !uri.path.isNullOrEmpty()) return
        val route = uri.getQueryParameter("route")?.takeIf { it in setOf("lessons", "progress", "reviews") } ?: return
        _destination.value = PushDestination(
            route = route,
            lessonId = uri.getQueryParameter("lessonId")?.toLongOrNull()?.takeIf { it > 0 },
            childId = uri.getQueryParameter("childId")?.toLongOrNull()?.takeIf { it > 0 },
            reviewId = uri.getQueryParameter("reviewId")?.toLongOrNull()?.takeIf { it > 0 },
        )
    }

    fun consume() {
        _destination.value = null
    }
}
