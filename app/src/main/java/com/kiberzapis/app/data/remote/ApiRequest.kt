package com.kiberzapis.app.data.remote

import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

class ApiException(message: String, val httpCode: Int? = null, val apiCode: String? = null) : Exception(message)

private val errorJson = Json { ignoreUnknownKeys = true }

suspend fun <T> apiRequest(block: suspend () -> T): T = try {
    block()
} catch (error: HttpException) {
    val body = error.response()?.errorBody()?.string()
    val serverError = body?.let { runCatching { errorJson.decodeFromString<ApiErrorDto>(it) }.getOrNull() }
    val fieldMessage = serverError?.fieldErrors?.values?.firstOrNull()
    throw ApiException(fieldMessage ?: serverError?.message ?: defaultHttpMessage(error.code()), error.code(), serverError?.code)
} catch (_: IOException) {
    throw ApiException("Нет соединения с сервером. Изменения не сохранены — проверьте интернет и повторите попытку.")
}

private fun defaultHttpMessage(code: Int): String = when (code) {
    400 -> "Проверьте введённые данные"
    401 -> "Сессия истекла. Войдите снова"
    403 -> "Недостаточно прав для этого действия"
    404 -> "Данные не найдены. Обновите экран"
    409 -> "Действие конфликтует с актуальными данными на сервере"
    in 500..599 -> "Сервер временно недоступен. Попробуйте позже"
    else -> "Не удалось выполнить запрос (HTTP $code)"
}
