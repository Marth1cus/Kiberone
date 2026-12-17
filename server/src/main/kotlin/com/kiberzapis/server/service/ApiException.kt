package com.kiberzapis.server.service

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class ApiException(
    val status: HttpStatusCode,
    val code: String,
    override val message: String,
    val fieldErrors: Map<String, String> = emptyMap(),
) : RuntimeException(message) {
    fun response() = ErrorResponse(code, message, fieldErrors)
}

fun badRequest(message: String, field: String? = null): Nothing =
    throw ApiException(HttpStatusCode.BadRequest, "VALIDATION_ERROR", message, field?.let { mapOf(it to message) } ?: emptyMap())

fun notFound(message: String = "Объект не найден"): Nothing =
    throw ApiException(HttpStatusCode.NotFound, "NOT_FOUND", message)

fun forbidden(message: String = "Недостаточно прав"): Nothing =
    throw ApiException(HttpStatusCode.Forbidden, "FORBIDDEN", message)

fun conflict(message: String, field: String? = null): Nothing =
    throw ApiException(HttpStatusCode.Conflict, "CONFLICT", message, field?.let { mapOf(it to message) } ?: emptyMap())
