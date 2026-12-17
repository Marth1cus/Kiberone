package com.kiberzapis.app.presentation.common

import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.domain.ChildProfilePolicy
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val russian = Locale("ru")
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", russian)
private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", russian)
private val shortDay = DateTimeFormatter.ofPattern("E", russian)

fun String.asDate(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()
fun String.toDayMonth(): String = asDate()?.format(dayMonth) ?: this
fun String.toFullDate(): String = asDate()?.format(fullDate) ?: this
fun String.toShortDay(): String = asDate()?.format(shortDay)?.replaceFirstChar { it.uppercase() } ?: this
fun String.dayLabel(): String = when (asDate()) {
    LocalDate.now() -> "Сегодня"
    LocalDate.now().plusDays(1) -> "Завтра"
    else -> toDayMonth()
}

fun pluralSeats(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "$count место"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count места"
    else -> "$count мест"
}

fun ChildEntity.currentAge(): Int = ChildProfilePolicy.calculateAge(birthDate) ?: age

fun ageLabel(age: Int): String = when {
    age % 10 == 1 && age % 100 != 11 -> "$age год"
    age % 10 in 2..4 && age % 100 !in 12..14 -> "$age года"
    else -> "$age лет"
}
