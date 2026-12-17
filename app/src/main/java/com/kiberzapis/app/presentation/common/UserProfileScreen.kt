package com.kiberzapis.app.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.BuildConfig
import com.kiberzapis.app.R
import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.data.local.NotificationSettingsEntity
import com.kiberzapis.app.data.local.Role
import com.kiberzapis.app.data.local.UserEntity
import com.kiberzapis.app.domain.ChildProfilePolicy
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.theme.*

@Composable
fun UserProfileScreen(
    state: AppUiState,
    onSaveUser: (UserEntity, String, String) -> Unit,
    onSaveChild: (ChildEntity) -> Unit,
    onSaveSettings: (NotificationSettingsEntity) -> Unit,
    onThemeChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    val user = state.currentUser ?: return
    val uriHandler = LocalUriHandler.current
    var showRemovalInfo by remember(user.userId) { mutableStateOf(false) }
    var emailUnavailable by remember(user.userId) { mutableStateOf(false) }
    var name by remember(user.userId) { mutableStateOf(user.name) }
    var phone by remember(user.userId) { mutableStateOf(user.phone) }
    var wishes by remember(user.userId) { mutableStateOf(user.wishes) }
    var bio by remember(user.userId) { mutableStateOf(user.bio) }
    var experience by remember(user.userId) { mutableStateOf(user.experience) }
    var currentPassword by remember(user.userId) { mutableStateOf("") }
    var newPassword by remember(user.userId) { mutableStateOf("") }
    var childEditor by remember { mutableStateOf<ChildEntity?>(null) }
    var showChildEditor by remember { mutableStateOf(false) }
    var settings by remember(user.userId, state.notificationSettings) {
        mutableStateOf(
            state.notificationSettings ?: NotificationSettingsEntity(userId = user.userId)
        )
    }
    val children = state.children.filter { it.parentId == user.userId }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            ScreenHeader("Профиль", user.role.title) {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Обновить данные")
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(user.name, Modifier.size(84.dp), if (user.role == Role.TEACHER) KiberzapisPurple else KiberzapisOrange)
                Spacer(Modifier.height(10.dp))
                if (user.email.isNotBlank()) {
                    Text(user.email, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                InfoPill(user.role.title, Icons.Default.VerifiedUser, KiberzapisBlack, KiberzapisYellow)
                if (user.mustChangePassword) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Менеджер сбросил ваш пароль. Установите новый пароль в форме ниже.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KiberzapisRed
                    )
                }
                Spacer(Modifier.height(18.dp))
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        ProfileField("ФИО", name) { name = it }
                        ProfileField("Телефон", phone, KeyboardType.Phone) { phone = it }
                        if (user.role == Role.PARENT) {
                            ProfileField("Особые пожелания", wishes, singleLine = false) { wishes = it }
                        } else {
                            ProfileField("О себе", bio, singleLine = false) { bio = it }
                            if (user.role == Role.TEACHER) {
                                ProfileField("Опыт", experience) { experience = it }
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        ProfileField(
                            "Текущий пароль (для смены)",
                            currentPassword,
                            KeyboardType.Password,
                            isPassword = true
                        ) { currentPassword = it }
                        ProfileField(
                            "Новый пароль (минимум 8 символов)",
                            newPassword,
                            KeyboardType.Password,
                            isPassword = true
                        ) { newPassword = it }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            "Сохранить изменения",
                            {
                                onSaveUser(
                                    user.copy(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        wishes = wishes.trim(),
                                        bio = bio.trim(),
                                        experience = experience.trim()
                                    ),
                                    currentPassword,
                                    newPassword
                                )
                                currentPassword = ""
                                newPassword = ""
                            },
                            Modifier.fillMaxWidth(),
                            enabled = name.trim().length >= 2 &&
                                (newPassword.isBlank() || (newPassword.length >= 8 && currentPassword.isNotBlank()))
                        )
                    }
                }
                if (user.role == Role.PARENT) {
                    SectionTitle("Мои дети", "Добавить") { childEditor = null; showChildEditor = true }
                }
            }
        }
        if (user.role == Role.PARENT) {
            if (children.isEmpty()) {
                item {
                    EmptyState(
                        "Дети пока не добавлены",
                        "Добавьте ФИО и дату рождения. Группу назначит менеджер школы",
                        Icons.Default.ChildCare,
                        Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
            items(children, key = { it.childId }) { child ->
                AppCard(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(child.name, color = KiberzapisPurple)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(child.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ageLabel(child.currentAge())} · ${child.groupName.ifBlank { "Группа не назначена" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Дата рождения: ${child.birthDate}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { childEditor = child; showChildEditor = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Изменить ребёнка")
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionTitle("Оформление")
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("Тема приложения", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("SYSTEM" to "Авто", "LIGHT" to "Светлая", "DARK" to "Тёмная").forEach { (mode, title) ->
                                FilterChip(
                                    selected = state.themeMode == mode,
                                    onClick = { onThemeChange(mode) },
                                    label = { Text(title) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KiberzapisYellow,
                                        selectedLabelColor = KiberzapisBlack,
                                    ),
                                )
                            }
                        }
                    }
                }
                SectionTitle("Уведомления")
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        NotificationSwitch(
                            "Занятия",
                            "Напоминания и изменения расписания",
                            settings.lessonsEnabled
                        ) { settings = settings.copy(lessonsEnabled = it) }
                        NotificationSwitch("Кибероны", "Начисления и списания", settings.cyberonsEnabled) {
                            settings = settings.copy(cyberonsEnabled = it)
                        }
                        NotificationSwitch("Отзывы", "Ответы преподавателей", settings.reviewsEnabled) {
                            settings = settings.copy(reviewsEnabled = it)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onSaveSettings(settings) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = state.notificationSettings != null
                        ) { Text("Сохранить настройки") }
                    }
                }
                SectionTitle(stringResource(R.string.legal_information))
                AppCard {
                    Column(Modifier.padding(8.dp)) {
                        LegalLinks()
                        TextButton(
                            onClick = { showRemovalInfo = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.legal_account_removal)) }
                    }
                }
                SectionTitle("О приложении")
                AppCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.School, null, tint = KiberzapisGold)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("КиберЗапись", style = MaterialTheme.typography.labelLarge)
                                Text("Данные синхронизируются с сервером школы", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Версия ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KiberzapisRed)
                ) {
                    Icon(Icons.Default.Logout, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Выйти из аккаунта")
                }
            }
        }
    }

    if (showRemovalInfo) {
        AlertDialog(
            onDismissRequest = { showRemovalInfo = false },
            title = { Text(stringResource(R.string.legal_account_removal)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.legal_account_removal_instructions))
                    if (emailUnavailable) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.legal_email_unavailable),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        uriHandler.openUri("mailto:endun777@yandex.ru")
                        showRemovalInfo = false
                    } catch (_: IllegalArgumentException) {
                        emailUnavailable = true
                    }
                }) { Text(stringResource(R.string.legal_open_email)) }
            },
            dismissButton = {
                TextButton(onClick = { showRemovalInfo = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showChildEditor) {
        ParentChildDialog(
            child = childEditor,
            parent = user,
            onDismiss = { showChildEditor = false },
            onSave = {
                onSaveChild(it)
                showChildEditor = false
            }
        )
    }
}

@Composable
private fun ParentChildDialog(
    child: ChildEntity?,
    parent: UserEntity,
    onDismiss: () -> Unit,
    onSave: (ChildEntity) -> Unit
) {
    var name by remember { mutableStateOf(child?.name.orEmpty()) }
    var birthDate by remember { mutableStateOf(child?.birthDate.orEmpty()) }
    val age = ChildProfilePolicy.calculateAge(birthDate)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (child == null) "Добавить ребёнка" else "Изменить данные ребёнка") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ФИО ребёнка") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(birthDate, { birthDate = it }, "Дата рождения")
                Text(
                    age?.let { "Возраст: ${ageLabel(it)}" } ?: "Выберите дату рождения в календаре",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (birthDate.isNotBlank() && age == null) KiberzapisRed else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Группу ребёнку назначает менеджер с учётом возраста.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val calculatedAge = age
                    if (calculatedAge != null) {
                        onSave(
                            ChildEntity(
                                childId = child?.childId ?: 0,
                                parentId = parent.userId,
                                name = name.trim(),
                                birthDate = birthDate,
                                age = calculatedAge,
                                groupName = child?.groupName.orEmpty(),
                                direction = "",
                                notes = child?.notes.orEmpty(),
                                parentName = parent.name,
                                groupId = child?.groupId
                            )
                        )
                    }
                },
                enabled = name.trim().length >= 2 && age != null && age in 5..17
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun NotificationSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    isPassword: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        shape = RoundedCornerShape(12.dp)
    )
}
