package com.kiberzapis.server.service

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import com.kiberzapis.server.config.AppConfig
import com.kiberzapis.server.db.Bookings
import com.kiberzapis.server.db.Children
import com.kiberzapis.server.db.Lessons
import com.kiberzapis.server.db.NotificationJobs
import com.kiberzapis.server.db.NotificationSettings
import com.kiberzapis.server.db.Topics
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.model.BookingStatus
import com.kiberzapis.server.model.LessonStatus
import com.kiberzapis.server.model.PushChannel
import java.time.Instant
import kotlin.time.Duration.Companion.minutes

class RustorePushClient(private val config: AppConfig) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) { json(json) }
    }

    suspend fun send(token: String, title: String, body: String, channel: PushChannel, data: Map<String, String>) {
        if (!config.pushEnabled) return
        val messageData = data + mapOf(
            "title" to title,
            "body" to body,
            "channel" to channel.name.lowercase(),
        )
        val payload = buildJsonObject {
            putJsonObject("message") {
                put("token", token)
                // Для этого проекта android.notification вызвал INVALID_ARGUMENT.
                // С data-only канал, отображение и переход по нажатию задаёт клиент.
                putJsonObject("data") { messageData.forEach { (key, value) -> put(key, value) } }
            }
        }
        val response = client.post("${config.pushBaseUrl.trimEnd('/')}/v1/projects/${config.pushProjectId}/messages:send") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer ${config.pushServiceToken}")
            setBody(payload)
        }
        if (!response.status.isSuccess()) {
            throw PushDeliveryException(response.status.value, response.bodyAsText().take(500))
        }
    }

    fun close() = client.close()
}

class PushDeliveryException(val httpStatus: Int, message: String) : RuntimeException(message)

class NotificationService(
    private val db: TransactionalDatabase,
    private val config: AppConfig,
    private val push: RustorePushClient,
) {
    private val log = LoggerFactory.getLogger(NotificationService::class.java)
    private val json = Json { ignoreUnknownKeys = true }

    private fun notificationBody(type: String, body: String): String = when (type) {
        "NEW_BOOKING" -> "Посмотрите запись в расписании"
        "LESSON_24H", "LESSON_1H" -> "Время и тема доступны в расписании"
        "CYBERON_TRANSACTION" -> "Подробности операции доступны в приложении"
        "REVIEW_REPLY" -> "Откройте приложение, чтобы прочитать ответ"
        else -> body
    }

    fun org.jetbrains.exposed.sql.Transaction.enqueue(
        userId: Long,
        type: String,
        channel: PushChannel,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap(),
        dedupeKey: String,
        sendAt: Instant = Instant.now(),
    ) {
        if (!config.pushEnabled) return
        val user = Users.selectAll().where { Users.id eq userId and Users.deletedAt.isNull() }.firstOrNull() ?: return
        val settings = NotificationSettings.selectAll().where { NotificationSettings.userId eq userId }.firstOrNull()
        val enabled = when (channel) {
            PushChannel.LESSONS -> settings?.get(NotificationSettings.lessonsEnabled) ?: true
            PushChannel.CYBERONS -> settings?.get(NotificationSettings.cyberonsEnabled) ?: true
            PushChannel.REVIEWS -> settings?.get(NotificationSettings.reviewsEnabled) ?: true
        }
        if (!enabled) return
        val payload = buildJsonObject {
            put("title", title)
            put("body", notificationBody(type, body))
            putJsonObject("data") { data.forEach { (key, value) -> put(key, value) } }
        }.toString()
        NotificationJobs.insertIgnore {
            it[NotificationJobs.userId] = userId
            it[NotificationJobs.type] = type
            it[NotificationJobs.channel] = channel.name
            it[NotificationJobs.payload] = payload
            it[NotificationJobs.sendAt] = sendAt
            it[NotificationJobs.dedupeKey] = dedupeKey
        }
    }

    suspend fun sendPush(
        userId: Long,
        title: String,
        body: String,
        data: Map<String, String>,
        channel: PushChannel,
        type: String = "DIRECT",
        dedupeKey: String = "direct:$userId:${Instant.now()}:${title.hashCode()}",
    ) = db.query {
        enqueue(userId, type, channel, title, body, data, dedupeKey)
    }

    suspend fun scheduleReminders() {
        if (!config.pushEnabled) return
        db.query {
            val now = Instant.now()
            val rows = Bookings.innerJoin(Lessons, { Bookings.lessonId }, { Lessons.id })
                .innerJoin(Children, { Bookings.childId }, { Children.id })
                .innerJoin(Topics, { Lessons.topicId }, { Topics.id })
                .selectAll().where {
                    Bookings.status eq BookingStatus.ACTIVE.name and
                        (Lessons.status eq LessonStatus.SCHEDULED.name) and
                        Lessons.deletedAt.isNull() and (Lessons.startsAt greater now)
                }
            for (row in rows) {
                val start = row[Lessons.startsAt]
                val parentId = row[Children.parentId]
                val title = "Скоро занятие в КиберЗапись"
                val body = "${row[Children.fullName]}: ${row[Topics.title]}"
                val data = mapOf("route" to "lessons", "lessonId" to row[Lessons.id].toString())
                listOf(24L to "LESSON_24H", 1L to "LESSON_1H").forEach { (hours, type) ->
                    val sendAt = start.minusSeconds(hours * 3600)
                    if (sendAt.isAfter(now)) {
                        enqueue(parentId, type, PushChannel.LESSONS, title, body, data,
                            "$type:${row[Bookings.id]}", sendAt)
                    }
                }
            }
        }
    }

    suspend fun processDue() {
        if (!config.pushEnabled) return
        val jobs = db.query {
            NotificationJobs.selectAll().where {
                NotificationJobs.status eq "PENDING" and (NotificationJobs.sendAt lessEq Instant.now())
            }.orderBy(NotificationJobs.sendAt to SortOrder.ASC).limit(20).toList()
        }
        for (job in jobs) processOne(job[NotificationJobs.id])
    }

    private suspend fun processOne(id: Long) {
        val pending = db.query {
            val row = NotificationJobs.selectAll().where {
                NotificationJobs.id eq id and (NotificationJobs.status eq "PENDING")
            }.firstOrNull() ?: return@query null
            NotificationJobs.update({ NotificationJobs.id eq id }) {
                it[status] = "SENDING"
                it[attempts] = row[NotificationJobs.attempts] + 1
            }
            val user = Users.selectAll().where { Users.id eq row[NotificationJobs.userId] }.firstOrNull()
            PendingJob(row, user?.get(Users.deviceToken))
        } ?: return
        try {
            val token = pending.token ?: throw PushDeliveryException(404, "У пользователя нет RuStore push-токена")
            val payload = json.parseToJsonElement(pending.row[NotificationJobs.payload]).jsonObject
            val title = payload.getValue("title").jsonPrimitive.content
            val body = notificationBody(
                pending.row[NotificationJobs.type],
                payload.getValue("body").jsonPrimitive.content,
            )
            val data = (payload["data"] as? JsonObject).orEmpty().mapValues { it.value.jsonPrimitive.content }
            push.send(token, title, body, PushChannel.valueOf(pending.row[NotificationJobs.channel]), data)
            db.query {
                NotificationJobs.update({ NotificationJobs.id eq id }) {
                    it[status] = "SENT"
                    it[sentAt] = Instant.now()
                    it[lastError] = null
                }
            }
            log.info("RuStore принял push job {}", id)
        } catch (error: Exception) {
            log.warn("Ошибка обработки push job {}: {}", id, error.message)
            db.query {
                val attempts = pending.row[NotificationJobs.attempts] + 1
                NotificationJobs.update({ NotificationJobs.id eq id }) {
                    it[status] = if (attempts >= 5 || (error is PushDeliveryException && error.httpStatus in 400..499 && error.httpStatus != 429)) "FAILED" else "PENDING"
                    it[sendAt] = Instant.now().plusSeconds((1L shl attempts.coerceAtMost(6)) * 60)
                    it[lastError] = (error.message ?: error.javaClass.simpleName).take(2000)
                }
            }
        }
    }

    fun start(scope: CoroutineScope) {
        if (!config.pushEnabled) {
            log.info("RuStore Push выключен: задайте RUSTORE_PUSH_ENABLED=true и серверные ключи")
            return
        }

        scope.launch {
            var nextReminderRun = Instant.EPOCH

            while (isActive) {
                val now = Instant.now()

                if (!now.isBefore(nextReminderRun)) {
                    runCatching { scheduleReminders() }
                        .onFailure {
                            log.error("Ошибка планирования напоминаний", it)
                        }

                    nextReminderRun = now.plusSeconds(900)
                }

                runCatching { processDue() }
                    .onFailure {
                        log.error("Ошибка обработки очереди RuStore Push", it)
                    }

                delay(5000L)
            }
        }
    }

    private data class PendingJob(val row: ResultRow, val token: String?)
}

private fun JsonObject?.orEmpty(): JsonObject = this ?: JsonObject(emptyMap())
