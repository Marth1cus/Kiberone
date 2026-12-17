package com.kiberzapis.app.presentation.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.BookingEntity
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.domain.BookingPolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun ManagerDashboardScreen(
    state: AppUiState,
    onCancelBooking: (Long) -> Unit,
    onCancelLesson: (LessonEntity, Boolean) -> Unit
) {
    val user = state.currentUser ?: return
    val activeBookings = state.bookings.filter { it.status == BookingStatus.ACTIVE }
    val upcoming = state.lessons
        .filter { BookingPolicy.isUpcoming(it.date, it.startTime) && !it.isCancelled }
        .sortedBy { it.date + it.startTime }
    val capacity = upcoming.sumOf { it.capacity }.coerceAtLeast(1)
    val load = activeBookings.count { booking -> upcoming.any { it.lessonId == booking.lessonId } } * 100 / capacity
    val attendance = state.grades.let { grades -> if (grades.isEmpty()) 0 else grades.count { it.attended } * 100 / grades.size }
    val recentBookings = state.bookings
        .filter { it.status != BookingStatus.CANCELLED }
        .sortedByDescending { it.createdAt }
        .take(6)
    var bookingTarget by remember { mutableStateOf<BookingEntity?>(null) }
    var lessonTarget by remember { mutableStateOf<LessonEntity?>(null) }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 28.dp)) {
        item { ScreenHeader("Панель менеджера", user.name) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("${state.children.size}", "Детей", Icons.Default.ChildCare, Modifier.weight(1f), KiberzapisPurple)
                    StatCard("$load%", "Загрузка групп", Icons.Default.Groups, Modifier.weight(1f), KiberzapisOrange)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("${activeBookings.size}", "Активных записей", Icons.Default.Bookmark, Modifier.weight(1f), KiberzapisGreen)
                    StatCard("$attendance%", "Посещаемость", Icons.Default.FactCheck, Modifier.weight(1f))
                }
                SectionTitle("Ближайшие занятия")
            }
        }
        if (upcoming.isEmpty()) {
            item { EmptyState("Занятий пока нет", "Создайте темы, группы и первое занятие в разделах «Курсы» и «Занятия»", Icons.Default.EventAvailable) }
        }
        items(upcoming.take(4), key = { "lesson-${it.lessonId}" }) { lesson ->
            val count = activeBookings.count { it.lessonId == lesson.lessonId }
            AppCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lesson.topic, style = MaterialTheme.typography.titleMedium)
                            Text("${lesson.date.dayLabel()} · ${lesson.startTime} · ${lesson.teacherName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        InfoPill("$count/${lesson.capacity}", Icons.Default.Groups, KiberzapisBlack, KiberzapisYellow)
                    }
                    TextButton(onClick = { lessonTarget = lesson }, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Default.EventBusy, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Отменить занятие", color = KiberzapisRed)
                    }
                }
            }
        }
        item { Column(Modifier.padding(horizontal = 20.dp)) { SectionTitle("Последние записи") } }
        if (recentBookings.isEmpty()) {
            item { EmptyState("Записей пока нет", "Новые записи появятся здесь автоматически", Icons.Default.BookmarkBorder) }
        }
        items(recentBookings, key = { "booking-${it.bookingId}" }) { booking ->
            val child = state.children.firstOrNull { it.childId == booking.childId }
            val lesson = state.lessons.firstOrNull { it.lessonId == booking.lessonId }
            if (child != null && lesson != null) {
                AppCard(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(child.name, color = KiberzapisPurple)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(child.name, style = MaterialTheme.typography.labelLarge)
                            Text(lesson.topic, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            Text("${lesson.date.dayLabel()} · ${lesson.startTime}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { bookingTarget = booking }) { Icon(Icons.Default.Close, contentDescription = "Отменить запись", tint = KiberzapisRed) }
                    }
                }
            }
        }
    }

    bookingTarget?.let { booking ->
        ConfirmDialog("Отменить запись?", "Менеджер может отменить запись без ограничения по времени.", "Отменить запись", { onCancelBooking(booking.bookingId) }) { bookingTarget = null }
    }
    lessonTarget?.let { lesson ->
        ConfirmDialog("Отменить занятие?", "Все активные записи и лист ожидания также будут отменены.", "Отменить занятие", { onCancelLesson(lesson, true) }) { lessonTarget = null }
    }
}
