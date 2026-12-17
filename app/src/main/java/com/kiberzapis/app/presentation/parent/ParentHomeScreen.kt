package com.kiberzapis.app.presentation.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*
import java.time.LocalDateTime

@Composable
fun ParentHomeScreen(
    state: AppUiState,
    onLesson: (Long) -> Unit,
    onSchedule: () -> Unit,
    onWallet: () -> Unit,
    onTeachers: () -> Unit,
    onProgress: () -> Unit
) {
    val user = state.currentUser ?: return
    val children = state.children.filter { it.parentId == user.userId }
    var selectedChild by remember { mutableLongStateOf(children.firstOrNull()?.childId ?: 0) }
    LaunchedEffect(children) {
        if (children.none { it.childId == selectedChild }) selectedChild = children.firstOrNull()?.childId ?: 0
    }
    val now = LocalDateTime.now()
    val childBookings = state.bookings.filter { it.childId == selectedChild && it.status == BookingStatus.ACTIVE }
    val nextLesson = state.lessons.filter { lesson ->
        runCatching { LocalDateTime.of(java.time.LocalDate.parse(lesson.date), java.time.LocalTime.parse(lesson.startTime)).isAfter(now) }.getOrDefault(false) &&
            !lesson.isCancelled && childBookings.any { it.lessonId == lesson.lessonId }
    }.firstOrNull()
    val balance = state.transactions.filter { it.childId == selectedChild }.sumOf { it.amount }
    val latestGrade = state.grades
        .filter { it.childId == selectedChild && it.attended && it.score in 1..5 }
        .maxByOrNull { it.date }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            ScreenHeader("Привет, ${user.name.substringBefore(" ")}!", "Чем займёмся сегодня?")
        }
        if (children.isNotEmpty()) {
            item { ChildSelector(children, selectedChild) { selectedChild = it } }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionTitle("Ближайшее занятие", "Расписание", onSchedule)
                if (nextLesson != null) {
                    AppCard(onClick = { onLesson(nextLesson.lessonId) }, containerColor = KiberzapisYellow) {
                        Column(Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Bolt, null, tint = KiberzapisBlack)
                                Spacer(Modifier.width(8.dp))
                                Text(nextLesson.date.dayLabel().uppercase(), style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.weight(1f))
                                Text(nextLesson.startTime, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(nextLesson.topic, style = MaterialTheme.typography.headlineMedium)
                            Text(nextLesson.title, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(16.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MeetingRoom, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Кабинет ${nextLesson.room}", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowForward, null)
                            }
                        }
                    }
                } else {
                    AppCard {
                        EmptyState(
                            "Предстоящих записей нет",
                            if (children.isEmpty()) "Добавьте ребёнка в профиле, затем выберите занятие" else "Выберите подходящее занятие в расписании",
                            Icons.Default.EventAvailable
                        )
                    }
                }
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("Расписание", Icons.Default.CalendarMonth, onSchedule, Modifier.weight(1f))
                    QuickAction("Прогресс", Icons.Default.Insights, onProgress, Modifier.weight(1f))
                    QuickAction("Отзывы", Icons.Default.RateReview, onTeachers, Modifier.weight(1f))
                }
                SectionTitle("Кибероны", "История", onWallet)
                AppCard(onClick = onWallet, containerColor = KiberzapisOrange) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Баланс ребёнка", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.86f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MonetizationOn, null, tint = Color.White, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("$balance", style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Icon(Icons.Default.ArrowForwardIos, null, tint = Color.White)
                    }
                }
                SectionTitle("Последнее достижение")
                if (latestGrade != null) {
                    AppCard {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(50.dp).background(KiberzapisYellow, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                                Text("${latestGrade.score}", style = MaterialTheme.typography.headlineMedium)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(latestGrade.topic, style = MaterialTheme.typography.titleMedium)
                                Text(latestGrade.comment, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                Text(latestGrade.date.toDayMonth(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    AppCard { EmptyState("Пока без оценок", "После занятия здесь появится комментарий преподавателя", Icons.Default.EmojiEvents) }
                }
            }
        }
    }
}
