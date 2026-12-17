package com.kiberzapis.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.kiberzapis.app.data.local.BookingEntity
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.data.local.Role
import com.kiberzapis.app.data.local.UserEntity
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.auth.WelcomeScreen
import com.kiberzapis.app.presentation.manager.ManagerDashboardScreen
import com.kiberzapis.app.presentation.manager.ManagerPeopleScreen
import com.kiberzapis.app.presentation.theme.KiberzapisTheme

class WelcomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginButtonOpensLogin() {
        var opened = false
        composeRule.setContent {
            KiberzapisTheme {
                WelcomeScreen(onLogin = { opened = true })
            }
        }
        composeRule.onNodeWithText("Войти в кабинет").performClick()
        assertTrue(opened)
    }

    @Test
    fun registrationIsNotAvailable() {
        composeRule.setContent {
            KiberzapisTheme {
                WelcomeScreen(onLogin = {})
            }
        }
        composeRule.onNodeWithText("Создать аккаунт").assertDoesNotExist()
        composeRule.onNodeWithText("Зарегистрироваться").assertDoesNotExist()
    }
}

class ManagerDashboardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun equalLessonAndBookingIdsDoNotCrashWhenScrolling() {
        val manager = UserEntity(1, "Главный менеджер", "manager@test.ru", role = Role.MANAGER)
        val lesson = LessonEntity(
            lessonId = 1,
            title = "Занятие",
            topic = "Основы программирования",
            module = "Модуль 1",
            description = "Описание",
            skills = "Навыки",
            direction = "",
            ageRange = "6–9",
            date = "2099-01-01",
            startTime = "10:00",
            endTime = "11:00",
            room = "101",
            teacherId = 2,
            teacherName = "Преподаватель",
            groupName = "Группа 6–9",
            capacity = 10,
        )
        val child = ChildEntity(
            childId = 1,
            parentId = 3,
            name = "Иван Петров",
            birthDate = "01.01.2015",
            age = 10,
            groupName = "Группа 6–9",
            direction = "",
        )
        val booking = BookingEntity(
            bookingId = 1,
            lessonId = 1,
            childId = 1,
            parentId = 3,
            createdAt = "2098-12-01T10:00:00Z",
            status = BookingStatus.ACTIVE,
        )
        composeRule.setContent {
            KiberzapisTheme {
                ManagerDashboardScreen(
                    state = AppUiState(
                        initialized = true,
                        currentUser = manager,
                        lessons = listOf(lesson),
                        children = listOf(child),
                        bookings = listOf(booking),
                    ),
                    onCancelBooking = {},
                    onCancelLesson = { _, _ -> },
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Иван Петров"))
        composeRule.onNodeWithText("Иван Петров").assertIsDisplayed()
    }
}

class ManagerRoleLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun managerRoleTitleStaysHorizontal() {
        val manager = UserEntity(1, "Главный менеджер", "manager@test.ru", role = Role.MANAGER)
        composeRule.setContent {
            KiberzapisTheme {
                ManagerPeopleScreen(
                    state = AppUiState(initialized = true, currentUser = manager, users = listOf(manager)),
                    onSaveUser = { _, _ -> },
                    onDeleteUser = {},
                    onSaveChild = {},
                    onDeleteChild = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Добавить").performClick()
        val managerLabel = composeRule.onNodeWithTag("userRoleLabel_MANAGER", useUnmergedTree = true)
        managerLabel.performScrollTo().assertIsDisplayed()
        val bounds = managerLabel.getUnclippedBoundsInRoot()
        assertTrue("Подпись роли не должна переноситься по буквам", bounds.right - bounds.left > bounds.bottom - bounds.top)
    }
}
