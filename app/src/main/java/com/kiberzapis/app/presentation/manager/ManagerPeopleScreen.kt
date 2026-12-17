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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.*
import com.kiberzapis.app.domain.ChildProfilePolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun ManagerPeopleScreen(
    state: AppUiState,
    onSaveUser: (UserEntity, String) -> Unit,
    onDeleteUser: (UserEntity) -> Unit,
    onSaveChild: (ChildEntity) -> Unit,
    onDeleteChild: (ChildEntity) -> Unit
) {
    var childrenTab by remember { mutableStateOf(false) }
    var showUserEditor by remember { mutableStateOf(false) }
    var userEditor by remember { mutableStateOf<UserEntity?>(null) }
    var showChildEditor by remember { mutableStateOf(false) }
    var childEditor by remember { mutableStateOf<ChildEntity?>(null) }
    var deleteUser by remember { mutableStateOf<UserEntity?>(null) }
    var deleteChild by remember { mutableStateOf<ChildEntity?>(null) }
    var query by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf<Role?>(null) }
    var blockedOnly by remember { mutableStateOf(false) }
    val currentUser = state.currentUser
    val visibleUsers = state.users.filter { user ->
        (roleFilter == null || user.role == roleFilter) && (!blockedOnly || !user.active) &&
            (query.isBlank() || listOf(user.name, user.email, user.phone).any { it.contains(query.trim(), true) })
    }
    val visibleChildren = state.children.filter { child ->
        query.isBlank() || listOf(child.name, child.parentName, child.groupName).any { it.contains(query.trim(), true) }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) {
            item { ScreenHeader(if (childrenTab) "Дети" else "Пользователи", "Управление аккаунтами и профилями") }
            item {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!childrenTab, { childrenTab = false }, label = { Text("Пользователи (${state.users.size})") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow))
                    FilterChip(childrenTab, { childrenTab = true }, label = { Text("Дети (${state.children.size})") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow))
                }
                Spacer(Modifier.height(10.dp))
            }
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = if (childrenTab) "Имя ребёнка, родителя или группа" else "Имя, email или телефон",
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(10.dp))
            }
            if (!childrenTab) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = roleFilter == null && !blockedOnly,
                                onClick = { roleFilter = null; blockedOnly = false },
                                label = { Text("Все") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                            )
                        }
                        items(Role.entries) { role ->
                            FilterChip(
                                selected = roleFilter == role && !blockedOnly,
                                onClick = { roleFilter = role; blockedOnly = false },
                                label = { Text(role.title) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                            )
                        }
                        item {
                            FilterChip(
                                selected = blockedOnly,
                                onClick = { blockedOnly = !blockedOnly },
                                label = { Text("Отключённые") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (visibleUsers.isEmpty()) {
                    item { EmptyState("Пользователи не найдены", "Измените запрос или фильтр", Icons.Default.PersonSearch) }
                }
                items(visibleUsers, key = { it.userId }) { user ->
                    AppCard(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(user.name, color = if (user.role == Role.TEACHER) KiberzapisPurple else KiberzapisOrange)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(user.name, style = MaterialTheme.typography.titleMedium)
                                    if (!user.active) { Spacer(Modifier.width(6.dp)); InfoPill("Отключён", color = KiberzapisRed) }
                                }
                                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(user.role.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { userEditor = user; showUserEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                            if (user.userId != currentUser?.userId) {
                                IconButton(onClick = { deleteUser = user }) { Icon(Icons.Default.DeleteOutline, "Удалить", tint = KiberzapisRed) }
                            }
                        }
                    }
                }
            } else {
                if (visibleChildren.isEmpty()) {
                    item {
                        EmptyState(
                            if (state.children.isEmpty()) "Детей пока нет" else "Дети не найдены",
                            if (state.children.isEmpty()) "Добавьте первый профиль кнопкой ниже" else "Измените поисковый запрос",
                            Icons.Default.ChildCare,
                        )
                    }
                }
                items(visibleChildren, key = { it.childId }) { child ->
                    val parent = state.users.firstOrNull { it.userId == child.parentId }
                    AppCard(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(child.name, color = KiberzapisPurple)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(child.name, style = MaterialTheme.typography.titleMedium)
                                Text("${ageLabel(child.currentAge())} · ${child.groupName.ifBlank { "Группа не назначена" }}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Родитель: ${parent?.name ?: "не найден"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { childEditor = child; showChildEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                            IconButton(onClick = { deleteChild = child }) { Icon(Icons.Default.DeleteOutline, "Удалить", tint = KiberzapisRed) }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = {
                if (childrenTab) { childEditor = null; showChildEditor = true } else { userEditor = null; showUserEditor = true }
            },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            containerColor = KiberzapisYellow,
            contentColor = KiberzapisBlack,
            shape = CircleShape
        ) { Icon(Icons.Default.Add, "Добавить") }
    }

    if (showUserEditor) {
        UserEditDialog(userEditor, currentUser?.userId, { showUserEditor = false }) { user, password ->
            onSaveUser(user, password)
            showUserEditor = false
        }
    }
    if (showChildEditor) {
        ManagerChildDialog(
            child = childEditor,
            parents = state.users.filter { it.role == Role.PARENT },
            groups = state.groups,
            onDismiss = { showChildEditor = false }
        ) { onSaveChild(it); showChildEditor = false }
    }
    deleteUser?.let { user ->
        ConfirmDialog("Удалить пользователя?", "Аккаунт ${user.name} и связанные с ним данные будут удалены.", onConfirm = { onDeleteUser(user) }, onDismiss = { deleteUser = null })
    }
    deleteChild?.let { child ->
        ConfirmDialog("Удалить профиль ребёнка?", "Записи, оценки и операции ребёнка также будут удалены.", onConfirm = { onDeleteChild(child) }, onDismiss = { deleteChild = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserEditDialog(user: UserEntity?, currentUserId: Long?, onDismiss: () -> Unit, onSave: (UserEntity, String) -> Unit) {
    var name by remember { mutableStateOf(user?.name.orEmpty()) }
    var email by remember { mutableStateOf(user?.email.orEmpty()) }
    var phone by remember { mutableStateOf(user?.phone.orEmpty()) }
    var role by remember { mutableStateOf(user?.role ?: Role.PARENT) }
    var password by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf(user?.bio.orEmpty()) }
    var experience by remember { mutableStateOf(user?.experience.orEmpty()) }
    var active by remember { mutableStateOf(user?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (user == null) "Новый пользователь" else "Изменить пользователя") },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                ManagerTextField(name, { name = it }, "Имя и фамилия")
                ManagerTextField(email, { email = it }, "Почта", keyboardType = KeyboardType.Email)
                ManagerTextField(phone, { phone = it }, "Телефон", keyboardType = KeyboardType.Phone)
                Spacer(Modifier.height(6.dp))
                Text("Роль", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Role.entries.forEach { item ->
                        FilterChip(
                            selected = role == item,
                            onClick = { role = item },
                            enabled = user?.userId != currentUserId,
                            label = {
                                Text(
                                    item.title,
                                    modifier = Modifier.testTag("userRoleLabel_${item.name}"),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow)
                        )
                    }
                }
                if (user?.userId != currentUserId) {
                    ManagerTextField(
                        password,
                        { password = it },
                        if (user == null) "Пароль (минимум 8 символов)" else "Сбросить пароль (необязательно)",
                        keyboardType = KeyboardType.Password
                    )
                }
                if (role == Role.TEACHER) {
                    ManagerTextField(bio, { bio = it }, "О преподавателе", singleLine = false)
                    ManagerTextField(experience, { experience = it }, "Опыт")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Аккаунт активен", style = MaterialTheme.typography.labelLarge)
                        Text("Отключённый пользователь не сможет войти", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(active, { active = it }, enabled = user?.userId != currentUserId)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(UserEntity(
                        userId = user?.userId ?: 0,
                        name = name.trim(),
                        email = email.trim(),
                        phone = phone.trim(),
                        role = role,
                        bio = bio.trim(),
                        experience = experience.trim(),
                        wishes = user?.wishes.orEmpty(),
                        active = active
                    ), password)
                },
                enabled = name.trim().length >= 2 &&
                    (email.isNotBlank() || phone.isNotBlank()) &&
                    (email.isBlank() || email.contains("@")) &&
                    (user != null || password.length >= 8) &&
                    (password.isBlank() || password.length >= 8)
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun ManagerChildDialog(
    child: ChildEntity?,
    parents: List<UserEntity>,
    groups: List<GroupEntity>,
    onDismiss: () -> Unit,
    onSave: (ChildEntity) -> Unit
) {
    var parent by remember { mutableStateOf(child?.parentId?.let { id -> parents.firstOrNull { it.userId == id } } ?: parents.firstOrNull()) }
    var name by remember { mutableStateOf(child?.name.orEmpty()) }
    var birthDate by remember { mutableStateOf(child?.birthDate.orEmpty()) }
    var group by remember { mutableStateOf(child?.groupName?.let { name -> groups.firstOrNull { it.name == name } } ?: groups.firstOrNull()) }
    var notes by remember { mutableStateOf(child?.notes.orEmpty()) }
    // возраст не вводим вручную, а считаем от даты рождения
    val age = ChildProfilePolicy.calculateAge(birthDate)
    val dateError = birthDate.length == 10 && age == null
    val ageError = age != null && age !in 5..17

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (child == null) "Добавить ребёнка" else "Изменить профиль ребёнка") },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                EntityDropdown("Родитель", parent, parents, { it.name }) { parent = it }
                ManagerTextField(name, { name = it }, "Имя и фамилия")
                DatePickerField(
                    value = birthDate,
                    onChange = { birthDate = it },
                    label = "Дата рождения"
                )
                Text(
                    when {
                        dateError -> "Введите существующую дату не позже сегодняшнего дня"
                        ageError -> "Возраст ребёнка должен быть от 5 до 17 лет"
                        age != null -> "Возраст: ${ageLabel(age)}"
                        else -> "Возраст будет рассчитан автоматически"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (dateError || ageError) KiberzapisRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
                EntityDropdown("Группа", group, groups, { "${it.name} · ${it.ageRange}" }) { group = it }
                ManagerTextField(notes, { notes = it }, "Примечания", singleLine = false)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedParent = parent
                    val selectedGroup = group
                    val calculatedAge = age
                    if (selectedParent != null && selectedGroup != null && calculatedAge != null) {
                        onSave(ChildEntity(
                            childId = child?.childId ?: 0,
                            parentId = selectedParent.userId,
                            name = name.trim(),
                            birthDate = ChildProfilePolicy.formatDateInput(birthDate),
                            age = calculatedAge,
                            groupName = selectedGroup.name,
                            direction = "",
                            notes = notes.trim(),
                            parentName = selectedParent.name,
                            groupId = selectedGroup.groupId
                        ))
                    }
                },
                enabled = parent != null && group != null && name.isNotBlank() && age != null && age in 5..17
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}
