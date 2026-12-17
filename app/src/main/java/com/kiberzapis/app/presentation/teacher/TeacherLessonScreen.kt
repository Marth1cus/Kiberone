package com.kiberzapis.app.presentation.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.*
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun TeacherLessonScreen(
    state: AppUiState,
    lessonId: Long,
    onBack: () -> Unit,
    onSaveGrade: (GradeEntity) -> Unit,
    onCyberons: (Long, Int, String) -> Unit
) {
    val lesson = state.lessons.firstOrNull { it.lessonId == lessonId }
    if (lesson == null) {
        Column { ScreenHeader("Журнал", onBack = onBack); EmptyState("Занятие не найдено", "Вернитесь к расписанию") }
        return
    }
    val openUri = rememberSafeUriOpener()
    val bookings = state.bookings.filter { it.lessonId == lessonId && it.status == BookingStatus.ACTIVE }
    val waiting = state.bookings.count { it.lessonId == lessonId && it.status == BookingStatus.WAITING }
    var cyberonTarget by remember { mutableStateOf<ChildEntity?>(null) }
    var cyberonPositive by remember { mutableStateOf(true) }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 28.dp)) {
        item { ScreenHeader("Журнал занятия", lesson.groupName, onBack) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                AppCard(containerColor = KiberzapisYellow) {
                    Column(Modifier.padding(18.dp)) {
                        Text(lesson.topic, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("${lesson.date.toFullDate()} · ${lesson.startTime}–${lesson.endTime}", style = MaterialTheme.typography.bodyLarge)
                        Text("Кабинет ${lesson.room} · ${bookings.size} учеников", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (lesson.materialsUrl.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    AppCard(onClick = { openUri(lesson.materialsUrl) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PictureAsPdf, null, tint = KiberzapisRed)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Методические материалы", style = MaterialTheme.typography.labelLarge)
                                Text("Открыть PDF по ссылке", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.OpenInNew, null)
                        }
                    }
                }
                SectionTitle("Посещаемость и оценки")
                if (waiting > 0) {
                    InfoPill("В листе ожидания: $waiting", Icons.Default.HourglassTop, KiberzapisOrange, Color(0xFFFFF0E3))
                }
                if (bookings.isEmpty()) EmptyState("Нет записанных детей", "Журнал станет доступен после записи", Icons.Default.Groups)
            }
        }
        items(bookings, key = { it.bookingId }) { booking ->
            val child = state.children.firstOrNull { it.childId == booking.childId } ?: return@items
            val grade = state.grades.firstOrNull { it.childId == child.childId && it.lessonId == lessonId }
            StudentJournalCard(
                child = child,
                lesson = lesson,
                grade = grade,
                balance = state.transactions.filter { it.childId == child.childId }.sumOf { it.amount },
                onSaveGrade = onSaveGrade,
                onCyberons = { positive ->
                    cyberonTarget = child
                    cyberonPositive = positive
                }
            )
        }
    }

    cyberonTarget?.let { child ->
        CyberonsDialog(child, cyberonPositive, { cyberonTarget = null }) { amount, reason ->
            onCyberons(child.childId, amount, reason)
            cyberonTarget = null
        }
    }
}

@Composable
private fun StudentJournalCard(
    child: ChildEntity,
    lesson: LessonEntity,
    grade: GradeEntity?,
    balance: Int,
    onSaveGrade: (GradeEntity) -> Unit,
    onCyberons: (Boolean) -> Unit
) {
    var attended by remember(child.childId, grade?.gradeId) { mutableStateOf(grade?.attended ?: true) }
    var score by remember(child.childId, grade?.gradeId) { mutableIntStateOf(grade?.score?.takeIf { it in 1..5 } ?: 5) }
    var comment by remember(child.childId, grade?.gradeId) { mutableStateOf(grade?.comment.orEmpty()) }

    AppCard(Modifier.padding(horizontal = 20.dp, vertical = 7.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(child.name, color = KiberzapisPurple)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(child.name, style = MaterialTheme.typography.titleMedium)
                    Text("${ageLabel(child.currentAge())} · баланс $balance киберонов", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Присутствовал(а)", style = MaterialTheme.typography.labelLarge)
                    Text("Учитывается в посещаемости", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = attended, onCheckedChange = { attended = it })
            }
            if (attended) {
                Spacer(Modifier.height(12.dp))
                Text("Оценка за занятие", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                ScoreSelector(score) { score = it }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text("Комментарий родителю") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Сохранить в журнал", {
                onSaveGrade(GradeEntity(grade?.gradeId ?: 0, child.childId, lesson.lessonId, lesson.topic, score, attended, comment.trim(), lesson.date))
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onCyberons(true) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Text("Начислить")
                }
                OutlinedButton(onClick = { onCyberons(false) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Remove, null, modifier = Modifier.size(18.dp))
                    Text("Списать", color = KiberzapisRed)
                }
            }
        }
    }
}

@Composable
private fun ScoreSelector(score: Int, onScore: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..5).forEach { value ->
            Box(
                Modifier
                    .size(44.dp)
                    .background(if (score == value) KiberzapisYellow else MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    .clickable { onScore(value) },
                contentAlignment = Alignment.Center
            ) {
                Text("$value", style = MaterialTheme.typography.titleMedium, fontWeight = if (score == value) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun CyberonsDialog(child: ChildEntity, positive: Boolean, onDismiss: () -> Unit, onSave: (Int, String) -> Unit) {
    var amount by remember { mutableStateOf("10") }
    var reason by remember { mutableStateOf(if (positive) "Активность на занятии" else "Корректировка баланса") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (positive) "Начислить кибероны" else "Списать кибероны") },
        text = {
            Column {
                Text(child.name, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("Количество") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(reason, { reason = it }, label = { Text("Причина") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = amount.toIntOrNull() ?: 0
                    onSave(if (positive) value else -value, reason)
                },
                enabled = (amount.toIntOrNull() ?: 0) > 0 && reason.isNotBlank()
            ) { Text("Подтвердить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
