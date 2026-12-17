package com.kiberzapis.server.service

import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import com.kiberzapis.server.db.NotificationSettings
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.db.insertAndGetId
import com.kiberzapis.server.model.CreateUserRequest
import com.kiberzapis.server.model.NotificationSettingsDto
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.UpdateProfileRequest
import com.kiberzapis.server.model.UpdateUserRequest
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.model.toUserDto
import com.kiberzapis.server.security.Passwords
import java.time.Instant

class UserService(
    private val db: TransactionalDatabase,
    private val passwords: Passwords,
    private val auth: AuthService,
    private val data: DataService,
) {
    suspend fun create(request: CreateUserRequest): UserDto = db.query {
        val email = request.email?.takeIf(String::isNotBlank)?.let(::validateEmail)
        val phone = request.phone?.takeIf(String::isNotBlank)?.let(::normalizePhone)
        if (email == null && phone == null) badRequest("Укажите email или телефон", "identifier")
        val password = validatePassword(request.password)
        checkUnique(email, phone)
        val role = request.role
        val id = Users.insertAndGetId {
            it[fullName] = validateFullName(request.fullName)
            it[Users.email] = email
            it[Users.phone] = phone
            it[passwordHash] = passwords.hash(password)
            it[Users.role] = role.name
            it[status] = UserStatus.ACTIVE.name
            it[bio] = request.bio.trim()
            it[experience] = request.experience.trim()
            it[wishes] = request.wishes.trim()
        }
        NotificationSettings.insertIgnore { it[userId] = id }
        Users.selectAll().where { Users.id eq id }.first().toUserDto()
    }

    suspend fun updateProfile(userId: Long, request: UpdateProfileRequest): UserDto = db.query {
        val row = Users.selectAll().where { Users.id eq userId and Users.deletedAt.isNull() }.firstOrNull()
            ?: notFound("Пользователь не найден")
        val phone = request.phone?.takeIf(String::isNotBlank)?.let(::normalizePhone)
        checkUnique(phone = phone, exceptId = userId)
        val newPassword = request.newPassword?.let(::validatePassword)
        if (newPassword != null) {
            val currentPassword = request.currentPassword
                ?: badRequest("Для смены пароля введите текущий пароль", "currentPassword")
            if (!passwords.verify(currentPassword, row[Users.passwordHash])) {
                throw ApiException(io.ktor.http.HttpStatusCode.BadRequest, "INVALID_PASSWORD", "Текущий пароль неверен", mapOf("currentPassword" to "Неверный пароль"))
            }
        }
        Users.update({ Users.id eq userId }) {
            request.fullName?.let { name -> it[fullName] = validateFullName(name) }
            if (request.phone != null) it[Users.phone] = phone
            newPassword?.let { password ->
                it[passwordHash] = passwords.hash(password)
                it[mustChangePassword] = false
            }
            request.bio?.let { value -> it[bio] = value.trim() }
            request.experience?.let { value -> it[experience] = value.trim() }
            request.wishes?.let { value -> it[wishes] = value.trim() }
            it[updatedAt] = Instant.now()
        }
        if (newPassword != null) auth.run { revokeSessions(userId) }
        Users.selectAll().where { Users.id eq userId }.first().toUserDto()
    }

    suspend fun update(managerId: Long, id: Long, request: UpdateUserRequest): UserDto = db.query {
        val row = data.run { userRow(id) }
        if (id == managerId && (request.role != null || request.status != null || request.newPassword != null)) {
            badRequest("Роль, блокировка и пароль своего аккаунта меняются через профиль или другого менеджера")
        }
        val email = request.email?.takeIf(String::isNotBlank)?.let(::validateEmail)
        val phone = request.phone?.takeIf(String::isNotBlank)?.let(::normalizePhone)
        checkUnique(email, phone, id)
        val role = request.role
        val status = request.status
        val password = request.newPassword?.let(::validatePassword)
        Users.update({ Users.id eq id }) {
            request.fullName?.let { name -> it[fullName] = validateFullName(name) }
            if (request.email != null) it[Users.email] = email
            if (request.phone != null) it[Users.phone] = phone
            role?.let { value -> it[Users.role] = value.name }
            status?.let { value -> it[Users.status] = value.name }
            password?.let { value ->
                it[passwordHash] = passwords.hash(value)
                it[mustChangePassword] = true
            }
            request.bio?.let { value -> it[bio] = value.trim() }
            request.experience?.let { value -> it[experience] = value.trim() }
            request.wishes?.let { value -> it[wishes] = value.trim() }
            it[updatedAt] = Instant.now()
        }
        if (status == UserStatus.BLOCKED || password != null || (role != null && role.name != row[Users.role])) {
            auth.run { revokeSessions(id) }
        }
        Users.selectAll().where { Users.id eq id }.first().toUserDto()
    }

    suspend fun delete(managerId: Long, id: Long): UserDto = db.query {
        if (id == managerId) badRequest("Нельзя удалить собственный аккаунт")
        data.run { userRow(id) }
        Users.update({ Users.id eq id }) {
            it[deletedAt] = Instant.now()
            it[updatedAt] = Instant.now()
            it[deviceToken] = null
        }
        auth.run { revokeSessions(id) }
        Users.selectAll().where { Users.id eq id }.first().toUserDto()
    }

    suspend fun updateSettings(userId: Long, request: NotificationSettingsDto): NotificationSettingsDto = db.query {
        NotificationSettings.insertIgnore { it[NotificationSettings.userId] = userId }
        NotificationSettings.update({ NotificationSettings.userId eq userId }) {
            it[lessonsEnabled] = request.lessonsEnabled
            it[cyberonsEnabled] = request.cyberonsEnabled
            it[reviewsEnabled] = request.reviewsEnabled
            it[updatedAt] = Instant.now()
        }
        NotificationSettings.selectAll().where { NotificationSettings.userId eq userId }.first().let {
            NotificationSettingsDto(it[NotificationSettings.lessonsEnabled], it[NotificationSettings.cyberonsEnabled], it[NotificationSettings.reviewsEnabled])
        }
    }

    private fun checkUnique(email: String? = null, phone: String? = null, exceptId: Long? = null) {
        val notSelf: Op<Boolean> = exceptId?.let { Users.id neq it } ?: Op.TRUE
        if (email != null && Users.selectAll().where {
            Users.deletedAt.isNull() and notSelf and (Users.email.lowerCase() eq email)
        }.count() > 0) conflict("Пользователь с таким email уже существует", "email")
        if (phone != null && Users.selectAll().where {
            Users.deletedAt.isNull() and notSelf and (Users.phone eq phone)
        }.count() > 0) conflict("Этот телефон уже привязан к другому пользователю", "phone")
    }
}
