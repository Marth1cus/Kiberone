package com.kiberzapis.app.domain

import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object ChildProfilePolicy {
    // строгий режим не пропускает несуществующие даты вроде 31.02
    private val birthDateFormatter = DateTimeFormatter.ofPattern("dd.MM.uuuu")
        .withResolverStyle(ResolverStyle.STRICT)

    fun formatDateInput(raw: String): String {
        val digits = raw.filter(Char::isDigit).take(8)
        return buildString {
            digits.forEachIndexed { index, digit ->
                if (index == 2 || index == 4) append('.')
                append(digit)
            }
        }
    }

    fun parseBirthDate(value: String): LocalDate? = runCatching {
        LocalDate.parse(value, birthDateFormatter)
    }.getOrNull()

    fun toIsoDate(value: String): String? = parseBirthDate(value)?.toString()

    fun toDisplayDate(value: String): String = runCatching {
        LocalDate.parse(value).format(birthDateFormatter)
    }.getOrDefault(value)

    fun calculateAge(value: String, today: LocalDate = LocalDate.now()): Int? {
        val birthDate = parseBirthDate(value) ?: return null
        if (birthDate.isAfter(today)) return null
        return Period.between(birthDate, today).years
    }
}
