package com.kiberzapis.server.service

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import com.kiberzapis.server.db.AuthSessions
import com.kiberzapis.server.db.NotificationSettings
import com.kiberzapis.server.db.TermsAcceptances
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.model.AuthResponse
import com.kiberzapis.server.model.LoginRequest
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.model.toUserDto
import com.kiberzapis.server.security.Passwords
import com.kiberzapis.server.security.TokenService
import java.time.Instant
import java.util.UUID

const val CURRENT_TERMS_VERSION = "2026-12-09"

class AuthService(
    private val db: TransactionalDatabase,
    private val tokens: TokenService,
    private val refreshDays: Long,
) {
    suspend fun login(request: LoginRequest): AuthResponse {
        val identifier = request.identifier.trim()
        val user = db.query {
            val byEmail = if (identifier.contains("@")) normalizeEmail(identifier) else null
            val byPhone = runCatching { normalizePhone(identifier) }.getOrNull()
            val condition = when {
                byEmail != null -> Users.email.lowerCase() eq byEmail
                byPhone != null -> Users.phone eq byPhone
                else -> Op.FALSE
            }
            Users.selectAll().where { Users.deletedAt.isNull() and condition }.firstOrNull()
        } ?: throw ApiException(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS", "Неверный логин или пароль")

        if (user[Users.status] != UserStatus.ACTIVE.name) {
            throw ApiException(HttpStatusCode.Forbidden, "ACCOUNT_BLOCKED", "Аккаунт заблокирован менеджером")
        }
        if (!Passwords.verify(request.password, user[Users.passwordHash])) {
            throw ApiException(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS", "Неверный логин или пароль")
        }
        return issueSession(user, request.acceptedTermsVersion)
    }

    suspend fun refresh(refreshToken: String): AuthResponse {
        if (refreshToken.isBlank()) badRequest(message = "Передайте refreshToken")
        val now = Instant.now()
        val sessionId = db.query {
            val hash = tokens.refreshHash(refreshToken)
            val session = AuthSessions.selectAll().where { AuthSessions.refreshTokenHash eq hash }
                .forUpdate().firstOrNull()
                ?: throw ApiException(HttpStatusCode.Unauthorized, "INVALID_REFRESH_TOKEN", "Сессия недействительна, войдите снова")
            if (session[AuthSessions.revokedAt] != null || session[AuthSessions.expiresAt] <= now) {
                throw ApiException(HttpStatusCode.Unauthorized, "INVALID_REFRESH_TOKEN", "Сессия истекла, войдите снова")
            }
            val user = Users.selectAll().where {
                Users.id eq session[AuthSessions.userId] and Users.deletedAt.isNull()
            }.firstOrNull()
                ?: throw ApiException(HttpStatusCode.Unauthorized, "INVALID_REFRESH_TOKEN", "Пользователь не найден")
            if (user[Users.status] != UserStatus.ACTIVE.name) {
                throw ApiException(HttpStatusCode.Forbidden, "ACCOUNT_BLOCKED", "Аккаунт заблокирован менеджером")
            }
            val newToken = tokens.refreshToken()
            val newExpiry = tokens.refreshExpiry()
            AuthSessions.update({ AuthSessions.id eq session[AuthSessions.id] }) {
                it[refreshTokenHash] = tokens.refreshHash(newToken)
                it[expiresAt] = newExpiry
                it[lastUsedAt] = now
            }
            PendingTokens(user, session[AuthSessions.id], newToken, newExpiry)
        }
        return issueTokens(sessionId.user, sessionId.sessionId, sessionId.refreshToken, sessionId.refreshExpiresAt)
    }

    suspend fun logout(call: ApplicationCall) {
        val principal = call.principal<JWTPrincipal>() ?: return
        val sessionId = principal.payload.getClaim("sessionId").asString()?.let(UUID::fromString) ?: return
        val userId = principal.payload.getClaim("userId").asLong() ?: return
        db.query {
            AuthSessions.update({ AuthSessions.id eq sessionId and AuthSessions.revokedAt.isNull() }) {
                it[revokedAt] = Instant.now()
            }
            Users.update({ Users.id eq userId }) {
                it[deviceToken] = null
                it[deviceTokenUpdatedAt] = null
                it[updatedAt] = Instant.now()
            }
        }
    }

    suspend fun requireUser(call: ApplicationCall): UserDto {
        val principal = call.principal<JWTPrincipal>()
            ?: throw ApiException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Требуется вход")
        val userId = principal.payload.getClaim("userId").asLong()
        val sessionId = principal.payload.getClaim("sessionId").asString()?.let(UUID::fromString)
        if (userId == null || sessionId == null) {
            throw ApiException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", "Некорректный токен")
        }
        return db.query {
            val now = Instant.now()
            val session = AuthSessions.selectAll().where {
                (AuthSessions.id eq sessionId) and AuthSessions.revokedAt.isNull() and (AuthSessions.expiresAt greater now)
            }.firstOrNull()
            val user = Users.selectAll().where {
                (Users.id eq userId) and Users.deletedAt.isNull() and (Users.status eq UserStatus.ACTIVE.name)
            }.firstOrNull()
            if (session == null || user == null || session[AuthSessions.userId] != userId) {
                throw ApiException(HttpStatusCode.Unauthorized, "SESSION_REVOKED", "Сессия завершена, войдите снова")
            }
            user.toUserDto()
        }
    }

    fun org.jetbrains.exposed.sql.Transaction.revokeSessions(userId: Long) {
        AuthSessions.update({ AuthSessions.userId eq userId and AuthSessions.revokedAt.isNull() }) {
            it[revokedAt] = Instant.now()
        }
        Users.update({ Users.id eq userId }) {
            it[deviceToken] = null
            it[deviceTokenUpdatedAt] = null
        }
    }

    suspend fun revokeAllSessions(userId: Long) = db.query { revokeSessions(userId) }

    suspend fun updatePushToken(userId: Long, token: String) {
        val value = token.trim()
        if (value.length !in 10..4096) badRequest("Некорректный RuStore push-токен", "deviceToken")
        db.query {
            Users.update({ Users.id eq userId and Users.deletedAt.isNull() }) {
                it[deviceToken] = value
                it[deviceTokenUpdatedAt] = Instant.now()
                it[updatedAt] = Instant.now()
            }
        }
    }

    suspend fun requireRole(call: ApplicationCall, vararg roles: Role): UserDto {
        val user = requireUser(call)
        if (user.role !in roles) forbidden()
        return user
    }

    private suspend fun issueSession(user: ResultRow, acceptedTermsVersion: String?): AuthResponse {
        val refreshToken = tokens.refreshToken()
        val refreshExpiresAt = tokens.refreshExpiry()
        val sessionId = UUID.randomUUID()
        db.query {
            if (acceptedTermsVersion == CURRENT_TERMS_VERSION) {
                TermsAcceptances.insertIgnore {
                    it[userId] = user[Users.id]
                    it[version] = CURRENT_TERMS_VERSION
                    it[acceptedAt] = Instant.now()
                }
            } else if (TermsAcceptances.selectAll().where {
                    (TermsAcceptances.userId eq user[Users.id]) and
                        (TermsAcceptances.version eq CURRENT_TERMS_VERSION)
                }.empty()
            ) {
                if (acceptedTermsVersion != null) {
                    throw ApiException(HttpStatusCode.Conflict, "TERMS_VERSION_CHANGED", "Для принятия новой редакции соглашения обновите приложение")
                }
                throw ApiException(HttpStatusCode(428, "Precondition Required"), "TERMS_REQUIRED", "Ознакомьтесь с пользовательским соглашением и примите его")
            }
            AuthSessions.insert {
                it[id] = sessionId
                it[userId] = user[Users.id]
                it[refreshTokenHash] = tokens.refreshHash(refreshToken)
                it[expiresAt] = refreshExpiresAt
            }
            NotificationSettings.insertIgnore { it[userId] = user[Users.id] }
        }
        return issueTokens(user, sessionId, refreshToken, refreshExpiresAt)
    }

    private fun issueTokens(user: ResultRow, sessionId: UUID, refreshToken: String, refreshExpiresAt: Instant): AuthResponse {
        val (accessToken, accessExpiresAt) = tokens.accessToken(user[Users.id], sessionId)
        return AuthResponse(
            accessToken = accessToken,
            refreshToken = refreshToken,
            accessExpiresAt = accessExpiresAt.toString(),
            refreshExpiresAt = refreshExpiresAt.toString(),
            user = user.toUserDto(),
        )
    }

    private data class PendingTokens(
        val user: ResultRow,
        val sessionId: UUID,
        val refreshToken: String,
        val refreshExpiresAt: Instant,
    )
}

fun requireRole(user: UserDto, vararg roles: Role) {
    if (user.role !in roles) forbidden()
}
