package com.kiberzapis.app.presentation.teacher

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
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.domain.BookingPolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*
import java.time.LocalDate

@Composable
fun TeacherHomeScreen(state: AppUiState, onLesson: (Long) -> Unit) {
    val user = state.currentUser ?: return
    val today = LocalDate.now().toString()
    val lessons = state.lessons.filter { it.teacherId == user.userId && it.date == today && !it.isCancelled }
    val studentCount = state.bookings.count { booking ->
        booking.status == BookingStatus.ACTIVE && lessons.any { it.lessonId == booking.lessonId }
    }
    val openUri = rememberSafeUriOpener()

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 26.dp)) {
        item { ScreenHeader("Добрый день, ${user.name.substringBefore(" ")}!", "Ваши занятия на сегодня") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("${lessons.size}", "Занятий сегодня", Icons.Default.CalendarToday, Modifier.weight(1f))
                    StatCard("$studentCount", "Записано детей", Icons.Default.Groups, Modifier.weight(1f), KiberzapisPurple)
                }
                SectionTitle("Расписание на сегодня")
                if (lessons.isEmpty()) EmptyState("Сегодня занятий нет", "Полное расписание доступно во вкладке «Занятия»", Icons.Default.EventAvailable)
            }
        }
        items(lessons, key = { it.lessonId }) { lesson ->
            TeacherLessonCard(lesson, state, onLesson, onMaterials = { openUri(lesson.materialsUrl) })
        }
    }
}

@Composable
fun TeacherScheduleScreen(state: AppUiState, onLesson: (Long) -> Unit) {
    val user = state.currentUser ?: return
    var upcoming by remember { mutableStateOf(true) }
    val openUri = rememberSafeUriOpener()
    val lessons = state.lessons.filter { lesson ->
        lesson.teacherId == user.userId && BookingPolicy.isUpcoming(lesson.date, lesson.startTime) == upcoming
    }.sortedBy { it.date + it.startTime }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Мои занятия", "Расписание и методические материалы")
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(upcoming, { upcoming = true }, label = { Text("Предстоящие") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow))
            FilterChip(!upcoming, { upcoming = false }, label = { Text("Прошедшие") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow))
        }
        LazyColumn(contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            if (state.materials.isNotEmpty()) {
                item {
                    Text(
                        "Методические материалы",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
                items(state.materials, key = { "material-${it.materialId}" }) { material ->
                    AppCard(onClick = { openUri(material.pdfUrl) }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PictureAsPdf, null, tint = KiberzapisRed)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(material.title, style = MaterialTheme.typography.titleMedium)
                                Text("Открыть PDF", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.OpenInNew, null)
                        }
                    }
                }
                item {
                    Text(
                        if (upcoming) "Предстоящие занятия" else "Прошедшие занятия",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
            if (lessons.isEmpty()) item { EmptyState("Занятий нет", "В этой категории пока пусто") }
            items(lessons, key = { it.lessonId }) { lesson ->
                TeacherLessonCard(lesson, state, onLesson, onMaterials = { openUri(lesson.materialsUrl) })
            }
        }
    }
}

@Composable
private fun TeacherLessonCard(lesson: LessonEntity, state: AppUiState, onLesson: (Long) -> Unit, onMaterials: () -> Unit) {
    val students = state.bookings.count { it.lessonId == lesson.lessonId && it.status == BookingStatus.ACTIVE }
    AppCard(Modifier.padding(horizontal = 20.dp, vertical = 7.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfoPill(lesson.date.dayLabel(), Icons.Default.CalendarMonth, KiberzapisBlack, KiberzapisYellow)
                Spacer(Modifier.width(8.dp))
                InfoPill("${lesson.startTime}–${lesson.endTime}", Icons.Default.Schedule)
                Spacer(Modifier.weight(1f))
                if (lesson.isCancelled) InfoPill("Отменено", color = KiberzapisRed)
            }
            Spacer(Modifier.height(14.dp))
            Text(lesson.topic, style = MaterialTheme.typography.titleLarge)
            Text("${lesson.groupName} · кабинет ${lesson.room}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Text("Записано: $students из ${lesson.capacity}", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { (students.toFloat() / lesson.capacity.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = KiberzapisOrange, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (lesson.materialsUrl.isNotBlank()) {
                    TextButton(onClick = onMaterials) {
                        Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Методичка")
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { onLesson(lesson.lessonId) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KiberzapisYellow, contentColor = KiberzapisBlack)
                ) { Text("Журнал") }
            }
        }
    }
}

@Composable
fun TeacherStudentsScreen(state: AppUiState) {
    val user = state.currentUser ?: return
    // Сервер уже возвращает преподавателю только детей его групп и занятий.
    val children = state.children
    var query by remember { mutableStateOf("") }
    val visibleChildren = children.filter { child ->
        query.isBlank() || listOf(child.name, child.groupName, child.parentName).any { it.contains(query.trim(), true) }
    }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("Мои ученики", "${children.size} детей в ваших группах") }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Имя, группа или родитель",
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        if (visibleChildren.isEmpty()) item {
            EmptyState(
                if (children.isEmpty()) "Учеников пока нет" else "Ученики не найдены",
                if (children.isEmpty()) "Дети появятся после записи на ваши занятия" else "Измените поисковый запрос",
                Icons.Default.Groups,
            )
        }
        items(visibleChildren, key = { it.childId }) { child ->
            val parent = state.users.firstOrNull { it.userId == child.parentId }
            val childGrades = state.grades.filter { it.childId == child.childId && it.attended && it.score in 1..5 }
            val average = childGrades.map { it.score }.average().takeIf { !it.isNaN() } ?: 0.0
            AppCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(child.name, color = KiberzapisPurple)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(child.name, style = MaterialTheme.typography.titleMedium)
                        Text("${ageLabel(child.currentAge())} · ${child.groupName.ifBlank { "Группа не назначена" }}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Родитель: ${child.parentName.ifBlank { parent?.name ?: "—" }}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (childGrades.isNotEmpty()) InfoPill("★ %.1f".format(average), color = KiberzapisOrange)
                }
            }
        }
    }
}
