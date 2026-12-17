package com.kiberzapis.server.service

import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import com.kiberzapis.server.config.AppConfig
import com.kiberzapis.server.db.PasswordRecoveries
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.query
import com.kiberzapis.server.model.CompleteRecoveryRequest
import com.kiberzapis.server.model.PasswordRecoveryRequest
import com.kiberzapis.server.model.RecoveryAcceptedResponse
import com.kiberzapis.server.model.RecoveryTokenResponse
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.model.VerifyRecoveryCodeRequest
import com.kiberzapis.server.security.Passwords
import com.kiberzapis.server.security.RecoverySecurity
import java.time.Instant
import java.util.UUID

class PasswordRecoveryService(
    private val db: TransactionalDatabase,
    private val config: AppConfig,
    private val mailer: PasswordRecoveryMailer,
    private val auth: AuthService,
) {
    private val log = LoggerFactory.getLogger(PasswordRecoveryService::class.java)
    private val accepted = RecoveryAcceptedResponse(
        "Если аккаунт с таким email существует, код отправлен. Он действует ${config.recoveryCodeMinutes} минут.",
    )

    suspend fun requestCode(request: PasswordRecoveryRequest, remoteIp: String): RecoveryAcceptedResponse {
        val email = validateEmail(request.email)
        val now = Instant.now()
        val ip = remoteIp.take(64).ifBlank { "unknown" }
        val code = RecoverySecurity.newCode()
        val emailHash = RecoverySecurity.emailHash(config.jwtSecret, email)
        val pending = db.query {
            val recentForEmail = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.emailHash eq emailHash and
                    (PasswordRecoveries.createdAt greater now.minusSeconds(3600))
            }.count()
            val recentForIp = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.requestIp eq ip and
                    (PasswordRecoveries.createdAt greater now.minusSeconds(3600))
            }.count()
            val latest = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.emailHash eq emailHash
            }.orderBy(PasswordRecoveries.createdAt to SortOrder.DESC).limit(1).firstOrNull()
            val throttled = recentForEmail >= 5 || recentForIp >= 10 ||
                latest?.get(PasswordRecoveries.createdAt)?.isAfter(now.minusSeconds(60)) == true
            if (throttled) return@query null

            val user = Users.selectAll().where {
                Users.email.lowerCase() eq email and Users.deletedAt.isNull()
            }.firstOrNull()
            user?.let {
                PasswordRecoveries.update({
                    PasswordRecoveries.userId eq user[Users.id] and PasswordRecoveries.usedAt.isNull()
                }) { statement -> statement[usedAt] = now }
            }
            PasswordRecoveries.insert {
                it[id] = UUID.randomUUID()
                it[userId] = user?.get(Users.id)
                it[PasswordRecoveries.emailHash] = emailHash
                it[codeHash] = RecoverySecurity.codeHash(config.jwtSecret, email, code)
                it[requestIp] = ip
                it[expiresAt] = now.plusSeconds(config.recoveryCodeMinutes * 60)
                it[createdAt] = now
            }
            if (user != null && user[Users.status] == UserStatus.ACTIVE.name) PendingLetter(email, code) else null
        }
        if (pending != null) {
            runCatching { mailer.sendCode(pending.email, pending.code) }
                .onFailure { log.error("Не удалось отправить письмо восстановления", it) }
        }
        return accepted
    }

    suspend fun verifyCode(request: VerifyRecoveryCodeRequest): RecoveryTokenResponse {
        val email = validateEmail(request.email)
        val code = request.code.trim()
        val now = Instant.now()
        // Ошибка возвращается после коммита: иначе откат транзакции отменяет и счётчик попыток.
        val result = db.query {
            val recovery = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.emailHash eq RecoverySecurity.emailHash(config.jwtSecret, email) and
                    PasswordRecoveries.usedAt.isNull()
            }.orderBy(PasswordRecoveries.createdAt to SortOrder.DESC).limit(1).forUpdate().firstOrNull()
                ?: return@query null

            if (recovery[PasswordRecoveries.userId] == null ||
                recovery[PasswordRecoveries.verifiedAt] != null ||
                recovery[PasswordRecoveries.expiresAt] <= now ||
                recovery[PasswordRecoveries.attempts] >= 5
            ) return@query null

            val actualHash = RecoverySecurity.codeHash(config.jwtSecret, email, code)
            if (!RecoverySecurity.hashesEqual(recovery[PasswordRecoveries.codeHash], actualHash)) {
                PasswordRecoveries.update({ PasswordRecoveries.id eq recovery[PasswordRecoveries.id] }) {
                    it[attempts] = recovery[PasswordRecoveries.attempts] + 1
                    if (recovery[PasswordRecoveries.attempts] + 1 >= 5) it[usedAt] = now
                }
                return@query null
            }

            val token = RecoverySecurity.newResetToken()
            val tokenExpiry = now.plusSeconds(config.recoveryTokenMinutes * 60)
            PasswordRecoveries.update({ PasswordRecoveries.id eq recovery[PasswordRecoveries.id] }) {
                it[resetTokenHash] = RecoverySecurity.resetTokenHash(config.jwtSecret, token)
                it[resetTokenExpiresAt] = tokenExpiry
                it[verifiedAt] = now
            }
            RecoveryTokenResponse(token, tokenExpiry.toString())
        }
        return result ?: invalidCode()
    }

    suspend fun resetPassword(request: CompleteRecoveryRequest): RecoveryAcceptedResponse {
        validatePassword(request.newPassword)
        if (request.resetToken.isBlank()) badRequest(message = "Токен восстановления не передан")
        val now = Instant.now()
        db.query {
            val recovery = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.resetTokenHash eq RecoverySecurity.resetTokenHash(config.jwtSecret, request.resetToken) and
                    PasswordRecoveries.usedAt.isNull()
            }.forUpdate().firstOrNull() ?: invalidToken()
            val userId = recovery[PasswordRecoveries.userId]
            val tokenExpiry = recovery[PasswordRecoveries.resetTokenExpiresAt]
            if (userId == null || recovery[PasswordRecoveries.verifiedAt] == null ||
                tokenExpiry == null || tokenExpiry <= now
            ) invalidToken()

            Users.selectAll().where { Users.id eq userId and Users.deletedAt.isNull() }.firstOrNull()
                ?: invalidToken()
            Users.update({ Users.id eq userId }) {
                it[passwordHash] = Passwords.hash(request.newPassword)
                it[mustChangePassword] = false
                it[updatedAt] = now
            }
            with(auth) { revokeSessions(userId) }
            PasswordRecoveries.update({ PasswordRecoveries.userId eq userId and PasswordRecoveries.usedAt.isNull() }) {
                it[usedAt] = now
            }
        }
        return RecoveryAcceptedResponse("Пароль изменён. Теперь можно войти с новым паролем.")
    }

    private fun invalidCode(): Nothing = throw ApiException(
        HttpStatusCode.BadRequest,
        "INVALID_RECOVERY_CODE",
        "Код неверный или истёк. Запросите новый код.",
    )

    private fun invalidToken(): Nothing = throw ApiException(
        HttpStatusCode.BadRequest,
        "INVALID_RECOVERY_TOKEN",
        "Время восстановления истекло. Запросите новый код.",
    )

    private data class PendingLetter(val email: String, val code: String)
}
