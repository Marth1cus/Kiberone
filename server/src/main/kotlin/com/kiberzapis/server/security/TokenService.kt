package com.kiberzapis.server.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.kiberzapis.server.config.AppConfig
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

class TokenService(private val config: AppConfig) {
    private val algorithm = Algorithm.HMAC256(config.jwtSecret)
    private val random = SecureRandom()

    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .build()

    fun accessToken(userId: Long, sessionId: UUID): Pair<String, Instant> {
        val expiresAt = Instant.now().plusSeconds(config.accessMinutes * 60)
        val token = JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(userId.toString())
            .withClaim("userId", userId)
            .withClaim("sessionId", sessionId.toString())
            .withIssuedAt(Date())
            .withExpiresAt(Date.from(expiresAt))
            .sign(algorithm)
        return token to expiresAt
    }

    fun refreshToken(): String {
        val bytes = ByteArray(48).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun refreshHash(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }

    fun refreshExpiry(): Instant = Instant.now().plusSeconds(config.refreshDays * 24 * 60 * 60)
}
