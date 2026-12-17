package com.kiberzapis.server.service

import org.jetbrains.exposed.sql.JoinType
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.count
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import com.kiberzapis.server.config.AppConfig
import com.kiberzapis.server.db.Bookings
import com.kiberzapis.server.db.Children
import com.kiberzapis.server.db.CyberonTransactions
import com.kiberzapis.server.db.Grades
import com.kiberzapis.server.db.Groups
import com.kiberzapis.server.db.Lessons
import com.kiberzapis.server.db.Materials
import com.kiberzapis.server.db.NotificationSettings
import com.kiberzapis.server.db.Reviews
import com.kiberzapis.server.db.Topics
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.model.BookingStatus
import com.kiberzapis.server.model.BootstrapResponse
import com.kiberzapis.server.model.ChildDto
import com.kiberzapis.server.model.LessonStatus
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.model.toBookingDto
import com.kiberzapis.server.model.toChildDto
import com.kiberzapis.server.model.toGradeDto
import com.kiberzapis.server.model.toGroupDto
import com.kiberzapis.server.model.toLessonDto
import com.kiberzapis.server.model.toMaterialDto
import com.kiberzapis.server.model.toNotificationSettingsDto
import com.kiberzapis.server.model.toPublicTeacherDto
import com.kiberzapis.server.model.toReviewDto
import com.kiberzapis.server.model.toTopicDto
import com.kiberzapis.server.model.toTransactionDto
import com.kiberzapis.server.model.toUserDto
import java.time.Instant

class DataService(private val db: TransactionalDatabase, private val config: AppConfig) {
    suspend fun users(role: Role? = null, status: UserStatus? = null, query: String? = null): List<UserDto> = db.query {
        var condition: Op<Boolean> = Users.deletedAt.isNull()
        role?.let { condition = condition and (Users.role eq it.name) }
        status?.let { condition = condition and (Users.status eq it.name) }
        query?.trim()?.takeIf(String::isNotEmpty)?.let { text ->
            condition = condition and ((Users.fullName like "%$text%") or (Users.email like "%$text%") or (Users.phone like "%$text%"))
        }
        Users.selectAll().where { condition }.orderBy(Users.fullName to SortOrder.ASC).map { it.toUserDto() }
    }

    suspend fun teachers() = db.query {
        Users.selectAll().where {
            (Users.role eq Role.TEACHER.name) and (Users.status eq UserStatus.ACTIVE.name) and Users.deletedAt.isNull()
        }.orderBy(Users.fullName to SortOrder.ASC).map { it.toPublicTeacherDto() }
    }

    suspend fun groups() = db.query { allGroups().map { it.toGroupDto() } }

    suspend fun topics() = db.query {
        Topics.selectAll().where { Topics.deletedAt.isNull() }
            .orderBy(Topics.module to SortOrder.ASC, Topics.title to SortOrder.ASC)
            .map { it.toTopicDto() }
    }

    suspend fun children(user: UserDto): List<ChildDto> = db.query {
        val visibleIds = if (user.role == Role.TEACHER) teacherChildIds(user.id) else null
        allChildren()
            .filter { row ->
                when (user.role) {
                    Role.PARENT -> row[Children.parentId] == user.id
                    Role.TEACHER -> row[Children.id] in visibleIds.orEmpty()
                    Role.MANAGER -> true
                }
            }
            .map { it.toChildDto(config.timeZone) }
    }

    suspend fun child(id: Long, user: UserDto): ChildDto = db.query { childRow(id, user).toChildDto(config.timeZone) }

    suspend fun lessons(
        from: Instant? = null,
        to: Instant? = null,
        groupId: Long? = null,
        teacherId: Long? = null,
        status: LessonStatus? = null,
    ) = db.query {
        val count = Bookings.id.count()
        val active = Bookings.select(Bookings.lessonId, count)
            .where { Bookings.status eq BookingStatus.ACTIVE.name }
            .groupBy(Bookings.lessonId)
            .associate { it[Bookings.lessonId] to it[count].toInt() }
        allLessons(from, to, groupId, teacherId, status).map { row ->
            row.toLessonDto(active[row[Lessons.id]] ?: 0)
        }
    }

    suspend fun lesson(id: Long) = db.query {
        val row = allLessons().firstOrNull { it[Lessons.id] == id } ?: notFound("Занятие не найдено")
        val active = Bookings.selectAll().where {
            Bookings.lessonId eq id and (Bookings.status eq BookingStatus.ACTIVE.name)
        }.count().toInt()
        row.toLessonDto(active)
    }

    suspend fun bookings(
        user: UserDto,
        lessonId: Long? = null,
        childId: Long? = null,
        status: BookingStatus? = null,
    ) = db.query { allBookings(user, lessonId, childId, status).map { it.toBookingDto() } }

    suspend fun grades(user: UserDto, childId: Long) = db.query {
        childRow(childId, user)
        allGrades().filter { it[Grades.childId] == childId }.map { it.toGradeDto() }
    }

    suspend fun transactions(user: UserDto, childId: Long) = db.query {
        childRow(childId, user)
        transactionDtos(CyberonTransactions.selectAll().where { CyberonTransactions.childId eq childId })
    }

    suspend fun reviews(user: UserDto, teacherId: Long? = null) = db.query {
        visibleReviews(user, teacherId)
    }

    suspend fun materials() = db.query {
        Materials.selectAll().where { Materials.deletedAt.isNull() }
            .orderBy(Materials.title to SortOrder.ASC).map { it.toMaterialDto() }
    }

    suspend fun settings(userId: Long) = db.query { notificationSettings(userId) }

    suspend fun bootstrap(user: UserDto): BootstrapResponse = db.query {
        val visibleChildren = allChildren().filter { row ->
            when (user.role) {
                Role.PARENT -> row[Children.parentId] == user.id
                Role.TEACHER -> row[Children.id] in teacherChildIds(user.id)
                Role.MANAGER -> true
            }
        }
        val childIds = visibleChildren.map { it[Children.id] }
        val visibleBookings = allBookings(user).map { it.toBookingDto() }
        val gradeRows = allGrades().filter { row ->
            when (user.role) {
                Role.PARENT -> row[Grades.childId] in childIds
                Role.TEACHER -> row[Lessons.teacherId] == user.id
                Role.MANAGER -> true
            }
        }
        val transactionRows = CyberonTransactions.selectAll().where {
            if (user.role == Role.MANAGER) Op.TRUE else CyberonTransactions.childId inList childIds
        }
        val active = Bookings.selectAll().where { Bookings.status eq BookingStatus.ACTIVE.name }
            .groupBy { it[Bookings.lessonId] }.mapValues { it.value.size }
        BootstrapResponse(
            serverTime = Instant.now().toString(),
            currentUser = user,
            users = if (user.role == Role.MANAGER) {
                Users.selectAll().where { Users.deletedAt.isNull() }.map { it.toUserDto() }
            } else listOf(user),
            teachers = Users.selectAll().where {
                (Users.role eq Role.TEACHER.name) and (Users.status eq UserStatus.ACTIVE.name) and Users.deletedAt.isNull()
            }.map { it.toPublicTeacherDto() },
            children = visibleChildren.map { it.toChildDto(config.timeZone) },
            groups = allGroups().map { it.toGroupDto() },
            topics = Topics.selectAll().where { Topics.deletedAt.isNull() }.map { it.toTopicDto() },
            lessons = allLessons().map { it.toLessonDto(active[it[Lessons.id]] ?: 0) },
            bookings = visibleBookings,
            grades = gradeRows.map { it.toGradeDto() },
            transactions = transactionDtos(transactionRows),
            reviews = visibleReviews(user),
            materials = if (user.role == Role.PARENT) emptyList() else Materials.selectAll()
                .where { Materials.deletedAt.isNull() }.map { it.toMaterialDto() },
            notificationSettings = notificationSettings(user.id),
        )
    }

    fun org.jetbrains.exposed.sql.Transaction.userRow(id: Long, includeDeleted: Boolean = false): ResultRow =
        Users.selectAll().where {
            (Users.id eq id) and if (includeDeleted) Op.TRUE else Users.deletedAt.isNull()
        }.firstOrNull() ?: notFound("Пользователь не найден")

    fun org.jetbrains.exposed.sql.Transaction.childRow(id: Long, user: UserDto): ResultRow {
        val row = allChildren().firstOrNull { it[Children.id] == id } ?: notFound("Ребёнок не найден")
        val allowed = when (user.role) {
            Role.MANAGER -> true
            Role.PARENT -> row[Children.parentId] == user.id
            Role.TEACHER -> id in teacherChildIds(user.id)
        }
        if (!allowed) forbidden("Нет доступа к этому ребёнку")
        return row
    }

    fun org.jetbrains.exposed.sql.Transaction.allGroups(): List<ResultRow> =
        Groups.innerJoin(Users, { Groups.teacherId }, { Users.id }).selectAll()
            .where { Groups.deletedAt.isNull() }.orderBy(Groups.name to SortOrder.ASC).toList()

    fun org.jetbrains.exposed.sql.Transaction.allChildren(): List<ResultRow> =
        Children.innerJoin(Users, { Children.parentId }, { Users.id })
            .join(Groups, JoinType.LEFT, Children.groupId, Groups.id)
            .selectAll().where { Children.deletedAt.isNull() }
            .orderBy(Children.fullName to SortOrder.ASC).toList()

    fun org.jetbrains.exposed.sql.Transaction.allLessons(
        from: Instant? = null,
        to: Instant? = null,
        groupId: Long? = null,
        teacherId: Long? = null,
        status: LessonStatus? = null,
    ): List<ResultRow> {
        var condition: Op<Boolean> = Lessons.deletedAt.isNull()
        from?.let { condition = condition and (Lessons.startsAt greaterEq it) }
        to?.let { condition = condition and (Lessons.startsAt lessEq it) }
        groupId?.let { condition = condition and (Lessons.groupId eq it) }
        teacherId?.let { condition = condition and (Lessons.teacherId eq it) }
        status?.let { condition = condition and (Lessons.status eq it.name) }
        return Lessons.innerJoin(Groups, { Lessons.groupId }, { Groups.id })
            .innerJoin(Users, { Lessons.teacherId }, { Users.id })
            .innerJoin(Topics, { Lessons.topicId }, { Topics.id })
            .selectAll().where { condition }.orderBy(Lessons.startsAt to SortOrder.ASC).toList()
    }

    private fun org.jetbrains.exposed.sql.Transaction.allBookings(
        user: UserDto,
        lessonId: Long? = null,
        childId: Long? = null,
        status: BookingStatus? = null,
    ): List<ResultRow> {
        var condition: Op<Boolean> = Op.TRUE
        lessonId?.let { condition = condition and (Bookings.lessonId eq it) }
        childId?.let { condition = condition and (Bookings.childId eq it) }
        status?.let { condition = condition and (Bookings.status eq it.name) }
        val rows = Bookings.innerJoin(Children, { Bookings.childId }, { Children.id })
            .innerJoin(Lessons, { Bookings.lessonId }, { Lessons.id })
            .selectAll().where { condition }.orderBy(Bookings.createdAt to SortOrder.DESC).toList()
        return rows.filter { row ->
            when (user.role) {
                Role.PARENT -> row[Children.parentId] == user.id
                Role.TEACHER -> row[Lessons.teacherId] == user.id &&
                    row[Bookings.status] != BookingStatus.CANCELLED.name &&
                    row[Lessons.deletedAt] == null
                Role.MANAGER -> true
            }
        }
    }

    private fun org.jetbrains.exposed.sql.Transaction.allGrades(): List<ResultRow> =
        Grades.innerJoin(Lessons, { Grades.lessonId }, { Lessons.id })
            .innerJoin(Topics, { Lessons.topicId }, { Topics.id })
            .selectAll().orderBy(Grades.updatedAt to SortOrder.DESC).toList()

    private fun org.jetbrains.exposed.sql.Transaction.visibleReviews(user: UserDto, teacherId: Long? = null) =
        allReviews(teacherId)
            .filter { user.role != Role.TEACHER || it[Reviews.teacherId] == user.id }
            .map { it.toReviewDto(exposeAuthor = user.role != Role.PARENT || it[Reviews.parentId] == user.id) }

    private fun org.jetbrains.exposed.sql.Transaction.allReviews(teacherId: Long? = null): List<ResultRow> {
        var condition: Op<Boolean> = Reviews.deletedAt.isNull()
        teacherId?.let { condition = condition and (Reviews.teacherId eq it) }
        return Reviews.innerJoin(Users, { Reviews.parentId }, { Users.id }).selectAll()
            .where { condition }.orderBy(Reviews.createdAt to SortOrder.DESC).toList()
    }

    private fun org.jetbrains.exposed.sql.Transaction.teacherChildIds(teacherId: Long): Set<Long> {
        val byGroup = Children.innerJoin(Groups, { Children.groupId }, { Groups.id }).selectAll()
            .where { (Groups.teacherId eq teacherId) and Groups.deletedAt.isNull() and Children.deletedAt.isNull() }
            .map { it[Children.id] }
        val byLesson = Bookings.innerJoin(Lessons, { Bookings.lessonId }, { Lessons.id }).selectAll()
            .where {
                (Lessons.teacherId eq teacherId) and Lessons.deletedAt.isNull() and
                    (Bookings.status eq BookingStatus.ACTIVE.name)
            }
            .map { it[Bookings.childId] }
        return (byGroup + byLesson).toSet()
    }

    private fun org.jetbrains.exposed.sql.Transaction.notificationSettings(userId: Long) =
        NotificationSettings.insertIgnore { it[NotificationSettings.userId] = userId }.let {
            NotificationSettings.selectAll().where { NotificationSettings.userId eq userId }
                .first().toNotificationSettingsDto()
        }

    private fun transactionDtos(rows: org.jetbrains.exposed.sql.Query): List<com.kiberzapis.server.model.TransactionDto> =
        rows.toList().groupBy { it[CyberonTransactions.childId] }.flatMap { (_, childRows) ->
            var balance = 0
            childRows.sortedWith(compareBy({ it[CyberonTransactions.createdAt] }, { it[CyberonTransactions.id] })).map { row ->
                balance += row[CyberonTransactions.amount]
                row.toTransactionDto(balance)
            }
        }.sortedWith(compareByDescending<com.kiberzapis.server.model.TransactionDto> { it.createdAt }.thenByDescending { it.id })
}
