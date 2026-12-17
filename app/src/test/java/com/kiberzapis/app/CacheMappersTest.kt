package com.kiberzapis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.kiberzapis.app.data.remote.ChildDto
import com.kiberzapis.app.data.remote.LessonDto
import com.kiberzapis.app.data.repository.toEntity

class CacheMappersTest {
    @Test
    fun lessonUtcIsConvertedToMoscowForExistingScreens() {
        val lesson = LessonDto(
            id = 10,
            groupId = 2,
            groupName = "Python 10–12",
            teacherId = 3,
            teacherName = "Алексей Соколов",
            topicId = 4,
            topic = "Функции",
            module = "Модуль 2",
            description = "Практика",
            startsAt = "2026-12-04T13:00:00Z",
            endsAt = "2026-12-04T14:30:00Z",
            room = "1",
            capacity = 8,
            activeBookings = 5,
            freeSeats = 3,
            status = "SCHEDULED"
        ).toEntity()

        assertEquals("2026-12-04", lesson.date)
        assertEquals("16:00", lesson.startTime)
        assertEquals("17:30", lesson.endTime)
        assertEquals(2, lesson.groupId)
        assertEquals(4, lesson.topicId)
        assertEquals(5, lesson.activeBookings)
    }

    @Test
    fun childBirthDateUsesDisplayFormatAndOptionalGroup() {
        val child = ChildDto(
            id = 7,
            parentId = 1,
            parentName = "Анна Смирнова",
            fullName = "Миша Смирнов",
            birthDate = "2016-05-14",
            age = 10,
            groupId = null,
            groupName = null
        ).toEntity()

        assertEquals("14.05.2016", child.birthDate)
        assertEquals("Анна Смирнова", child.parentName)
        assertEquals("", child.groupName)
        assertNull(child.groupId)
    }
}
