package com.kiberzapis.app.presentation.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun ManagerCoursesScreen(
    state: AppUiState,
    onSaveTopic: (TopicEntity) -> Unit,
    onDeleteTopic: (TopicEntity) -> Unit,
    onSaveGroup: (GroupEntity) -> Unit,
    onDeleteGroup: (GroupEntity) -> Unit,
    onSaveMaterial: (MaterialEntity) -> Unit,
    onDeleteMaterial: (MaterialEntity) -> Unit
) {
    var section by remember { mutableIntStateOf(0) }
    var topicEditor by remember { mutableStateOf<TopicEntity?>(null) }
    var groupEditor by remember { mutableStateOf<GroupEntity?>(null) }
    var materialEditor by remember { mutableStateOf<MaterialEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Any?>(null) }
    var query by remember { mutableStateOf("") }
    var ageFilter by remember { mutableStateOf<String?>(null) }
    val openUri = rememberSafeUriOpener()
    val visibleTopics = state.topics.filter {
        query.isBlank() || listOf(it.title, it.module, it.description).any { field -> field.contains(query.trim(), true) }
    }
    val visibleGroups = state.groups.filter {
        (ageFilter == null || it.ageCategory == ageFilter) &&
            (query.isBlank() || listOf(it.name, it.teacherName, it.ageRange).any { field -> field.contains(query.trim(), true) })
    }
    val visibleMaterials = state.materials.filter {
        query.isBlank() || it.title.contains(query.trim(), true) || it.pdfUrl.contains(query.trim(), true)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) {
            item { ScreenHeader("Учебный каталог", "Темы, группы и PDF-методички") }
            item {
                Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Темы", "Группы", "Методички").forEachIndexed { index, title ->
                        FilterChip(
                            selected = section == index,
                            onClick = { section = index },
                            label = { Text(title) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = when (section) {
                        0 -> "Название, модуль или описание"
                        1 -> "Группа или преподаватель"
                        else -> "Название или ссылка на PDF"
                    },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(10.dp))
            }
            if (section == 1) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = ageFilter == null,
                                onClick = { ageFilter = null },
                                label = { Text("Все возрасты") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                            )
                        }
                        items(ageCategories) { category ->
                            FilterChip(
                                selected = ageFilter == category.code,
                                onClick = { ageFilter = category.code },
                                label = { Text(category.title) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            when (section) {
                0 -> {
                    if (visibleTopics.isEmpty()) item {
                        EmptyState(
                            if (state.topics.isEmpty()) "Тем пока нет" else "Темы не найдены",
                            if (state.topics.isEmpty()) "Добавьте первую тему занятия" else "Измените поисковый запрос",
                            Icons.Default.MenuBook,
                        )
                    }
                    items(visibleTopics, key = { it.topicId }) { topic ->
                        AppCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(44.dp).background(KiberzapisYellow, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.MenuBook, null)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(topic.title, style = MaterialTheme.typography.titleMedium)
                                        Text(topic.module, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { topicEditor = topic; showEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                                    IconButton(onClick = { deleteTarget = topic }) { Icon(Icons.Default.DeleteOutline, "Удалить", tint = KiberzapisRed) }
                                }
                                if (topic.description.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(topic.description, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (visibleGroups.isEmpty()) item {
                        EmptyState(
                            if (state.groups.isEmpty()) "Групп пока нет" else "Группы не найдены",
                            if (state.groups.isEmpty()) "Создайте группу и назначьте преподавателя" else "Измените запрос или возрастной фильтр",
                            Icons.Default.Groups,
                        )
                    }
                    items(visibleGroups, key = { it.groupId }) { group ->
                        val students = state.children.count { it.groupId == group.groupId }
                        AppCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(group.name, color = KiberzapisPurple)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(group.name, style = MaterialTheme.typography.titleMedium)
                                        Text(group.ageRange, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { groupEditor = group; showEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                                    IconButton(onClick = { deleteTarget = group }) { Icon(Icons.Default.DeleteOutline, "Удалить", tint = KiberzapisRed) }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Преподаватель: ${group.teacherName}", style = MaterialTheme.typography.bodyMedium)
                                Text("Кабинет ${group.room} · $students детей", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> {
                    if (visibleMaterials.isEmpty()) item {
                        EmptyState(
                            if (state.materials.isEmpty()) "Методичек пока нет" else "Методички не найдены",
                            if (state.materials.isEmpty()) "Добавьте название и публичную HTTPS-ссылку на PDF" else "Измените поисковый запрос",
                            Icons.Default.PictureAsPdf,
                        )
                    }
                    items(visibleMaterials, key = { it.materialId }) { material ->
                        AppCard(
                            onClick = { openUri(material.pdfUrl) },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PictureAsPdf, null, tint = KiberzapisRed)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(material.title, style = MaterialTheme.typography.titleMedium)
                                    Text(material.pdfUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                IconButton(onClick = { materialEditor = material; showEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                                IconButton(onClick = { deleteTarget = material }) { Icon(Icons.Default.DeleteOutline, "Удалить", tint = KiberzapisRed) }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = {
                when (section) {
                    0 -> topicEditor = null
                    1 -> groupEditor = null
                    else -> materialEditor = null
                }
                showEditor = true
            },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            containerColor = KiberzapisYellow,
            contentColor = KiberzapisBlack,
            shape = CircleShape
        ) { Icon(Icons.Default.Add, "Добавить") }
    }

    if (showEditor && section == 0) {
        TopicEditDialog(topicEditor, { showEditor = false }) { onSaveTopic(it); showEditor = false }
    }
    if (showEditor && section == 1) {
        GroupEditDialog(groupEditor, state.users.filter { it.role == Role.TEACHER }, { showEditor = false }) {
            onSaveGroup(it)
            showEditor = false
        }
    }
    if (showEditor && section == 2) {
        MaterialEditDialog(materialEditor, { showEditor = false }) { onSaveMaterial(it); showEditor = false }
    }
    when (val target = deleteTarget) {
        is TopicEntity -> ConfirmDialog(
            "Удалить тему?", target.title,
            onConfirm = { onDeleteTopic(target) },
            onDismiss = { deleteTarget = null }
        )
        is GroupEntity -> ConfirmDialog(
            "Удалить группу?", target.name,
            onConfirm = { onDeleteGroup(target) },
            onDismiss = { deleteTarget = null }
        )
        is MaterialEntity -> ConfirmDialog(
            "Удалить методичку?", target.title,
            onConfirm = { onDeleteMaterial(target) },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun TopicEditDialog(topic: TopicEntity?, onDismiss: () -> Unit, onSave: (TopicEntity) -> Unit) {
    var title by remember { mutableStateOf(topic?.title.orEmpty()) }
    var module by remember { mutableStateOf(topic?.module.orEmpty()) }
    var description by remember { mutableStateOf(topic?.description.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (topic == null) "Новая тема" else "Редактировать тему") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ManagerTextField(title, { title = it }, "Название темы")
                ManagerTextField(module, { module = it }, "Модуль")
                ManagerTextField(description, { description = it }, "Описание", singleLine = false)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(TopicEntity(topic?.topicId ?: 0, title.trim(), module.trim(), description.trim(), "", "")) },
                enabled = title.isNotBlank() && module.isNotBlank()
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

private data class AgeCategoryOption(val code: String, val title: String)

private val ageCategories = listOf(
    AgeCategoryOption("JUNIOR", "6–9 лет"),
    AgeCategoryOption("MIDDLE", "10–12 лет"),
    AgeCategoryOption("SENIOR", "13–14 лет")
)

@Composable
private fun GroupEditDialog(group: GroupEntity?, teachers: List<UserEntity>, onDismiss: () -> Unit, onSave: (GroupEntity) -> Unit) {
    var name by remember { mutableStateOf(group?.name.orEmpty()) }
    var category by remember { mutableStateOf(ageCategories.firstOrNull { it.code == group?.ageCategory } ?: ageCategories[1]) }
    var teacher by remember { mutableStateOf(teachers.firstOrNull { it.userId == group?.teacherId } ?: teachers.firstOrNull()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (group == null) "Новая группа" else "Редактировать группу") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ManagerTextField(name, { name = it }, "Название группы")
                EntityDropdown("Возраст", category, ageCategories, { it.title }) { category = it }
                EntityDropdown("Преподаватель", teacher, teachers, { it.name }) { teacher = it }
                Text("Кабинет $KIBERZAPIS_ROOM", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    teacher?.let {
                        onSave(
                            GroupEntity(
                                groupId = group?.groupId ?: 0,
                                name = name.trim(),
                                direction = "",
                                ageRange = category.title,
                                teacherId = it.userId,
                                room = KIBERZAPIS_ROOM,
                                teacherName = it.name,
                                ageCategory = category.code
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && teacher != null
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun MaterialEditDialog(material: MaterialEntity?, onDismiss: () -> Unit, onSave: (MaterialEntity) -> Unit) {
    var title by remember { mutableStateOf(material?.title.orEmpty()) }
    var url by remember { mutableStateOf(material?.pdfUrl.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (material == null) "Новая методичка" else "Редактировать методичку") },
        text = {
            Column {
                ManagerTextField(title, { title = it }, "Название")
                ManagerTextField(url, { url = it }, "HTTPS-ссылка на PDF", singleLine = false, keyboardType = KeyboardType.Uri)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(MaterialEntity(material?.materialId ?: 0, title.trim(), url.trim())) },
                enabled = title.isNotBlank() && url.startsWith("https://")
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}
