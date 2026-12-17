package com.kiberzapis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.kiberzapis.app.domain.ChildProfilePolicy
import java.time.LocalDate

class ChildProfilePolicyTest {
    @Test
    fun dateInputAcceptsDigitsAndAddsDots() {
        assertEquals("14.05.2016", ChildProfilePolicy.formatDateInput("14/05/2016"))
        assertEquals("14.05.20", ChildProfilePolicy.formatDateInput("14 05 20"))
        assertEquals("14.05.2016", ChildProfilePolicy.formatDateInput("14052016extra"))
    }

    @Test
    fun invalidCalendarDateIsRejected() {
        assertNull(ChildProfilePolicy.parseBirthDate("31.02.2016"))
        assertNull(ChildProfilePolicy.parseBirthDate("2016-05-14"))
    }

    @Test
    fun ageIsCalculatedBeforeAndAfterBirthday() {
        val today = LocalDate.of(2026, 11, 19)
        assertEquals(10, ChildProfilePolicy.calculateAge("14.05.2016", today))
        assertEquals(7, ChildProfilePolicy.calculateAge("22.12.2018", today))
    }

    @Test
    fun futureBirthDateHasNoAge() {
        val today = LocalDate.of(2026, 11, 19)
        assertNull(ChildProfilePolicy.calculateAge("20.11.2026", today))
    }
}
