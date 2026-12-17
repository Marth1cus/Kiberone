package com.kiberzapis.server.service

import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import com.kiberzapis.server.config.AppConfig
import com.kiberzapis.server.db.Bookings
import com.kiberzapis.server.db.Children
import com.kiberzapis.server.db.Groups
import com.kiberzapis.server.db.Lessons
import com.kiberzapis.server.db.Materials
import com.kiberzapis.server.db.Topics
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.db.insertAndGetId
import com.kiberzapis.server.model.AgeCategory
import com.kiberzapis.server.model.BookingStatus
import com.kiberzapis.server.model.ChildDto
import com.kiberzapis.server.model.CreateChildRequest
import com.kiberzapis.server.model.CreateGroupRequest
import com.kiberzapis.server.model.CreateLessonRequest
import com.kiberzapis.server.model.CreateMaterialRequest
import com.kiberzapis.server.model.CreateTopicRequest
import com.kiberzapis.server.model.GroupDto
import com.kiberzapis.server.model.LessonDto
import com.kiberzapis.server.model.LessonStatus
import com.kiberzapis.server.model.MaterialDto
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.TopicDto
import com.kiberzapis.server.model.UpdateChildRequest
import com.kiberzapis.server.model.UpdateGroupRequest
import com.kiberzapis.server.model.UpdateLessonRequest
import com.kiberzapis.server.model.UpdateMaterialRequest
import com.kiberzapis.server.model.UpdateTopicRequest
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.toChildDto
import com.kiberzapis.server.model.toGroupDto
import com.kiberzapis.server.model.toLessonDto
import com.kiberzapis.server.model.toMaterialDto
import com.kiberzapis.server.model.toTopicDto
import java.time.Instant
import java.time.LocalDate
import java.time.Period

class CatalogService(private val db: TransactionalDatabase, private val data: DataService, private val config: AppConfig) {
    suspend fun createChild(user: UserDto, request: CreateChildRequest): ChildDto = db.query {
        val parentId = when (user.role) {
            Role.PARENT -> user.id
            Role.MANAGER -> request.parentId ?: badRequest("Укажите родителя", "parentId")
            Role.TEACHER -> forbidden("Преподаватель не может добавлять детей")
        }
        if (user.role == Role.PARENT && request.groupId != null) forbidden("Группу назначает только менеджер")
        activeParent(parentId)
        val birthDate = parseBirthDate(request.birthDate, config.timeZone)
        val id = Children.insertAndGetId {
            it[Children.parentId] = parentId
            it[fullName] = validateFullName(request.fullName)
            it[Children.birthDate] = birthDate
            it[notes] = request.notes.trim()
            it[groupId] = request.groupId?.also { groupId -> checkGroup(groupId, birthDate) }
        }
        data.run { allChildren().first { it[Children.id] == id }.toChildDto(config.timeZone) }
    }

    suspend fun updateChild(user: UserDto, id: Long, request: UpdateChildRequest): ChildDto = db.query {
        data.run { childRow(id, user) }
        if (user.role != Role.MANAGER && request.groupId != null) forbidden("Группу назначает только менеджер")
        if (user.role != Role.MANAGER && request.parentId != null) forbidden("Родителя ребёнку назначает только менеджер")
        request.parentId?.let(::activeParent)
        val current = Children.selectAll().where { Children.id eq id }.first()
        val birthDate = request.birthDate?.let { parseBirthDate(it, config.timeZone) } ?: current[Children.birthDate]
        Children.update({ Children.id eq id }) {
            request.fullName?.let { name -> it[fullName] = validateFullName(name) }
            if (request.birthDate != null) it[Children.birthDate] = birthDate
            if (user.role == Role.MANAGER) request.parentId?.let { parent -> it[parentId] = parent }
            request.notes?.let { notes -> it[Children.notes] = notes.trim() }
            if (user.role == Role.MANAGER && request.groupId != null) {
                val assignedGroup = request.groupId
                checkGroup(assignedGroup, birthDate)
                it[groupId] = assignedGroup
            }
            it[updatedAt] = Instant.now()
        }
        data.run { allChildren().first { it[Children.id] == id }.toChildDto(config.timeZone) }
    }

    suspend fun deleteChild(user: UserDto, id: Long) = db.query {
        data.run { childRow(id, user) }
        val bookings = Bookings.selectAll().where {
            Bookings.childId eq id and (Bookings.status inList listOf(BookingStatus.ACTIVE.name, BookingStatus.WAITING.name))
        }.count()
        if (bookings > 0) conflict("Сначала отмените активные записи и лист ожидания")
        Children.update({ Children.id eq id }) { it[deletedAt] = Instant.now(); it[updatedAt] = Instant.now() }
    }

    suspend fun createGroup(request: CreateGroupRequest): GroupDto = db.query {
        val category = request.ageCategory
        activeTeacher(request.teacherId)
        val id = Groups.insertAndGetId {
            it[name] = request.name.trim().also { name -> if (name.length !in 2..100) badRequest("Название группы: 2–100 символов", "name") }
            it[ageCategory] = category.name
            it[teacherId] = request.teacherId
            it[room] = validateRoom(request.room)
        }
        data.run { allGroups().first { it[Groups.id] == id }.toGroupDto() }
    }

    suspend fun updateGroup(id: Long, request: UpdateGroupRequest): GroupDto = db.query {
        Groups.selectAll().where { Groups.id eq id and Groups.deletedAt.isNull() }.firstOrNull() ?: notFound("Группа не найдена")
        request.teacherId?.let(::activeTeacher)
        Groups.update({ Groups.id eq id }) {
            request.name?.let { name -> it[Groups.name] = name.trim() }
            request.ageCategory?.let { category -> it[ageCategory] = category.name }
            request.teacherId?.let { teacher -> it[teacherId] = teacher }
            request.room?.let { room -> it[Groups.room] = validateRoom(room) }
        }
        data.run { allGroups().first { it[Groups.id] == id }.toGroupDto() }
    }

    suspend fun deleteGroup(id: Long) = db.query {
        val children = Children.selectAll().where { Children.groupId eq id and Children.deletedAt.isNull() }.count()
        val lessons = Lessons.selectAll().where { Lessons.groupId eq id and Lessons.deletedAt.isNull() }.count()
        if (children + lessons > 0) conflict("В группе есть дети или занятия")
        Groups.update({ Groups.id eq id }) { it[deletedAt] = Instant.now() }
    }

    suspend fun createTopic(request: CreateTopicRequest): TopicDto = db.query {
        val id = Topics.insertAndGetId {
            it[title] = requiredText(request.title, "title")
            it[module] = requiredText(request.module, "module")
            it[description] = requiredText(request.description, "description")
        }
        Topics.selectAll().where { Topics.id eq id }.first().toTopicDto()
    }

    suspend fun updateTopic(id: Long, request: UpdateTopicRequest): TopicDto = db.query {
        Topics.selectAll().where { Topics.id eq id and Topics.deletedAt.isNull() }.firstOrNull() ?: notFound("Тема не найдена")
        Topics.update({ Topics.id eq id }) {
            request.title?.let { value -> it[title] = requiredText(value, "title") }
            request.module?.let { value -> it[module] = requiredText(value, "module") }
            request.description?.let { value -> it[description] = requiredText(value, "description") }
        }
        Topics.selectAll().where { Topics.id eq id }.first().toTopicDto()
    }

    suspend fun deleteTopic(id: Long) = db.query {
        if (Lessons.selectAll().where { Lessons.topicId eq id and Lessons.deletedAt.isNull() }.count() > 0) {
            conflict("Тема используется в занятиях")
        }
        Topics.update({ Topics.id eq id }) { it[deletedAt] = Instant.now() }
    }

    suspend fun createLesson(user: UserDto, request: CreateLessonRequest): LessonDto = db.query {
        val teacherId = when (user.role) {
            Role.TEACHER -> user.id
            Role.MANAGER -> request.teacherId ?: badRequest("Укажите преподавателя", "teacherId")
            Role.PARENT -> forbidden("Родитель не может создавать занятия")
        }
        activeTeacher(teacherId)
        val group = Groups.selectAll().where { Groups.id eq request.groupId and Groups.deletedAt.isNull() }.firstOrNull()
            ?: notFound("Группа не найдена")
        if (group[Groups.teacherId] != teacherId) badRequest("Группа закреплена за другим преподавателем", "groupId")
        Topics.selectAll().where { Topics.id eq request.topicId and Topics.deletedAt.isNull() }.firstOrNull() ?: notFound("Тема не найдена")
        val start = parseDateTime(request.startsAt, "startsAt").toInstant()
        val end = parseDateTime(request.endsAt, "endsAt").toInstant()
        if (end <= start) badRequest("Окончание должно быть позже начала", "endsAt")
        if (request.capacity !in 1..30) badRequest("Вместимость: 1–30", "capacity")
        val id = Lessons.insertAndGetId {
            it[groupId] = request.groupId
            it[Lessons.teacherId] = teacherId
            it[topicId] = request.topicId
            it[startsAt] = start
            it[endsAt] = end
            it[room] = validateRoom(request.room)
            it[capacity] = request.capacity
        }
        data.run { allLessons().first { it[Lessons.id] == id }.toLessonDto(0) }
    }

    suspend fun updateLesson(user: UserDto, id: Long, request: UpdateLessonRequest): LessonDto = db.query {
        val current = Lessons.selectAll().where { Lessons.id eq id and Lessons.deletedAt.isNull() }.firstOrNull() ?: notFound("Занятие не найдено")
        if (user.role == Role.TEACHER && current[Lessons.teacherId] != user.id) forbidden("Это занятие другого преподавателя")
        if (user.role == Role.TEACHER && (request.groupId != null || request.teacherId != null)) forbidden("Группу и преподавателя меняет менеджер")
        val teacherId = request.teacherId ?: current[Lessons.teacherId]
        val groupId = request.groupId ?: current[Lessons.groupId]
        activeTeacher(teacherId)
        val group = Groups.selectAll().where { Groups.id eq groupId and Groups.deletedAt.isNull() }.firstOrNull() ?: notFound("Группа не найдена")
        if (group[Groups.teacherId] != teacherId) badRequest("Группа закреплена за другим преподавателем", "groupId")
        if (groupId != current[Lessons.groupId]) {
            val bookedChildren = Bookings.selectAll().where {
                Bookings.lessonId eq id and (Bookings.status inList listOf(BookingStatus.ACTIVE.name, BookingStatus.WAITING.name))
            }.map { it[Bookings.childId] }
            if (bookedChildren.isNotEmpty() && Children.selectAll().where { Children.id inList bookedChildren }
                .any { it[Children.groupId] != groupId }) conflict("Нельзя сменить группу: записанные дети состоят в другой группе")
        }
        val active = Bookings.selectAll().where { Bookings.lessonId eq id and (Bookings.status eq BookingStatus.ACTIVE.name) }.count().toInt()
        val start = request.startsAt?.let { parseDateTime(it, "startsAt").toInstant() } ?: current[Lessons.startsAt]
        val end = request.endsAt?.let { parseDateTime(it, "endsAt").toInstant() } ?: current[Lessons.endsAt]
        if (end <= start) badRequest("Окончание должно быть позже начала", "endsAt")
        if (request.capacity != null && request.capacity !in active..30) conflict("Вместимость меньше числа активных записей", "capacity")
        Lessons.update({ Lessons.id eq id }) {
            it[Lessons.groupId] = groupId
            it[Lessons.teacherId] = teacherId
            request.topicId?.let { topic ->
                Topics.selectAll().where { Topics.id eq topic and Topics.deletedAt.isNull() }.firstOrNull() ?: notFound("Тема не найдена")
                it[topicId] = topic
            }
            it[startsAt] = start
            it[endsAt] = end
            request.room?.let { room -> it[Lessons.room] = validateRoom(room) }
            request.capacity?.let { capacity -> it[Lessons.capacity] = capacity }
            request.status?.let { status -> it[Lessons.status] = status.name }
            it[updatedAt] = Instant.now()
        }
        data.run { allLessons().first { it[Lessons.id] == id }.toLessonDto(active) }
    }

    suspend fun deleteLesson(user: UserDto, id: Long) = db.query {
        val lesson = Lessons.selectAll().where { Lessons.id eq id and Lessons.deletedAt.isNull() }.firstOrNull() ?: notFound("Занятие не найдено")
        if (user.role == Role.TEACHER && lesson[Lessons.teacherId] != user.id) forbidden("Это занятие другого преподавателя")
        if (Bookings.selectAll().where {
            Bookings.lessonId eq id and (Bookings.status inList listOf(BookingStatus.ACTIVE.name, BookingStatus.WAITING.name))
        }.count() > 0) conflict("Сначала отмените записи на занятие")
        Lessons.update({ Lessons.id eq id }) { it[deletedAt] = Instant.now(); it[updatedAt] = Instant.now() }
    }

    suspend fun createMaterial(user: UserDto, request: CreateMaterialRequest): MaterialDto = db.query {
        val teacherId = if (user.role == Role.TEACHER) user.id else request.teacherId ?: user.id
        if (user.role == Role.TEACHER && request.teacherId != null && request.teacherId != user.id) forbidden("Нельзя назначить методичку другому преподавателю")
        if (!request.pdfUrl.startsWith("https://") && !request.pdfUrl.startsWith("http://")) badRequest("Нужна ссылка http/https", "pdfUrl")
        val id = Materials.insertAndGetId {
            it[title] = requiredText(request.title, "title")
            it[pdfUrl] = request.pdfUrl
            it[createdBy] = teacherId
        }
        Materials.selectAll().where { Materials.id eq id }.first().toMaterialDto()
    }

    suspend fun updateMaterial(user: UserDto, id: Long, request: UpdateMaterialRequest): MaterialDto = db.query {
        val current = Materials.selectAll().where { Materials.id eq id and Materials.deletedAt.isNull() }.firstOrNull() ?: notFound("Методичка не найдена")
        if (user.role == Role.TEACHER && current[Materials.createdBy] != user.id) forbidden("Это методичка другого преподавателя")
        Materials.update({ Materials.id eq id }) {
            request.title?.let { value -> it[title] = requiredText(value, "title") }
            request.pdfUrl?.let { value ->
                if (!value.startsWith("https://") && !value.startsWith("http://")) badRequest("Нужна ссылка http/https", "pdfUrl")
                it[pdfUrl] = value
            }
        }
        Materials.selectAll().where { Materials.id eq id }.first().toMaterialDto()
    }

    suspend fun deleteMaterial(user: UserDto, id: Long) = db.query {
        val current = Materials.selectAll().where { Materials.id eq id and Materials.deletedAt.isNull() }.firstOrNull() ?: notFound("Методичка не найдена")
        if (user.role == Role.TEACHER && current[Materials.createdBy] != user.id) forbidden("Это методичка другого преподавателя")
        Materials.update({ Materials.id eq id }) { it[deletedAt] = Instant.now() }
    }

    private fun activeParent(id: Long) {
        val user = Users.selectAll().where { Users.id eq id and Users.deletedAt.isNull() }.firstOrNull() ?: notFound("Родитель не найден")
        if (user[Users.role] != Role.PARENT.name || user[Users.status] != "ACTIVE") badRequest("Выбранный пользователь не является активным родителем", "parentId")
    }

    private fun activeTeacher(id: Long) {
        val user = Users.selectAll().where { Users.id eq id and Users.deletedAt.isNull() }.firstOrNull() ?: notFound("Преподаватель не найден")
        if (user[Users.role] != Role.TEACHER.name || user[Users.status] != "ACTIVE") badRequest("Выбранный пользователь не является активным преподавателем", "teacherId")
    }

    private fun checkGroup(id: Long, birthDate: LocalDate) {
        val group = Groups.selectAll().where { Groups.id eq id and Groups.deletedAt.isNull() }.firstOrNull() ?: notFound("Группа не найдена")
        val age = Period.between(birthDate, LocalDate.now(config.timeZone)).years
        val actual = when (age) {
            in 6..9 -> AgeCategory.JUNIOR
            in 10..12 -> AgeCategory.MIDDLE
            in 13..14 -> AgeCategory.SENIOR
            else -> null
        }
        if (actual?.name != group[Groups.ageCategory]) conflict("Возраст ребёнка не соответствует возрастной категории группы", "groupId")
    }

    private fun requiredText(value: String, field: String) = value.trim().takeIf { it.length >= 2 } ?: badRequest("Заполните поле", field)
}
