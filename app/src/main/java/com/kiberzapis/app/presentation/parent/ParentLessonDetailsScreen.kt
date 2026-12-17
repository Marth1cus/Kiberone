package com.kiberzapis.app.presentation.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.domain.BookingPolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun ParentLessonDetailsScreen(
    state: AppUiState,
    lessonId: Long,
    onBack: () -> Unit,
    onBook: (Long, Long) -> Unit
) {
    val lesson = state.lessons.firstOrNull { it.lessonId == lessonId }
    val user = state.currentUser ?: return
    if (lesson == null) {
        Column { ScreenHeader("Занятие", onBack = onBack); EmptyState("Занятие не найдено", "Возможно, оно было удалено менеджером") }
        return
    }
    val children = state.children.filter { it.parentId == user.userId }
    var selectedChild by remember { mutableLongStateOf(children.firstOrNull()?.childId ?: 0) }
    LaunchedEffect(children) {
        if (children.none { it.childId == selectedChild }) selectedChild = children.firstOrNull()?.childId ?: 0
    }
    val booking = state.bookings.firstOrNull { it.lessonId == lessonId && it.childId == selectedChild && it.status != BookingStatus.CANCELLED }
    val free = BookingPolicy.freeSeats(lesson.capacity, lesson.activeBookings)
    val upcoming = runCatching { BookingPolicy.isUpcoming(lesson.date, lesson.startTime) }.getOrDefault(false)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 20.dp)) {
            item { ScreenHeader("Занятие", lesson.title, onBack) }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    AppCard(containerColor = KiberzapisYellow) {
                        Column(Modifier.padding(20.dp)) {
                            Text(lesson.module, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(8.dp))
                            Text(lesson.topic, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                InfoPill(lesson.date.dayLabel(), Icons.Default.CalendarMonth, KiberzapisBlack, Color.White.copy(alpha = 0.7f))
                                InfoPill("${lesson.startTime}–${lesson.endTime}", Icons.Default.Schedule, KiberzapisBlack, Color.White.copy(alpha = 0.7f))
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    AppCard {
                        Column(Modifier.padding(18.dp)) {
                            LessonInfoRow(Icons.Default.Person, "Преподаватель", lesson.teacherName)
                            LessonInfoRow(Icons.Default.MeetingRoom, "Кабинет", lesson.room)
                            LessonInfoRow(Icons.Default.Groups, "Группа", "${lesson.groupName} · ${lesson.ageRange}")
                            LessonInfoRow(
                                Icons.Default.EventSeat,
                                "Свободные места",
                                when {
                                    lesson.isCancelled -> "Занятие отменено"
                                    free > 0 -> pluralSeats(free)
                                    else -> "Мест нет, доступен лист ожидания"
                                }
                            )
                        }
                    }
                    SectionTitle("О занятии")
                    Text(lesson.description, style = MaterialTheme.typography.bodyLarge)
                    if (lesson.skills.isNotBlank()) {
                        SectionTitle("Чему научится ребёнок")
                        AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                            Row(Modifier.padding(16.dp)) {
                                Icon(Icons.Default.Lightbulb, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Spacer(Modifier.width(12.dp))
                                Text(lesson.skills, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    if (children.isNotEmpty() && upcoming && !lesson.isCancelled) {
                        SectionTitle("Кого записать?")
                    }
                }
            }
            if (children.isNotEmpty() && upcoming && !lesson.isCancelled) {
                item { ChildSelector(children, selectedChild) { selectedChild = it } }
            }
            if (booking != null) {
                item {
                    AppCard(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), containerColor = if (booking.status == BookingStatus.ACTIVE) Color(0xFFE4F5ED) else Color(0xFFFFF0E3)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (booking.status == BookingStatus.ACTIVE) Icons.Default.CheckCircle else Icons.Default.HourglassTop, null, tint = if (booking.status == BookingStatus.ACTIVE) KiberzapisGreen else KiberzapisOrange)
                            Spacer(Modifier.width(12.dp))
                            Text(if (booking.status == BookingStatus.ACTIVE) "Ребёнок записан на это занятие" else "Ребёнок находится в листе ожидания", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
        Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                PrimaryButton(
                    text = when {
                        lesson.isCancelled -> "Занятие отменено"
                        !upcoming -> "Занятие уже прошло"
                        booking?.status == BookingStatus.ACTIVE -> "Вы записаны"
                        booking?.status == BookingStatus.WAITING -> "В листе ожидания"
                        children.isEmpty() -> "Добавьте ребёнка в профиле"
                        free == 0 -> "Встать в лист ожидания"
                        else -> "Записаться на занятие"
                    },
                    onClick = { onBook(lessonId, selectedChild) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = upcoming && !lesson.isCancelled && booking == null && selectedChild != 0L,
                    icon = if (free == 0) Icons.Default.HourglassTop else Icons.Default.Check
                )
            }
        }
    }
}

@Composable
private fun LessonInfoRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(118.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
