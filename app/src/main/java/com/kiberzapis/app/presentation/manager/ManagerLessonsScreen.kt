package com.kiberzapis.app.presentation.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.*
import com.kiberzapis.app.domain.BookingPolicy
import com.kiberzapis.app.domain.ChildProfilePolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*
import java.time.LocalDate

@Composable
fun ManagerLessonsScreen(
    state: AppUiState,
    onSave: (LessonEntity) -> Unit,
    onDelete: (LessonEntity) -> Unit,
    onCancel: (LessonEntity, Boolean) -> Unit,
    onBook: (Long, Long) -> Unit
) {
    var editor by remember { mutableStateOf<LessonEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<LessonEntity?>(null) }
    var cancelTarget by remember { mutableStateOf<LessonEntity?>(null) }
    var bookingLesson by remember { mutableStateOf<LessonEntity?>(null) }
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("UPCOMING") }
    val visibleLessons = state.lessons.filter { lesson ->
        val matchesStatus = when (statusFilter) {
            "UPCOMING" -> BookingPolicy.isUpcoming(lesson.date, lesson.startTime) && !lesson.isCancelled
            "CANCELLED" -> lesson.isCancelled
            else -> true
        }
        matchesStatus && (query.isBlank() || listOf(lesson.topic, lesson.groupName, lesson.teacherName)
            .any { it.contains(query.trim(), true) })
    }.sortedByDescending { it.date + it.startTime }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) {
            item { ScreenHeader("Управление занятиями", "Создание, редактирование и отмена") }
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Тема, группа или преподаватель",
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(listOf("UPCOMING" to "Предстоящие", "ALL" to "Все", "CANCELLED" to "Отменённые")) { (value, title) ->
                        FilterChip(
                            selected = statusFilter == value,
                            onClick = { statusFilter = value },
                            label = { Text(title) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (visibleLessons.isEmpty()) {
                item {
                    EmptyState(
                        if (state.lessons.isEmpty()) "Занятий пока нет" else "Занятия не найдены",
                        if (state.lessons.isEmpty()) "Сначала создайте тему и группу, затем добавьте занятие" else "Измените запрос или фильтр",
                        Icons.Default.CalendarToday,
                    )
                }
            }
            items(visibleLessons, key = { it.lessonId }) { lesson ->
                val booked = state.bookings.count { it.lessonId == lesson.lessonId && it.status == BookingStatus.ACTIVE }
                AppCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lesson.topic, style = MaterialTheme.typography.titleMedium)
                                Text("${lesson.date.toFullDate()} · ${lesson.startTime}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (lesson.isCancelled) InfoPill("Отменено", color = KiberzapisRed) else InfoPill("$booked/${lesson.capacity}", Icons.Default.Groups, KiberzapisBlack, KiberzapisYellow)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${lesson.teacherName} · ${lesson.groupName} · каб. ${lesson.room}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { bookingLesson = lesson },
                            enabled = !lesson.isCancelled,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Записать ребёнка")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onCancel(lesson, !lesson.isCancelled) }, enabled = !lesson.isCancelled) {
                                Icon(Icons.Default.EventBusy, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Отменить", color = KiberzapisRed)
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { editor = lesson; showEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                            IconButton(onClick = { deleteTarget = lesson }) { Icon(Icons.Default.DeleteOutline, "Удалить", tint = KiberzapisRed) }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { editor = null; showEditor = true },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            containerColor = KiberzapisYellow,
            contentColor = KiberzapisBlack,
            shape = CircleShape
        ) { Icon(Icons.Default.Add, "Добавить занятие") }
    }

    if (showEditor) {
        LessonEditDialog(
            lesson = editor,
            teachers = state.users.filter { it.role == Role.TEACHER },
            groups = state.groups,
            topics = state.topics,
            onDismiss = { showEditor = false }
        ) {
            onSave(it)
            showEditor = false
        }
    }
    bookingLesson?.let { lesson ->
        ManagerBookingDialog(
            lesson = lesson,
            children = state.children,
            bookings = state.bookings,
            onDismiss = { bookingLesson = null },
            onBook = { childId ->
                onBook(lesson.lessonId, childId)
                bookingLesson = null
            }
        )
    }
    deleteTarget?.let { lesson ->
        ConfirmDialog("Удалить занятие?", "Все связанные записи также будут удалены.", onConfirm = { onDelete(lesson) }, onDismiss = { deleteTarget = null })
    }
}

@Composable
private fun LessonEditDialog(
    lesson: LessonEntity?,
    teachers: List<UserEntity>,
    groups: List<GroupEntity>,
    topics: List<TopicEntity>,
    onDismiss: () -> Unit,
    onSave: (LessonEntity) -> Unit
) {
    var topic by remember { mutableStateOf(topics.firstOrNull { it.topicId == lesson?.topicId } ?: topics.firstOrNull()) }
    var date by remember {
        mutableStateOf(lesson?.date?.let(ChildProfilePolicy::toDisplayDate) ?: ChildProfilePolicy.toDisplayDate(LocalDate.now().plusDays(1).toString()))
    }
    var startTime by remember { mutableStateOf(lesson?.startTime ?: "17:00") }
    var endTime by remember { mutableStateOf(lesson?.endTime ?: "18:30") }
    var teacher by remember { mutableStateOf(teachers.firstOrNull { it.userId == lesson?.teacherId } ?: teachers.firstOrNull()) }
    var group by remember { mutableStateOf(groups.firstOrNull { it.groupId == lesson?.groupId } ?: groups.firstOrNull()) }
    var capacity by remember { mutableStateOf(lesson?.capacity?.toString() ?: "8") }
    val validDate = ChildProfilePolicy.parseBirthDate(date) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (lesson == null) "Новое занятие" else "Редактировать занятие") },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                EntityDropdown("Тема", topic, topics, { "${it.title} · ${it.module}" }) { topic = it }
                topic?.let {
                    Text(it.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DatePickerField(date, { date = it }, "Дата занятия")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ManagerTextField(startTime, { startTime = it }, "Начало (ЧЧ:ММ)", Modifier.weight(1f))
                    ManagerTextField(endTime, { endTime = it }, "Конец (ЧЧ:ММ)", Modifier.weight(1f))
                }
                EntityDropdown("Группа", group, groups, { "${it.name} · ${it.ageRange}" }) { selected ->
                    group = selected
                    teacher = teachers.firstOrNull { it.userId == selected.teacherId }
                }
                Text(
                    "Преподаватель: ${teacher?.name ?: "не назначен"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Кабинет $KIBERZAPIS_ROOM", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ManagerTextField(capacity, { capacity = it.filter(Char::isDigit) }, "Вместимость", keyboardType = KeyboardType.Number)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedTeacher = teacher
                    val selectedGroup = group
                    val selectedTopic = topic
                    val isoDate = ChildProfilePolicy.toIsoDate(date)
                    if (selectedTeacher != null && selectedGroup != null && selectedTopic != null && isoDate != null) {
                        onSave(
                            LessonEntity(
                                lessonId = lesson?.lessonId ?: 0,
                                title = selectedGroup.name,
                                topic = selectedTopic.title,
                                module = selectedTopic.module,
                                description = selectedTopic.description,
                                skills = "",
                                direction = selectedGroup.name,
                                ageRange = selectedGroup.ageRange,
                                date = isoDate,
                                startTime = startTime.trim(),
                                endTime = endTime.trim(),
                                room = KIBERZAPIS_ROOM,
                                teacherId = selectedTeacher.userId,
                                teacherName = selectedTeacher.name,
                                groupName = selectedGroup.name,
                                capacity = capacity.toIntOrNull() ?: 0,
                                materialsUrl = lesson?.materialsUrl.orEmpty(),
                                isCancelled = lesson?.isCancelled ?: false,
                                groupId = selectedGroup.groupId,
                                topicId = selectedTopic.topicId,
                                activeBookings = lesson?.activeBookings ?: 0
                            )
                        )
                    }
                },
                enabled = validDate && topic != null && teacher != null && group != null &&
                    runCatching { java.time.LocalTime.parse(startTime) }.isSuccess &&
                    runCatching { java.time.LocalTime.parse(endTime) }.isSuccess &&
                    (capacity.toIntOrNull() ?: 0) > 0
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}


@Composable
private fun ManagerBookingDialog(
    lesson: LessonEntity,
    children: List<ChildEntity>,
    bookings: List<BookingEntity>,
    onDismiss: () -> Unit,
    onBook: (Long) -> Unit
) {
    var child by remember(lesson.lessonId) { mutableStateOf(children.firstOrNull()) }
    val existing = child?.let { selected ->
        bookings.firstOrNull {
            it.lessonId == lesson.lessonId && it.childId == selected.childId && it.status != BookingStatus.CANCELLED
        }
    }
    val active = bookings.count { it.lessonId == lesson.lessonId && it.status == BookingStatus.ACTIVE }
    val free = BookingPolicy.freeSeats(lesson.capacity, active)
    val upcoming = runCatching { BookingPolicy.isUpcoming(lesson.date, lesson.startTime) }.getOrDefault(false)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Запись на занятие") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(lesson.topic, style = MaterialTheme.typography.titleMedium)
                Text("${lesson.date.toFullDate()} · ${lesson.startTime}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                if (children.isEmpty()) {
                    Text("Сначала добавьте профиль ребёнка в разделе «Люди».", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    EntityDropdown("Ребёнок", child, children, { "${it.name} · ${it.groupName}" }) { child = it }
                    Text(
                        when {
                            !upcoming -> "Запись на прошедшее занятие недоступна"
                            existing != null -> "Ребёнок уже записан или находится в листе ожидания"
                            free == 0 -> "Свободных мест нет. Ребёнок будет добавлен в лист ожидания."
                            else -> pluralSeats(free)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (existing != null || !upcoming) KiberzapisRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { child?.let { onBook(it.childId) } },
                enabled = child != null && existing == null && upcoming && !lesson.isCancelled
            ) { Text(if (free == 0) "В лист ожидания" else "Записать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}
