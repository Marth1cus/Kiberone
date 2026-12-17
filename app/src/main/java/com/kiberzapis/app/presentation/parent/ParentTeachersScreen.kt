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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.ReviewEntity
import com.kiberzapis.app.data.local.Role
import com.kiberzapis.app.data.local.UserEntity
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*
import java.time.LocalDate

@Composable
fun ParentTeachersScreen(state: AppUiState, onBack: () -> Unit, onSaveReview: (ReviewEntity) -> Unit) {
    val user = state.currentUser ?: return
    val teachers = state.users.filter { it.role == Role.TEACHER && it.active }
    var expanded by remember { mutableStateOf<Long?>(null) }
    var reviewTarget by remember { mutableStateOf<UserEntity?>(null) }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 26.dp)) {
        item { ScreenHeader("Преподаватели", "О команде и отзывы родителей", onBack) }
        items(teachers, key = { it.userId }) { teacher ->
            val reviews = state.reviews.filter { it.teacherId == teacher.userId }
            val rating = reviews.map { it.rating }.average().takeIf { !it.isNaN() } ?: 0.0
            val courses = state.lessons.filter { it.teacherId == teacher.userId }.map { it.direction }.distinct().joinToString(" · ")
            AppCard(Modifier.padding(horizontal = 20.dp, vertical = 7.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(teacher.name, color = if (teacher.userId % 2L == 0L) KiberzapisPurple else KiberzapisOrange)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(teacher.name, style = MaterialTheme.typography.titleMedium)
                            Text(teacher.experience.ifBlank { "Преподаватель КиберЗапись" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (reviews.isNotEmpty()) {
                            Icon(Icons.Default.Star, null, tint = KiberzapisOrange, modifier = Modifier.size(20.dp))
                            Text("%.1f".format(rating), fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(teacher.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    InfoPill(courses.ifBlank { "Направление уточняется" }, Icons.Default.Code)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { expanded = if (expanded == teacher.userId) null else teacher.userId }) {
                            Text(if (expanded == teacher.userId) "Скрыть отзывы" else "Отзывы (${reviews.size})")
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { reviewTarget = teacher }) {
                            Icon(Icons.Default.RateReview, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Оставить отзыв")
                        }
                    }
                    if (expanded == teacher.userId) {
                        if (reviews.isEmpty()) {
                            Text("Отзывов пока нет — ваш может стать первым.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        reviews.forEach { review ->
                            HorizontalDivider(Modifier.padding(vertical = 10.dp))
                            Text(review.parentName, style = MaterialTheme.typography.labelLarge)
                            RatingStars(review.rating)
                            Text(review.text, style = MaterialTheme.typography.bodyMedium)
                            if (review.teacherReply.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("Ответ преподавателя", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(review.teacherReply, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reviewTarget?.let { teacher ->
        ReviewDialog(teacherName = teacher.name, onDismiss = { reviewTarget = null }) { rating, text ->
            onSaveReview(
                ReviewEntity(
                    teacherId = teacher.userId,
                    parentId = user.userId,
                    parentName = user.name,
                    rating = rating,
                    text = text,
                    date = LocalDate.now().toString()
                )
            )
            reviewTarget = null
        }
    }
}

@Composable
private fun ReviewDialog(teacherName: String, onDismiss: () -> Unit, onSave: (Int, String) -> Unit) {
    var rating by remember { mutableIntStateOf(5) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Отзыв о преподавателе") },
        text = {
            Column {
                Text(teacherName, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                RatingStars(rating) { rating = it }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 500) text = it },
                    label = { Text("Ваш отзыв") },
                    supportingText = { Text("${text.length}/500, минимум 10 символов") },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(rating, text) }, enabled = text.trim().length >= 10) { Text("Опубликовать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
