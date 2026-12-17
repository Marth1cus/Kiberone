package com.kiberzapis.server.service

import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.update
import com.kiberzapis.server.db.Bookings
import com.kiberzapis.server.db.Children
import com.kiberzapis.server.db.Lessons
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.query
import com.kiberzapis.server.db.insertAndGetId
import com.kiberzapis.server.model.BookingDto
import com.kiberzapis.server.model.BookingRequest
import com.kiberzapis.server.model.BookingStatus
import com.kiberzapis.server.model.LessonStatus
import com.kiberzapis.server.model.PushChannel
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.toBookingDto
import java.time.Instant

class BookingService(private val db: TransactionalDatabase, private val notifications: NotificationService) {
    suspend fun book(user: UserDto, request: BookingRequest): BookingDto = db.query {
        val lesson = Lessons.selectAll().where { Lessons.id eq request.lessonId and Lessons.deletedAt.isNull() }
            .forUpdate().firstOrNull() ?: notFound("Занятие не найдено")
        if (lesson[Lessons.status] != LessonStatus.SCHEDULED.name || lesson[Lessons.startsAt] <= Instant.now()) {
            conflict("Запись на это занятие недоступна")
        }
        val child = Children.selectAll().where { Children.id eq request.childId and Children.deletedAt.isNull() }.firstOrNull()
            ?: notFound("Ребёнок не найден")
        if (user.role == Role.PARENT && child[Children.parentId] != user.id) forbidden("Можно записывать только своего ребёнка")
        if (child[Children.groupId] != lesson[Lessons.groupId]) conflict("Ребёнок не состоит в группе этого занятия", "childId")
        val duplicate = Bookings.selectAll().where {
            Bookings.lessonId eq request.lessonId and (Bookings.childId eq request.childId) and
                (Bookings.status inList listOf(BookingStatus.ACTIVE.name, BookingStatus.WAITING.name))
        }.firstOrNull()
        if (duplicate != null) conflict("Ребёнок уже записан или находится в листе ожидания")
        val active = Bookings.selectAll().where {
            Bookings.lessonId eq request.lessonId and (Bookings.status eq BookingStatus.ACTIVE.name)
        }.count().toInt()
        val status = if (active < lesson[Lessons.capacity]) BookingStatus.ACTIVE else BookingStatus.WAITING
        val previous = Bookings.selectAll().where {
            Bookings.lessonId eq request.lessonId and (Bookings.childId eq request.childId)
        }.orderBy(Bookings.createdAt to SortOrder.DESC).firstOrNull()
        val id = if (previous != null) {
            Bookings.update({ Bookings.id eq previous[Bookings.id] }) {
                it[Bookings.status] = status.name
                it[createdAt] = Instant.now()
                it[updatedAt] = Instant.now()
                it[cancelledAt] = null
            }
            previous[Bookings.id]
        } else {
            Bookings.insertAndGetId {
                it[lessonId] = request.lessonId
                it[childId] = request.childId
                it[Bookings.status] = status.name
            }
        }
        notifications.run {
            enqueue(
                userId = lesson[Lessons.teacherId],
                type = "NEW_BOOKING",
                channel = PushChannel.LESSONS,
                title = "Новая запись на занятие",
                body = "${child[Children.fullName]}: ${if (status == BookingStatus.ACTIVE) "место подтверждено" else "лист ожидания"}",
                data = mapOf("route" to "lessons", "lessonId" to request.lessonId.toString()),
                dedupeKey = "booking-created:$id:${status.name}:${Instant.now().epochSecond}",
            )
        }
        bookingDto(id)
    }

    suspend fun cancel(user: UserDto, id: Long): BookingDto = db.query {
        val initial = Bookings.selectAll().where { Bookings.id eq id }.firstOrNull() ?: notFound("Запись не найдена")
        Lessons.selectAll().where { Lessons.id eq initial[Bookings.lessonId] }.forUpdate().first()
        val booking = Bookings.innerJoin(Children, { Bookings.childId }, { Children.id }).selectAll()
            .where { Bookings.id eq id }.forUpdate().first()
        if (user.role == Role.PARENT && booking[Children.parentId] != user.id) forbidden("Можно отменять только записи своих детей")
        if (booking[Bookings.status] == BookingStatus.CANCELLED.name) return@query booking.toBookingDto()
        val lesson = Lessons.selectAll().where { Lessons.id eq booking[Bookings.lessonId] }.first()
        if (user.role == Role.PARENT && booking[Bookings.status] == BookingStatus.ACTIVE.name &&
            lesson[Lessons.startsAt] < Instant.now().plusSeconds(4 * 3600)
        ) conflict("Активную запись можно отменить не позднее чем за 4 часа")
        val wasActive = booking[Bookings.status] == BookingStatus.ACTIVE.name
        Bookings.update({ Bookings.id eq id }) {
            it[status] = BookingStatus.CANCELLED.name
            it[cancelledAt] = Instant.now()
            it[updatedAt] = Instant.now()
        }
        if (wasActive) {
            val next = Bookings.selectAll().where {
                Bookings.lessonId eq booking[Bookings.lessonId] and (Bookings.status eq BookingStatus.WAITING.name)
            }.orderBy(Bookings.createdAt to SortOrder.ASC, Bookings.id to SortOrder.ASC).firstOrNull()
            if (next != null) {
                Bookings.update({ Bookings.id eq next[Bookings.id] }) {
                    it[status] = BookingStatus.ACTIVE.name
                    it[updatedAt] = Instant.now()
                }
                val promotedChild = Children.selectAll().where { Children.id eq next[Bookings.childId] }.first()
                notifications.run {
                    enqueue(
                        userId = promotedChild[Children.parentId],
                        type = "WAITING_PROMOTED",
                        channel = PushChannel.LESSONS,
                        title = "Место на занятии подтверждено",
                        body = "Запись из листа ожидания стала активной",
                        data = mapOf("route" to "lessons", "lessonId" to booking[Bookings.lessonId].toString()),
                        dedupeKey = "waiting-promoted:${next[Bookings.id]}:${Instant.now().epochSecond}",
                    )
                }
            }
        }
        bookingDto(id)
    }

    private fun org.jetbrains.exposed.sql.Transaction.bookingDto(id: Long): BookingDto =
        Bookings.innerJoin(Children, { Bookings.childId }, { Children.id }).selectAll()
            .where { Bookings.id eq id }.first().toBookingDto()
}
