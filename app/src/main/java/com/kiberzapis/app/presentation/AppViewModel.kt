package com.kiberzapis.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.kiberzapis.app.data.local.BookingEntity
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.data.local.GradeEntity
import com.kiberzapis.app.data.local.GroupEntity
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.data.local.MaterialEntity
import com.kiberzapis.app.data.local.NotificationSettingsEntity
import com.kiberzapis.app.data.local.ReviewEntity
import com.kiberzapis.app.data.local.TopicEntity
import com.kiberzapis.app.data.local.TransactionEntity
import com.kiberzapis.app.data.local.UserEntity
import com.kiberzapis.app.data.repository.KiberzapisRepository
import com.kiberzapis.app.notifications.PushDestination
import com.kiberzapis.app.notifications.PushNavigationStore
import com.kiberzapis.app.data.remote.ApiException
import com.kiberzapis.app.notifications.PushTokenRegistrar
import javax.inject.Inject

data class AppUiState(
    val initialized: Boolean = false,
    val currentUser: UserEntity? = null,
    val users: List<UserEntity> = emptyList(),
    val children: List<ChildEntity> = emptyList(),
    val lessons: List<LessonEntity> = emptyList(),
    val bookings: List<BookingEntity> = emptyList(),
    val grades: List<GradeEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val reviews: List<ReviewEntity> = emptyList(),
    val topics: List<TopicEntity> = emptyList(),
    val groups: List<GroupEntity> = emptyList(),
    val materials: List<MaterialEntity> = emptyList(),
    val notificationSettings: NotificationSettingsEntity? = null,
    val themeMode: String = "SYSTEM",
    val pushDestination: PushDestination? = null,
    val isOffline: Boolean = false,
    val busy: Boolean = false,
    val termsRequired: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class AppViewModel @Inject constructor(
    private val repository: KiberzapisRepository,
    private val pushTokenRegistrar: PushTokenRegistrar,
    private val pushNavigationStore: PushNavigationStore,
) : ViewModel() {
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()
    private var sessionId: Long? = null

    init {
        viewModelScope.launch {
            launch {
                repository.sessionUserId.collect { id ->
                    sessionId = id
                    _state.update {
                        it.copy(currentUser = if (id == null) null else it.users.firstOrNull { user -> user.userId == id })
                    }
                }
            }
            launch {
                repository.users.collect { users ->
                    _state.update {
                        it.copy(
                            users = users,
                            currentUser = sessionId?.let { id -> users.firstOrNull { user -> user.userId == id } }
                        )
                    }
                }
            }
            launch { repository.children.collect { list -> _state.update { it.copy(children = list) } } }
            launch { repository.lessons.collect { list -> _state.update { it.copy(lessons = list) } } }
            launch { repository.bookings.collect { list -> _state.update { it.copy(bookings = list) } } }
            launch { repository.grades.collect { list -> _state.update { it.copy(grades = list) } } }
            launch { repository.transactions.collect { list -> _state.update { it.copy(transactions = list) } } }
            launch { repository.reviews.collect { list -> _state.update { it.copy(reviews = list) } } }
            launch { repository.topics.collect { list -> _state.update { it.copy(topics = list) } } }
            launch { repository.groups.collect { list -> _state.update { it.copy(groups = list) } } }
            launch { repository.materials.collect { list -> _state.update { it.copy(materials = list) } } }
            launch { repository.notificationSettings.collect { value -> _state.update { it.copy(notificationSettings = value) } } }
            launch { repository.isOffline.collect { value -> _state.update { it.copy(isOffline = value) } } }
            launch { repository.themeMode.collect { value -> _state.update { it.copy(themeMode = value) } } }
            launch { pushNavigationStore.destination.collect { value -> _state.update { it.copy(pushDestination = value) } } }
            _state.update { it.copy(initialized = true) }
            if (repository.sessionUserId.first() != null) {
                repository.refresh()
                pushTokenRegistrar.registerCurrentToken()
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun login(identifier: String, password: String, acceptedTermsVersion: String?) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                repository.login(identifier, password, acceptedTermsVersion).getOrThrow()
                _state.update { it.copy(termsRequired = false, message = "Вход выполнен") }
                pushTokenRegistrar.registerCurrentToken()
            } catch (error: ApiException) {
                if (error.apiCode == "TERMS_REQUIRED") {
                    _state.update { it.copy(termsRequired = true) }
                } else {
                    _state.update { it.copy(termsRequired = false, message = error.message) }
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                _state.update { it.copy(termsRequired = false, message = error.message ?: "Не удалось выполнить вход") }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun dismissTermsPrompt() = _state.update { it.copy(termsRequired = false) }

    fun requestRecoveryCode(email: String, onSuccess: () -> Unit) = recoveryAction(
        successMessage = "Если аккаунт существует, код отправлен на email",
        onSuccess = onSuccess,
    ) { repository.requestPasswordRecovery(email) }

    fun verifyRecoveryCode(email: String, code: String, onSuccess: (String) -> Unit) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            runCatching { repository.verifyPasswordRecovery(email, code) }
                .onSuccess { token ->
                    _state.update { it.copy(message = "Код подтверждён") }
                    onSuccess(token)
                }
                .onFailure { error -> _state.update { it.copy(message = error.message ?: "Не удалось подтвердить код") } }
            _state.update { it.copy(busy = false) }
        }
    }

    fun completeRecovery(resetToken: String, password: String, onSuccess: () -> Unit) = recoveryAction(
        successMessage = "Пароль изменён. Войдите с новым паролем",
        onSuccess = onSuccess,
    ) { repository.completePasswordRecovery(resetToken, password) }

    fun refresh() = action("Данные обновлены") {
        repository.refresh().getOrThrow()
    }

    fun logout() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                val revoked = repository.logout()
                pushNavigationStore.consume()
                sessionId = null
                _state.update { current ->
                    AppUiState(
                        initialized = true,
                        themeMode = current.themeMode,
                        message = if (revoked) {
                            "Вы вышли из аккаунта"
                        } else {
                            "Вы вышли на этом устройстве. Сервер не подтвердил завершение сессии."
                        },
                    )
                }
            } catch (error: Throwable) {
                _state.update { it.copy(message = error.message ?: "Не удалось завершить выход") }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun saveChild(child: ChildEntity) = action("Данные ребёнка сохранены") {
        repository.saveChild(child)
    }

    fun deleteChild(child: ChildEntity) = action("Ребёнок удалён") {
        repository.deleteChild(child)
    }

    fun bookLesson(lessonId: Long, childId: Long, parentId: Long) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            repository.bookLesson(lessonId, childId, parentId)
                .onSuccess { status ->
                    val text = if (status == BookingStatus.ACTIVE) {
                        "Ребёнок записан на занятие"
                    } else {
                        "Свободных мест нет — ребёнок добавлен в лист ожидания"
                    }
                    _state.update { it.copy(message = text) }
                }
                .onFailure { error -> _state.update { it.copy(message = error.message ?: "Не удалось записаться") } }
            _state.update { it.copy(busy = false) }
        }
    }

    fun bookLessonByManager(lessonId: Long, childId: Long) {
        val child = state.value.children.firstOrNull { it.childId == childId }
        if (child == null) {
            _state.update { it.copy(message = "Профиль ребёнка не найден") }
        } else {
            bookLesson(lessonId, childId, child.parentId)
        }
    }

    fun cancelBooking(bookingId: Long, requesterId: Long) = action("Запись отменена") {
        repository.cancelBooking(bookingId, requesterId).getOrThrow()
    }

    fun saveGrade(grade: GradeEntity) = action("Оценка и посещаемость сохранены") {
        repository.saveGrade(grade)
    }

    fun addCyberons(childId: Long, amount: Int, reason: String) = action(
        if (amount > 0) "Кибероны начислены" else "Кибероны списаны"
    ) {
        repository.addCyberons(childId, amount, reason)
    }

    fun saveReview(review: ReviewEntity) = action("Отзыв опубликован") {
        repository.saveReview(review)
    }

    fun replyToReview(review: ReviewEntity, reply: String) = action("Ответ отправлен") {
        repository.replyToReview(review, reply)
    }

    fun deleteReview(review: ReviewEntity) = action("Отзыв удалён") {
        repository.deleteReview(review)
    }

    fun updateProfile(user: UserEntity, currentPassword: String, newPassword: String) = action(
        if (newPassword.isBlank()) "Профиль обновлён" else "Пароль изменён. Войдите с новым паролем"
    ) {
        repository.updateProfile(user, currentPassword, newPassword)
    }

    fun saveUser(user: UserEntity, password: String) = action("Пользователь сохранён") {
        repository.saveUser(user, password)
    }

    fun deleteUser(user: UserEntity) = action("Пользователь удалён") {
        repository.deleteUser(user)
    }

    fun saveLesson(lesson: LessonEntity) = action("Занятие сохранено") {
        repository.saveLesson(lesson)
    }

    fun deleteLesson(lesson: LessonEntity) = action("Занятие удалено") {
        repository.deleteLesson(lesson)
    }

    fun setLessonCancelled(lesson: LessonEntity, cancelled: Boolean) = action(
        if (cancelled) "Занятие отменено" else "Занятие восстановлено"
    ) {
        repository.setLessonCancelled(lesson, cancelled)
    }

    fun saveTopic(topic: TopicEntity) = action("Тема сохранена") {
        repository.saveTopic(topic)
    }

    fun deleteTopic(topic: TopicEntity) = action("Тема удалена") {
        repository.deleteTopic(topic)
    }

    fun saveGroup(group: GroupEntity) = action("Группа сохранена") {
        repository.saveGroup(group)
    }

    fun deleteGroup(group: GroupEntity) = action("Группа удалена") {
        repository.deleteGroup(group)
    }

    fun saveMaterial(material: MaterialEntity) = action("Методичка сохранена") {
        repository.saveMaterial(material)
    }

    fun deleteMaterial(material: MaterialEntity) = action("Методичка удалена") {
        repository.deleteMaterial(material)
    }

    fun saveNotificationSettings(settings: NotificationSettingsEntity) = action("Настройки уведомлений сохранены") {
        repository.saveNotificationSettings(settings)
    }

    fun consumePushDestination() = pushNavigationStore.consume()

    fun setThemeMode(value: String) {
        viewModelScope.launch {
            runCatching { repository.saveThemeMode(value) }
                .onFailure { _state.update { it.copy(message = "Не удалось сохранить тему") } }
        }
    }

    private fun recoveryAction(successMessage: String, onSuccess: () -> Unit, block: suspend () -> Any?) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            runCatching { block() }
                .onSuccess {
                    _state.update { state -> state.copy(message = successMessage) }
                    onSuccess()
                }
                .onFailure { error -> _state.update { it.copy(message = error.message ?: "Операция не выполнена") } }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun action(successMessage: String, block: suspend () -> Any?) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            runCatching { block() }
                .onSuccess { _state.update { it.copy(message = successMessage) } }
                .onFailure { error -> _state.update { it.copy(message = error.message ?: "Произошла ошибка") } }
            _state.update { it.copy(busy = false) }
        }
    }
}
