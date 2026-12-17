package com.kiberzapis.server.service

import com.kiberzapis.server.model.Role
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.Period
import java.time.ZoneId

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

fun normalizeEmail(value: String?): String? {
    val email = value?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    if (!EMAIL_REGEX.matches(email)) badRequest(message = "Введите корректный email")
    return email
}

fun normalizePhone(value: String?): String? {
    val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    var digits = raw.filter(Char::isDigit)
    if (digits.length == 11 && digits.startsWith('8')) digits = "7" + digits.drop(1)
    if (digits.length == 10 && digits.startsWith('9')) digits = "7$digits"
    val phone = "+$digits"
    if (!Regex("^\\+7\\d{10}$").matches(phone)) {
        badRequest(message = "Телефон должен быть российским номером, например +7 999 123-45-67")
    }
    return phone
}

fun validatePassword(value: String): String {
    if (value.length !in 8..128) badRequest(message = "Пароль должен содержать от 8 до 128 символов")
    return value
}

fun validateEmail(value: String): String = normalizeEmail(value) ?: badRequest(message = "Введите email")

inline fun <reified T : Enum<T>> parseEnum(value: String, field: String): T =
    enumValues<T>().firstOrNull { it.name.equals(value, ignoreCase = true) }
        ?: badRequest("Недопустимое значение $field", field)

fun validateName(value: String): String {
    val name = value.trim()
    if (name.length !in 2..150) badRequest(message = "ФИО должно содержать от 2 до 150 символов")
    return name
}

fun parseBirthDate(value: String, zone: ZoneId): LocalDate {
    val date = runCatching { LocalDate.parse(value) }.getOrElse {
        badRequest(message = "Дата рождения передаётся в формате ГГГГ-ММ-ДД")
    }
    val age = Period.between(date, LocalDate.now(zone)).years
    if (age !in 5..17) badRequest(message = "Возраст ребёнка должен быть от 5 до 17 лет")
    return date
}

fun parseInstant(value: String): Instant = runCatching { Instant.parse(value) }
    .recoverCatching { OffsetDateTime.parse(value).toInstant() }
    .getOrElse { badRequest(message = "Дата и время должны быть в формате ISO 8601") }

fun parseDateTime(value: String, field: String): OffsetDateTime = runCatching {
    OffsetDateTime.ofInstant(parseInstant(value), java.time.ZoneOffset.UTC)
}.getOrElse { badRequest("Некорректная дата и время", field) }

fun validateFullName(value: String): String = validateName(value)

fun validateRoom(room: String): String {
    val value = room.trim()
    if (value != "1") badRequest(message = "В учебной версии доступен только кабинет 1")
    return value
}

fun validateTeacherRole(role: Role) {
    if (role != Role.TEACHER) badRequest(message = "Выбранный пользователь не является преподавателем")
}
