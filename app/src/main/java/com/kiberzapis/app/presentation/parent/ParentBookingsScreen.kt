package com.kiberzapis.app.presentation.parent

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.BookingEntity
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.domain.BookingPolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

private data class BookingLine(val booking: BookingEntity, val lesson: LessonEntity, val child: ChildEntity)

@Composable
fun ParentBookingsScreen(state: AppUiState, onCancel: (Long) -> Unit, onLesson: (Long) -> Unit) {
    val user = state.currentUser ?: return
    var upcomingTab by remember { mutableStateOf(true) }
    var cancelTarget by remember { mutableStateOf<BookingEntity?>(null) }
    val lines = state.bookings.filter { it.parentId == user.userId }.mapNotNull { booking ->
        val lesson = state.lessons.firstOrNull { it.lessonId == booking.lessonId } ?: return@mapNotNull null
        val child = state.children.firstOrNull { it.childId == booking.childId } ?: return@mapNotNull null
        BookingLine(booking, lesson, child)
    }
    val visible = lines.filter { line ->
        val upcoming = BookingPolicy.isUpcoming(line.lesson.date, line.lesson.startTime) && line.booking.status != BookingStatus.CANCELLED
        upcoming == upcomingTab
    }.sortedBy { it.lesson.date + it.lesson.startTime }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Мои записи", "Предстоящие и прошедшие занятия")
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = upcomingTab, onClick = { upcomingTab = true }, label = { Text("Предстоящие") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow))
            FilterChip(selected = !upcomingTab, onClick = { upcomingTab = false }, label = { Text("История") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow))
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (visible.isEmpty()) {
                item { EmptyState(if (upcomingTab) "Нет предстоящих занятий" else "История пока пуста", "Записывайтесь на занятия через расписание", Icons.Default.BookmarkBorder) }
            } else {
                items(visible, key = { it.booking.bookingId }) { line ->
                    BookingCard(line, onLesson) { cancelTarget = line.booking }
                }
            }
        }
    }
    cancelTarget?.let { booking ->
        ConfirmDialog(
            title = "Отменить запись?",
            text = "Место будет освобождено. Если есть лист ожидания, место перейдёт следующему ребёнку.",
            confirmText = "Отменить запись",
            onConfirm = { onCancel(booking.bookingId) },
            onDismiss = { cancelTarget = null }
        )
    }
}

@Composable
private fun BookingCard(line: BookingLine, onLesson: (Long) -> Unit, onCancel: () -> Unit) {
    val booking = line.booking
    val lesson = line.lesson
    val upcoming = BookingPolicy.isUpcoming(lesson.date, lesson.startTime)
    AppCard(onClick = { onLesson(lesson.lessonId) }) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(line.child.name, color = KiberzapisOrange)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(line.child.name, style = MaterialTheme.typography.labelLarge)
                    Text(lesson.date.dayLabel() + " · " + lesson.startTime, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when (booking.status) {
                    BookingStatus.ACTIVE -> InfoPill("Записан", color = KiberzapisGreen, background = Color(0xFFE4F5ED))
                    BookingStatus.WAITING -> InfoPill("Ожидание", color = KiberzapisOrange, background = Color(0xFFFFF0E3))
                    BookingStatus.CANCELLED -> InfoPill("Отменено", color = KiberzapisRed, background = Color(0xFFFFE9EC))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(lesson.topic, style = MaterialTheme.typography.titleMedium)
            Text("${lesson.title} · кабинет ${lesson.room}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (upcoming && booking.status != BookingStatus.CANCELLED) {
                val canCancel = booking.status == BookingStatus.WAITING || BookingPolicy.canCancel(lesson.date, lesson.startTime)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onCancel, enabled = canCancel, modifier = Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (canCancel) "Отменить запись" else "Отмена доступна за 4 часа и раньше")
                }
            }
        }
    }
}
