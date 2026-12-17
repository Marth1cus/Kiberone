package com.kiberzapis.server.security

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object Passwords {
    private const val MEMORY_KB = 19456
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private val random = SecureRandom()

    fun hash(password: String): String {
        val salt = ByteArray(16).also(random::nextBytes)
        val hash = hash(password, salt)
        return "argon2id$$MEMORY_KB$$ITERATIONS$$PARALLELISM$" +
            "${Base64.getEncoder().encodeToString(salt)}$${Base64.getEncoder().encodeToString(hash)}"
    }

    fun verify(password: String, encoded: String): Boolean = runCatching {
        val parts = encoded.split('$')
        require(parts.size == 6 && parts[0] == "argon2id")
        val salt = Base64.getDecoder().decode(parts[4])
        val expected = Base64.getDecoder().decode(parts[5])
        val actual = hash(
            password = password,
            salt = salt,
            memoryKb = parts[1].toInt(),
            iterations = parts[2].toInt(),
            parallelism = parts[3].toInt(),
        )
        MessageDigest.isEqual(expected, actual)
    }.getOrDefault(false)

    private fun hash(
        password: String,
        salt: ByteArray,
        memoryKb: Int = MEMORY_KB,
        iterations: Int = ITERATIONS,
        parallelism: Int = PARALLELISM,
    ): ByteArray {
        val parameters = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withSalt(salt)
            .withMemoryAsKB(memoryKb)
            .withIterations(iterations)
            .withParallelism(parallelism)
            .build()
        val result = ByteArray(32)
        Argon2BytesGenerator().apply {
            init(parameters)
            generateBytes(password.toByteArray(Charsets.UTF_8), result, 0, result.size)
        }
        return result
    }
}
