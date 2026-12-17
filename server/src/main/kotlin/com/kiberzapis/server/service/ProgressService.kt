package com.kiberzapis.server.service

import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.update
import com.kiberzapis.server.db.Bookings
import com.kiberzapis.server.db.Children
import com.kiberzapis.server.db.CyberonTransactions
import com.kiberzapis.server.db.Grades
import com.kiberzapis.server.db.Lessons
import com.kiberzapis.server.db.Reviews
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.db.insertAndGetId
import com.kiberzapis.server.model.ChildProgressResponse
import com.kiberzapis.server.model.GradeDto
import com.kiberzapis.server.model.GradeRequest
import com.kiberzapis.server.model.PushChannel
import com.kiberzapis.server.model.ReplyRequest
import com.kiberzapis.server.model.ReviewDto
import com.kiberzapis.server.model.ReviewRequest
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.TransactionDto
import com.kiberzapis.server.model.TransactionRequest
import com.kiberzapis.server.model.UpdateReviewRequest
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.model.toGradeDto
import com.kiberzapis.server.model.toReviewDto
import com.kiberzapis.server.model.toTransactionDto
import java.time.Instant

class ProgressService(
    private val db: TransactionalDatabase,
    private val data: DataService,
    private val notifications: NotificationService,
) {
    suspend fun upsertGrade(user: UserDto, lessonId: Long, childId: Long, request: GradeRequest): GradeDto = db.query {
        val lesson = Lessons.selectAll().where { Lessons.id eq lessonId and Lessons.deletedAt.isNull() }.firstOrNull() ?: notFound("Занятие не найдено")
        if (user.role == Role.TEACHER && lesson[Lessons.teacherId] != user.id) forbidden("Это занятие другого преподавателя")
        data.run { childRow(childId, user) }
        if (Bookings.selectAll().where { Bookings.lessonId eq lessonId and (Bookings.childId eq childId) }.count() == 0L) {
            badRequest("Ребёнок не записан на это занятие", "childId")
        }
        if (request.attended && (request.score == null || request.score !in 1..5)) badRequest("При посещении поставьте оценку от 1 до 5", "score")
        if (!request.attended && request.score != null) badRequest("При отсутствии оценка должна быть пустой", "score")
        val existing = Grades.selectAll().where { Grades.lessonId eq lessonId and (Grades.childId eq childId) }.firstOrNull()
        val id = if (existing == null) {
            Grades.insertAndGetId {
                it[Grades.lessonId] = lessonId
                it[Grades.childId] = childId
                it[attended] = request.attended
                it[score] = request.score?.toShort()
                it[comment] = request.comment.trim().take(1000)
                it[createdBy] = user.id
            }
        } else {
            Grades.update({ Grades.id eq existing[Grades.id] }) {
                it[attended] = request.attended
                it[score] = request.score?.toShort()
                it[comment] = request.comment.trim().take(1000)
                it[updatedAt] = Instant.now()
            }
            existing[Grades.id]
        }
        Grades.innerJoin(Lessons, { Grades.lessonId }, { Lessons.id })
            .innerJoin(com.kiberzapis.server.db.Topics, { Lessons.topicId }, { com.kiberzapis.server.db.Topics.id })
            .selectAll().where { Grades.id eq id }.first().toGradeDto()
    }

    suspend fun transaction(user: UserDto, childId: Long, request: TransactionRequest): TransactionDto = db.query {
        val child = data.run { childRow(childId, user) }
        Children.selectAll().where { Children.id eq childId }.forUpdate().first()
        if (request.amount == 0 || request.amount !in -10000..10000) badRequest("Сумма должна быть от -10000 до 10000 и не равна нулю", "amount")
        val reason = request.reason.trim()
        if (reason.length !in 2..300) badRequest("Укажите причину операции", "reason")
        if (request.idempotencyKey.trim().length !in 8..100) badRequest("idempotencyKey: 8–100 символов", "idempotencyKey")
        CyberonTransactions.selectAll().where { CyberonTransactions.idempotencyKey eq request.idempotencyKey.trim() }.firstOrNull()?.let { existing ->
            if (existing[CyberonTransactions.childId] != childId || existing[CyberonTransactions.amount] != request.amount ||
                existing[CyberonTransactions.reason] != reason
            ) {
                conflict("Этот idempotencyKey уже использован для другой операции")
            }
            var balanceAfter = 0
            val history = CyberonTransactions.selectAll().where { CyberonTransactions.childId eq childId }
                .orderBy(CyberonTransactions.createdAt to org.jetbrains.exposed.sql.SortOrder.ASC, CyberonTransactions.id to org.jetbrains.exposed.sql.SortOrder.ASC).toList()
            for (row in history) {
                balanceAfter += row[CyberonTransactions.amount]
                if (row[CyberonTransactions.id] == existing[CyberonTransactions.id]) break
            }
            return@query existing.toTransactionDto(balanceAfter)
        }
        val oldRows = CyberonTransactions.selectAll().where { CyberonTransactions.childId eq childId }
            .orderBy(CyberonTransactions.createdAt to org.jetbrains.exposed.sql.SortOrder.ASC, CyberonTransactions.id to org.jetbrains.exposed.sql.SortOrder.ASC).toList()
        val oldBalance = oldRows.sumOf { it[CyberonTransactions.amount] }
        if (oldBalance + request.amount < 0) conflict("Недостаточно киберонов", "amount")
        val id = CyberonTransactions.insertAndGetId {
            it[CyberonTransactions.childId] = childId
            it[amount] = request.amount
            it[CyberonTransactions.reason] = reason
            it[createdBy] = user.id
            it[idempotencyKey] = request.idempotencyKey.trim()
        }
        notifications.run {
            enqueue(
                userId = child[Children.parentId],
                type = "CYBERON_TRANSACTION",
                channel = PushChannel.CYBERONS,
                title = if (request.amount > 0) "Кибероны начислены" else "Кибероны списаны",
                body = "${child[Children.fullName]}: ${if (request.amount > 0) "+" else ""}${request.amount}. $reason",
                data = mapOf("route" to "progress", "childId" to childId.toString()),
                dedupeKey = "cyberons:${request.idempotencyKey.trim()}",
            )
        }
        CyberonTransactions.selectAll().where { CyberonTransactions.id eq id }.first().toTransactionDto(oldBalance + request.amount)
    }

    suspend fun createReview(user: UserDto, teacherId: Long, request: ReviewRequest): ReviewDto = db.query {
        val teacher = Users.selectAll().where { Users.id eq teacherId and Users.deletedAt.isNull() }.firstOrNull() ?: notFound("Преподаватель не найден")
        if (teacher[Users.role] != Role.TEACHER.name || teacher[Users.status] != UserStatus.ACTIVE.name) badRequest("Преподаватель недоступен")
        validateReview(request.rating, request.text)
        val id = Reviews.insertAndGetId {
            it[Reviews.teacherId] = teacherId
            it[parentId] = user.id
            it[rating] = request.rating.toShort()
            it[text] = request.text.trim()
        }
        reviewDto(id)
    }

    suspend fun updateReview(user: UserDto, id: Long, request: UpdateReviewRequest): ReviewDto = db.query {
        val review = Reviews.selectAll().where { Reviews.id eq id and Reviews.deletedAt.isNull() }.firstOrNull() ?: notFound("Отзыв не найден")
        if (user.role != Role.MANAGER && review[Reviews.parentId] != user.id) forbidden("Можно изменить только свой отзыв")
        request.rating?.let { if (it !in 1..5) badRequest("Оценка: 1–5", "rating") }
        request.text?.let { if (it.trim().length !in 2..500) badRequest("Текст отзыва: 2–500 символов", "text") }
        Reviews.update({ Reviews.id eq id }) {
            request.rating?.let { value -> it[rating] = value.toShort() }
            request.text?.let { value -> it[text] = value.trim() }
            it[updatedAt] = Instant.now()
        }
        reviewDto(id)
    }

    suspend fun deleteReview(user: UserDto, id: Long) = db.query {
        val review = Reviews.selectAll().where { Reviews.id eq id and Reviews.deletedAt.isNull() }.firstOrNull() ?: notFound("Отзыв не найден")
        if (user.role != Role.MANAGER && review[Reviews.parentId] != user.id) forbidden("Можно удалить только свой отзыв")
        Reviews.update({ Reviews.id eq id }) { it[deletedAt] = Instant.now(); it[updatedAt] = Instant.now() }
    }

    suspend fun reply(user: UserDto, id: Long, request: ReplyRequest): ReviewDto = db.query {
        val review = Reviews.selectAll().where { Reviews.id eq id and Reviews.deletedAt.isNull() }.firstOrNull() ?: notFound("Отзыв не найден")
        if (user.role == Role.TEACHER && review[Reviews.teacherId] != user.id) forbidden("Это отзыв другому преподавателю")
        val text = request.text.trim()
        if (text.length !in 2..500) badRequest("Ответ: 2–500 символов", "text")
        Reviews.update({ Reviews.id eq id }) {
            it[replyText] = text
            it[repliedBy] = user.id
            it[repliedAt] = Instant.now()
            it[updatedAt] = Instant.now()
        }
        notifications.run {
            enqueue(
                userId = review[Reviews.parentId],
                type = "REVIEW_REPLY",
                channel = PushChannel.REVIEWS,
                title = "Преподаватель ответил на отзыв",
                body = text,
                data = mapOf("route" to "reviews", "reviewId" to id.toString()),
                dedupeKey = "review-reply:$id:${Instant.now().epochSecond}",
            )
        }
        reviewDto(id)
    }

    suspend fun progress(user: UserDto, childId: Long): ChildProgressResponse {
        val child = data.child(childId, user)
        val grades = data.grades(user, childId)
        val transactions = data.transactions(user, childId)
        val bookings = data.bookings(user, childId = childId)
        return ChildProgressResponse(child, transactions.sumOf { it.amount }, grades, transactions, bookings)
    }

    private fun validateReview(rating: Int, text: String) {
        if (rating !in 1..5) badRequest("Оценка: 1–5", "rating")
        if (text.trim().length !in 2..500) badRequest("Текст отзыва: 2–500 символов", "text")
    }

    private fun org.jetbrains.exposed.sql.Transaction.reviewDto(id: Long): ReviewDto =
        Reviews.innerJoin(Users, { Reviews.parentId }, { Users.id }).selectAll().where { Reviews.id eq id }.first().toReviewDto()
}
