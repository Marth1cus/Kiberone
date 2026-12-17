package com.kiberzapis.app.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.data.local.GradeEntity
import com.kiberzapis.app.data.local.GroupEntity
import com.kiberzapis.app.data.local.KiberzapisDao
import com.kiberzapis.app.data.local.KiberzapisDatabase
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.data.local.MaterialEntity
import com.kiberzapis.app.data.local.NotificationSettingsEntity
import com.kiberzapis.app.data.local.ReviewEntity
import com.kiberzapis.app.data.local.Role
import com.kiberzapis.app.data.local.SessionManager
import com.kiberzapis.app.data.local.TopicEntity
import com.kiberzapis.app.data.local.UserEntity
import com.kiberzapis.app.data.remote.AuthApi
import com.kiberzapis.app.data.remote.BookingRequest
import com.kiberzapis.app.data.remote.BootstrapResponse
import com.kiberzapis.app.data.remote.CompleteRecoveryRequest
import com.kiberzapis.app.data.remote.CreateChildRequest
import com.kiberzapis.app.data.remote.CreateGroupRequest
import com.kiberzapis.app.data.remote.CreateLessonRequest
import com.kiberzapis.app.data.remote.CreateMaterialRequest
import com.kiberzapis.app.data.remote.CreateTopicRequest
import com.kiberzapis.app.data.remote.CreateUserRequest
import com.kiberzapis.app.data.remote.GradeRequest
import com.kiberzapis.app.data.remote.KiberzapisApi
import com.kiberzapis.app.data.remote.LoginRequest
import com.kiberzapis.app.data.remote.NotificationSettingsDto
import com.kiberzapis.app.data.remote.PasswordRecoveryRequest
import com.kiberzapis.app.data.remote.PushTokenRequest
import com.kiberzapis.app.data.remote.RecoveryAcceptedResponse
import com.kiberzapis.app.data.remote.ReplyRequest
import com.kiberzapis.app.data.remote.ReviewRequest
import com.kiberzapis.app.data.remote.TransactionRequest
import com.kiberzapis.app.data.remote.UpdateChildRequest
import com.kiberzapis.app.data.remote.UpdateGroupRequest
import com.kiberzapis.app.data.remote.UpdateLessonRequest
import com.kiberzapis.app.data.remote.UpdateMaterialRequest
import com.kiberzapis.app.data.remote.UpdateProfileRequest
import com.kiberzapis.app.data.remote.UpdateReviewRequest
import com.kiberzapis.app.data.remote.UpdateTopicRequest
import com.kiberzapis.app.data.remote.UpdateUserRequest
import com.kiberzapis.app.data.remote.VerifyRecoveryCodeRequest
import com.kiberzapis.app.data.remote.apiRequest
import com.kiberzapis.app.domain.ChildProfilePolicy
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class KiberzapisRepository @Inject constructor(
    private val database: KiberzapisDatabase,
    private val dao: KiberzapisDao,
    private val sessionManager: SessionManager,
    private val api: KiberzapisApi,
    private val authApi: AuthApi
) {
    val users = dao.observeUsers()
    val children = dao.observeChildren()
    val lessons = dao.observeLessons()
    val bookings = dao.observeBookings()
    val grades = dao.observeGrades()
    val transactions = dao.observeTransactions()
    val reviews = dao.observeReviews()
    val topics = dao.observeTopics()
    val groups = dao.observeGroups()
    val materials = dao.observeMaterials()
    val sessionUserId: Flow<Long?> = sessionManager.userId
    val themeMode: Flow<String> = sessionManager.themeMode
    val notificationSettings: Flow<NotificationSettingsEntity?> = sessionUserId.flatMapLatest { id ->
        if (id == null) flowOf(null) else dao.observeNotificationSettings(id)
    }

    private val syncMutex = Mutex()
    private val _isOffline = MutableStateFlow(false)
    val isOffline = _isOffline.asStateFlow()

    suspend fun login(identifier: String, password: String, acceptedTermsVersion: String? = null): Result<UserEntity> = runCatching {
        require(identifier.isNotBlank()) { "Введите email или телефон" }
        require(password.isNotBlank()) { "Введите пароль" }
        val auth = apiRequest { authApi.login(LoginRequest(identifier.trim(), password, acceptedTermsVersion)) }
        clearCache()
        sessionManager.saveTokens(auth.user.id, auth.accessToken, auth.refreshToken)
        dao.cacheUsers(listOf(auth.user.toEntity()))
        try {
            synchronize().getOrThrow()
        } catch (error: Throwable) {
            sessionManager.clear()
            clearCache()
            throw error
        }
        dao.getUser(auth.user.id) ?: error("Профиль не найден в ответе сервера")
    }

    suspend fun requestPasswordRecovery(email: String): RecoveryAcceptedResponse {
        val value = email.trim()
        require(EMAIL_REGEX.matches(value)) { "Введите корректный email" }
        return apiRequest { authApi.requestRecovery(PasswordRecoveryRequest(value)) }
    }

    suspend fun verifyPasswordRecovery(email: String, code: String): String {
        val value = code.filter(Char::isDigit)
        require(value.length == 6) { "Введите шестизначный код из письма" }
        return apiRequest {
            authApi.verifyRecovery(VerifyRecoveryCodeRequest(email.trim(), value))
        }.resetToken
    }

    suspend fun completePasswordRecovery(resetToken: String, newPassword: String): RecoveryAcceptedResponse {
        require(resetToken.isNotBlank()) { "Запросите и подтвердите новый код" }
        require(newPassword.length in 8..128) { "Пароль должен содержать от 8 до 128 символов" }
        return apiRequest {
            authApi.resetPassword(CompleteRecoveryRequest(resetToken, newPassword))
        }
    }

    suspend fun refresh(): Result<Unit> {
        if (sessionManager.refreshToken() == null) return Result.success(Unit)
        return synchronize()
    }

    private suspend fun synchronize(): Result<Unit> = runCatching {
        syncMutex.withLock {
            if (sessionManager.refreshToken() == null) return@withLock
            val snapshot = apiRequest { api.bootstrap() }
            if (sessionManager.refreshToken() != null) {
                replaceCache(snapshot)
                _isOffline.value = false
            }
        }
    }.onFailure { _isOffline.value = true }

    suspend fun logout(): Boolean = syncMutex.withLock {
        val revoked = runCatching { apiRequest { api.logout() } }.isSuccess
        sessionManager.clear()
        clearCache()
        _isOffline.value = false
        revoked
    }

    suspend fun saveChild(child: ChildEntity): Long {
        val user = currentUser()
        val fullName = child.name.trim()
        require(fullName.length >= 2) { "Введите ФИО ребёнка" }
        val birthDate = ChildProfilePolicy.toIsoDate(child.birthDate)
            ?: throw IllegalArgumentException("Введите дату рождения в формате ДД.ММ.ГГГГ")
        val isManager = user.role == Role.MANAGER
        val groupId = if (isManager) child.groupId ?: findGroupId(child.groupName) else null
        val result = if (child.childId == 0L) {
            apiRequest {
                api.createChild(
                    CreateChildRequest(
                        parentId = if (isManager) child.parentId else null,
                        fullName = fullName,
                        birthDate = birthDate,
                        groupId = groupId,
                        notes = child.notes.trim()
                    )
                )
            }
        } else {
            apiRequest {
                api.updateChild(
                    child.childId,
                    UpdateChildRequest(
                        parentId = if (isManager) child.parentId else null,
                        fullName = fullName,
                        birthDate = birthDate,
                        groupId = groupId,
                        notes = child.notes.trim()
                    )
                )
            }
        }
        syncAfterMutation()
        return result.id
    }

    suspend fun deleteChild(child: ChildEntity) {
        apiRequest { api.deleteChild(child.childId) }
        syncAfterMutation()
    }

    suspend fun bookLesson(lessonId: Long, childId: Long, parentId: Long): Result<BookingStatus> = runCatching {
        parentId // Сервер определяет владельца по access-токену; клиент не задаёт статус.
        val booking = apiRequest { api.book(BookingRequest(lessonId, childId)) }
        syncAfterMutation()
        BookingStatus.entries.firstOrNull { it.name == booking.status }
            ?: error("Сервер вернул неизвестный статус записи")
    }

    suspend fun cancelBooking(bookingId: Long, requesterId: Long): Result<Unit> = runCatching {
        requesterId // Права и срок отмены проверяет сервер.
        apiRequest { api.cancelBooking(bookingId) }
        syncAfterMutation()
    }

    suspend fun saveGrade(grade: GradeEntity) {
        val score = grade.score.takeIf { grade.attended }
        require(score == null || score in 1..5) { "Оценка должна быть от 1 до 5" }
        apiRequest {
            api.saveGrade(
                lessonId = grade.lessonId,
                childId = grade.childId,
                request = GradeRequest(grade.attended, score, grade.comment.trim())
            )
        }
        syncAfterMutation()
    }

    suspend fun addCyberons(childId: Long, amount: Int, reason: String) {
        require(amount != 0) { "Сумма не может быть нулевой" }
        require(reason.isNotBlank()) { "Укажите причину" }
        apiRequest {
            api.addTransaction(
                childId,
                TransactionRequest(amount, reason.trim(), UUID.randomUUID().toString())
            )
        }
        syncAfterMutation()
    }

    suspend fun saveReview(review: ReviewEntity) {
        require(review.rating in 1..5) { "Поставьте оценку от 1 до 5" }
        require(review.text.trim().length in 10..500) { "Отзыв должен содержать от 10 до 500 символов" }
        if (review.reviewId == 0L) {
            apiRequest { api.createReview(review.teacherId, ReviewRequest(review.rating, review.text.trim())) }
        } else {
            apiRequest { api.updateReview(review.reviewId, UpdateReviewRequest(review.rating, review.text.trim())) }
        }
        syncAfterMutation()
    }

    suspend fun replyToReview(review: ReviewEntity, reply: String) {
        require(reply.trim().length in 3..500) { "Ответ должен содержать от 3 до 500 символов" }
        apiRequest { api.replyToReview(review.reviewId, ReplyRequest(reply.trim())) }
        syncAfterMutation()
    }

    suspend fun deleteReview(review: ReviewEntity) {
        apiRequest { api.deleteReview(review.reviewId) }
        syncAfterMutation()
    }

    suspend fun updateProfile(user: UserEntity, currentPassword: String? = null, newPassword: String? = null) {
        require(user.name.trim().length >= 2) { "Введите ФИО" }
        require(newPassword.isNullOrBlank() || newPassword.length in 8..128) { "Новый пароль должен содержать от 8 до 128 символов" }
        require(newPassword.isNullOrBlank() || !currentPassword.isNullOrBlank()) { "Введите текущий пароль" }
        apiRequest {
            api.updateProfile(
                UpdateProfileRequest(
                    fullName = user.name.trim(),
                    phone = user.phone.trim(),
                    currentPassword = currentPassword?.takeIf { !newPassword.isNullOrBlank() },
                    newPassword = newPassword?.takeIf(String::isNotBlank),
                    bio = user.bio.trim(),
                    experience = user.experience.trim(),
                    wishes = user.wishes.trim()
                )
            )
        }
        if (!newPassword.isNullOrBlank()) {
            sessionManager.clear()
            clearCache()
        } else {
            syncAfterMutation()
        }
    }

    suspend fun saveUser(user: UserEntity, password: String): Long {
        require(user.name.trim().length >= 2) { "Введите ФИО" }
        require(user.email.isNotBlank() || user.phone.isNotBlank()) { "Укажите email или телефон" }
        val isSelf = user.userId != 0L && user.userId == sessionUserId.first()
        val result = if (user.userId == 0L) {
            require(password.length in 8..128) { "Пароль должен содержать от 8 до 128 символов" }
            apiRequest {
                api.createUser(
                    CreateUserRequest(
                        email = user.email.trim().ifBlank { null },
                        phone = user.phone.trim().ifBlank { null },
                        password = password,
                        fullName = user.name.trim(),
                        role = user.role.name,
                        bio = user.bio.trim(),
                        experience = user.experience.trim(),
                        wishes = user.wishes.trim()
                    )
                )
            }
        } else {
            require(password.isBlank() || password.length in 8..128) { "Новый пароль должен содержать от 8 до 128 символов" }
            apiRequest {
                api.updateUser(
                    user.userId,
                    UpdateUserRequest(
                        email = user.email.trim(),
                        phone = user.phone.trim(),
                        fullName = user.name.trim(),
                        role = if (isSelf) null else user.role.name,
                        status = if (isSelf) null else if (user.active) "ACTIVE" else "BLOCKED",
                        newPassword = if (isSelf) null else password.ifBlank { null },
                        bio = user.bio.trim(),
                        experience = user.experience.trim(),
                        wishes = user.wishes.trim()
                    )
                )
            }
        }
        syncAfterMutation()
        return result.id
    }

    suspend fun deleteUser(user: UserEntity) {
        apiRequest { api.deleteUser(user.userId) }
        syncAfterMutation()
    }

    suspend fun saveLesson(lesson: LessonEntity): Long {
        val groupId = lesson.groupId.takeIf { it > 0 } ?: findGroupId(lesson.groupName)
            ?: throw IllegalArgumentException("Выберите группу")
        require(lesson.topicId > 0) { "Выберите тему из справочника" }
        require(lesson.capacity > 0) { "Вместимость должна быть больше нуля" }
        val start = lessonInstant(lesson.date, lesson.startTime)
        val end = lessonInstant(lesson.date, lesson.endTime)
        require(java.time.Instant.parse(end).isAfter(java.time.Instant.parse(start))) { "Время окончания должно быть позже начала" }
        val result = if (lesson.lessonId == 0L) {
            apiRequest {
                api.createLesson(
                    CreateLessonRequest(groupId, lesson.teacherId, lesson.topicId, start, end, lesson.room, lesson.capacity)
                )
            }
        } else {
            apiRequest {
                api.updateLesson(
                    lesson.lessonId,
                    UpdateLessonRequest(
                        groupId = groupId,
                        teacherId = lesson.teacherId,
                        topicId = lesson.topicId,
                        startsAt = start,
                        endsAt = end,
                        room = lesson.room,
                        capacity = lesson.capacity
                    )
                )
            }
        }
        syncAfterMutation()
        return result.id
    }

    suspend fun deleteLesson(lesson: LessonEntity) {
        apiRequest { api.deleteLesson(lesson.lessonId) }
        syncAfterMutation()
    }

    suspend fun setLessonCancelled(lesson: LessonEntity, cancelled: Boolean) {
        apiRequest {
            api.updateLesson(lesson.lessonId, UpdateLessonRequest(status = if (cancelled) "CANCELLED" else "SCHEDULED"))
        }
        syncAfterMutation()
    }

    suspend fun saveTopic(topic: TopicEntity): Long {
        require(topic.title.isNotBlank()) { "Введите название темы" }
        require(topic.module.isNotBlank()) { "Введите модуль" }
        val result = if (topic.topicId == 0L) {
            apiRequest { api.createTopic(CreateTopicRequest(topic.title.trim(), topic.module.trim(), topic.description.trim())) }
        } else {
            apiRequest {
                api.updateTopic(topic.topicId, UpdateTopicRequest(topic.title.trim(), topic.module.trim(), topic.description.trim()))
            }
        }
        syncAfterMutation()
        return result.id
    }

    suspend fun deleteTopic(topic: TopicEntity) {
        apiRequest { api.deleteTopic(topic.topicId) }
        syncAfterMutation()
    }

    suspend fun saveGroup(group: GroupEntity): Long {
        require(group.name.isNotBlank()) { "Введите название группы" }
        val category = group.ageCategory.ifBlank { categoryFromAgeRange(group.ageRange) }
        require(category in setOf("JUNIOR", "MIDDLE", "SENIOR")) { "Выберите возрастную категорию" }
        val result = if (group.groupId == 0L) {
            apiRequest { api.createGroup(CreateGroupRequest(group.name.trim(), category, group.teacherId, group.room)) }
        } else {
            apiRequest {
                api.updateGroup(group.groupId, UpdateGroupRequest(group.name.trim(), category, group.teacherId, group.room))
            }
        }
        syncAfterMutation()
        return result.id
    }

    suspend fun deleteGroup(group: GroupEntity) {
        apiRequest { api.deleteGroup(group.groupId) }
        syncAfterMutation()
    }

    suspend fun saveMaterial(material: MaterialEntity): Long {
        require(material.title.isNotBlank()) { "Введите название методички" }
        require(material.pdfUrl.startsWith("https://")) { "Укажите HTTPS-ссылку на PDF" }
        val result = if (material.materialId == 0L) {
            apiRequest { api.createMaterial(CreateMaterialRequest(material.title.trim(), material.pdfUrl.trim())) }
        } else {
            apiRequest {
                api.updateMaterial(material.materialId, UpdateMaterialRequest(material.title.trim(), material.pdfUrl.trim()))
            }
        }
        syncAfterMutation()
        return result.id
    }

    suspend fun deleteMaterial(material: MaterialEntity) {
        apiRequest { api.deleteMaterial(material.materialId) }
        syncAfterMutation()
    }

    suspend fun saveNotificationSettings(settings: NotificationSettingsEntity) {
        apiRequest {
            api.updateNotificationSettings(
                NotificationSettingsDto(settings.lessonsEnabled, settings.cyberonsEnabled, settings.reviewsEnabled)
            )
        }
        syncAfterMutation()
    }

    suspend fun updatePushToken(token: String) {
        if (token.isNotBlank()) apiRequest { api.updatePushToken(PushTokenRequest(token)) }
    }

    suspend fun saveThemeMode(value: String) = sessionManager.saveThemeMode(value)

    private suspend fun currentUser(): UserEntity {
        val id = sessionUserId.first() ?: error("Войдите в аккаунт")
        return dao.getUser(id) ?: error("Профиль не найден. Обновите данные")
    }

    private suspend fun findGroupId(name: String): Long? = dao.findGroupByName(name)?.groupId

    private fun lessonInstant(date: String, time: String): String {
        val localDate = runCatching { LocalDate.parse(date) }.getOrElse {
            ChildProfilePolicy.parseBirthDate(date) ?: throw IllegalArgumentException("Выберите корректную дату")
        }
        return ZonedDateTime.of(localDate, LocalTime.parse(time), SCHOOL_ZONE).toInstant().toString()
    }

    private fun categoryFromAgeRange(ageRange: String): String = when {
        "6" in ageRange || "9" in ageRange -> "JUNIOR"
        "10" in ageRange || "12" in ageRange -> "MIDDLE"
        "13" in ageRange || "14" in ageRange -> "SENIOR"
        else -> ""
    }

    private suspend fun syncAfterMutation() {
        synchronize()
    }

    private suspend fun replaceCache(snapshot: BootstrapResponse) = database.withTransaction {
        clearCacheTables()
        dao.cacheUsers(snapshot.userEntities())
        dao.cacheChildren(snapshot.children.map { it.toEntity() })
        dao.cacheGroups(snapshot.groups.map { it.toEntity() })
        dao.cacheTopics(snapshot.topics.map { it.toEntity() })
        dao.cacheLessons(snapshot.lessons.map { it.toEntity() })
        dao.cacheBookings(snapshot.bookings.map { it.toEntity() })
        dao.cacheGrades(snapshot.grades.map { it.toEntity() })
        dao.cacheTransactions(snapshot.transactions.map { it.toEntity() })
        dao.cacheReviews(snapshot.reviews.map { it.toEntity() })
        dao.cacheMaterials(snapshot.materials.map { MaterialEntity(it.id, it.title, it.pdfUrl) })
        dao.cacheNotificationSettings(snapshot.settingsEntity())
    }

    private suspend fun clearCache() = database.withTransaction { clearCacheTables() }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    private suspend fun clearCacheTables() {
        dao.clearNotificationSettings()
        dao.clearMaterials()
        dao.clearBookings()
        dao.clearGrades()
        dao.clearTransactions()
        dao.clearReviews()
        dao.clearLessons()
        dao.clearChildren()
        dao.clearGroups()
        dao.clearTopics()
        dao.clearUsers()
    }
}
