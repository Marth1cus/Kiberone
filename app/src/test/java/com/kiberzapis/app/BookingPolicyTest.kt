package com.kiberzapis.app

import org.junit.Assert.*
import org.junit.Test
import com.kiberzapis.app.domain.BookingPolicy
import java.time.LocalDateTime

class BookingPolicyTest {
    private val now = LocalDateTime.of(2026, 11, 19, 12, 0)

    @Test
    fun freeSeatsNeverBecomesNegative() {
        assertEquals(2, BookingPolicy.freeSeats(8, 6))
        assertEquals(0, BookingPolicy.freeSeats(8, 9))
    }

    @Test
    fun duplicateOrCancelledLessonCannotBeBooked() {
        assertFalse(BookingPolicy.canBook(existingBooking = true, isCancelled = false))
        assertFalse(BookingPolicy.canBook(existingBooking = false, isCancelled = true))
        assertTrue(BookingPolicy.canBook(existingBooking = false, isCancelled = false))
    }

    @Test
    fun cancellationIsAllowedOnlyBeforeDeadline() {
        assertTrue(BookingPolicy.canCancel("2026-11-19", "16:01", now))
        assertFalse(BookingPolicy.canCancel("2026-11-19", "15:59", now))
        assertFalse(BookingPolicy.canCancel("2026-11-18", "18:00", now))
    }

    @Test
    fun upcomingLessonIsComparedWithDateAndTime() {
        assertTrue(BookingPolicy.isUpcoming("2026-11-19", "12:01", now))
        assertFalse(BookingPolicy.isUpcoming("2026-11-19", "11:59", now))
        assertTrue(BookingPolicy.isUpcoming("2026-11-20", "09:00", now))
    }

    @Test
    fun malformedServerDateDoesNotCrashBookingActions() {
        assertFalse(BookingPolicy.canCancel("not-a-date", "25:99", now))
        assertFalse(BookingPolicy.isUpcoming("2026-13-40", "12:00", now))
        assertFalse(BookingPolicy.isUpcoming("2026-11-20", "bad-time", now))
    }
}
