package com.kiberzapis.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object BookingPolicy {
    const val CANCELLATION_HOURS = 4L

    fun freeSeats(capacity: Int, activeBookings: Int): Int =
        (capacity - activeBookings).coerceAtLeast(0)

    fun canBook(existingBooking: Boolean, isCancelled: Boolean): Boolean =
        !existingBooking && !isCancelled

    fun canCancel(
        date: String,
        startTime: String,
        now: LocalDateTime = LocalDateTime.now(),
    ): Boolean {
        val lessonStart = lessonStart(date, startTime) ?: return false
        return !now.plusHours(CANCELLATION_HOURS).isAfter(lessonStart)
    }

    fun isUpcoming(date: String, startTime: String, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val lessonStart = lessonStart(date, startTime) ?: return false
        return lessonStart.isAfter(now)
    }

    private fun lessonStart(date: String, startTime: String): LocalDateTime? = runCatching {
        LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(startTime))
    }.getOrNull()
}
