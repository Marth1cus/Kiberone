package com.kiberzapis.app.presentation.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.data.local.ReviewEntity
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun TeacherReviewsScreen(state: AppUiState, onReply: (ReviewEntity, String) -> Unit) {
    val user = state.currentUser ?: return
    val reviews = state.reviews.filter { it.teacherId == user.userId }
    var replyTarget by remember { mutableStateOf<ReviewEntity?>(null) }
    val average = reviews.map { it.rating }.average().takeIf { !it.isNaN() } ?: 0.0

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("Отзывы", if (reviews.isEmpty()) "От родителей учеников" else "Средняя оценка %.1f · ${reviews.size} отзыва".format(average)) }
        if (reviews.isEmpty()) item { EmptyState("Отзывов пока нет", "Здесь появятся впечатления родителей о занятиях", Icons.Default.RateReview) }
        items(reviews, key = { it.reviewId }) { review ->
            AppCard(Modifier.padding(horizontal = 20.dp, vertical = 7.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Avatar(review.parentName, color = KiberzapisOrange)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(review.parentName, style = MaterialTheme.typography.titleMedium)
                            Text(review.date.toFullDate(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RatingStars(review.rating)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(review.text, style = MaterialTheme.typography.bodyLarge)
                    if (review.teacherReply.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Ваш ответ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(review.teacherReply, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    TextButton(onClick = { replyTarget = review }, modifier = Modifier.align(androidx.compose.ui.Alignment.End)) {
                        Icon(Icons.Default.Reply, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (review.teacherReply.isBlank()) "Ответить" else "Изменить ответ")
                    }
                }
            }
        }
    }

    replyTarget?.let { review ->
        var reply by remember { mutableStateOf(review.teacherReply) }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("Ответ родителю") },
            text = {
                OutlinedTextField(
                    value = reply,
                    onValueChange = { if (it.length <= 500) reply = it },
                    label = { Text("Ответ для ${review.parentName}") },
                    supportingText = { Text("${reply.length}/500") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onReply(review, reply); replyTarget = null },
                    enabled = reply.trim().length >= 3
                ) { Text("Отправить") }
            },
            dismissButton = { TextButton(onClick = { replyTarget = null }) { Text("Отмена") } }
        )
    }
}
