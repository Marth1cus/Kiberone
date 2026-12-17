package com.kiberzapis.server.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object RecoverySecurity {
    private val random = SecureRandom()

    fun newCode(): String = "%06d".format(random.nextInt(1_000_000))

    fun newResetToken(): String = ByteArray(32)
        .also(random::nextBytes)
        .let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }

    fun emailHash(secret: String, email: String): String = hmac(secret, "email:$email")

    fun codeHash(secret: String, email: String, code: String): String = hmac(secret, "code:$email:$code")

    fun resetTokenHash(secret: String, token: String): String = hmac(secret, "reset:$token")

    fun hashesEqual(stored: String, actual: String): Boolean = MessageDigest.isEqual(
        stored.toByteArray(Charsets.UTF_8),
        actual.toByteArray(Charsets.UTF_8),
    )

    private fun hmac(secret: String, value: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
