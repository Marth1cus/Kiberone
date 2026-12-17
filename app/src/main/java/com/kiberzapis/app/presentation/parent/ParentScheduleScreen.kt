package com.kiberzapis.app.presentation.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.domain.BookingPolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.KiberzapisBlack
import com.kiberzapis.app.presentation.theme.KiberzapisYellow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun ParentScheduleScreen(state: AppUiState, onLesson: (Long) -> Unit) {
    val user = state.currentUser ?: return
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedGroup by remember { mutableStateOf("Все группы") }
    var weekMode by remember { mutableStateOf(true) }
    var onlyAvailable by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val groups = listOf("Все группы") + state.lessons.map { it.groupName }.distinct().sorted()
    val childIds = state.children.filter { it.parentId == user.userId }.map { it.childId }.toSet()
    val today = LocalDate.now()
    val now = LocalDateTime.now()
    val lessons = state.lessons.filter { lesson ->
        val date = lesson.date.asDate()
        val start = runCatching { LocalDateTime.of(date, LocalTime.parse(lesson.startTime)) }.getOrNull()
        val notPast = start?.isAfter(now.minusHours(2)) == true
        val freeSeats = BookingPolicy.freeSeats(lesson.capacity, lesson.activeBookings)
        val matchesSearch = query.isBlank() || listOf(lesson.topic, lesson.title, lesson.groupName, lesson.teacherName)
            .any { it.contains(query.trim(), ignoreCase = true) }
        val matchesPeriod = when {
            weekMode -> date != null && !date.isBefore(today) && !date.isAfter(today.plusDays(6))
            selectedDate != null -> date == selectedDate
            else -> true
        }
        notPast && matchesPeriod && matchesSearch &&
            (selectedGroup == "Все группы" || lesson.groupName == selectedGroup) &&
            (!onlyAvailable || freeSeats > 0)
    }.sortedBy { it.date + it.startTime }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Расписание", "Найдите подходящее занятие")
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Тема, группа или преподаватель",
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = weekMode,
                    onClick = { weekMode = true; selectedDate = null },
                    label = { Text("На неделю") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                )
            }
            item {
                FilterChip(
                    selected = !weekMode,
                    onClick = { weekMode = false },
                    label = { Text("По дням") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                )
            }
            item {
                FilterChip(
                    selected = onlyAvailable,
                    onClick = { onlyAvailable = !onlyAvailable },
                    label = { Text("Есть места") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { item ->
                FilterChip(
                    selected = selectedGroup == item,
                    onClick = { selectedGroup = item },
                    label = { Text(item) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                )
            }
        }
        if (!weekMode) {
            LazyRow(
                modifier = Modifier.padding(top = 14.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items((0L..7L).toList()) { offset ->
                    val date = today.plusDays(offset)
                    DayCard(date, selectedDate == date) { selectedDate = if (selectedDate == date) null else date }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lessons.isEmpty()) {
                item {
                    EmptyState(
                        if (state.lessons.isEmpty()) "Расписание пока пусто" else "Занятия не найдены",
                        if (state.lessons.isEmpty()) "Менеджер скоро добавит новые занятия" else "Измените запрос, день или фильтры",
                        Icons.Default.CalendarToday,
                    )
                }
            } else {
                items(lessons, key = { it.lessonId }) { lesson ->
                    val booking = state.bookings.firstOrNull {
                        it.lessonId == lesson.lessonId && it.childId in childIds && it.status != BookingStatus.CANCELLED
                    }
                    val freeSeats = BookingPolicy.freeSeats(lesson.capacity, lesson.activeBookings)
                    LessonCard(lesson, freeSeats, booking) { onLesson(lesson.lessonId) }
                }
            }
        }
    }
}

@Composable
private fun DayCard(date: LocalDate, selected: Boolean, onClick: () -> Unit) {
    AppCard(
        onClick = onClick,
        modifier = Modifier.width(62.dp),
        containerColor = if (selected) KiberzapisYellow else MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.toString().toShortDay(), style = MaterialTheme.typography.labelMedium)
            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}
