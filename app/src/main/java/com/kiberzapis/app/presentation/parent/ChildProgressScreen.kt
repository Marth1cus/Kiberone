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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun ChildProgressScreen(state: AppUiState, requestedChildId: Long = 0L) {
    val user = state.currentUser ?: return
    val children = state.children.filter { it.parentId == user.userId }
    var selectedChild by remember(requestedChildId) {
        mutableLongStateOf(children.firstOrNull { it.childId == requestedChildId }?.childId ?: children.firstOrNull()?.childId ?: 0)
    }
    LaunchedEffect(children, requestedChildId) {
        selectedChild = children.firstOrNull { it.childId == requestedChildId }?.childId
            ?: if (children.none { it.childId == selectedChild }) children.firstOrNull()?.childId ?: 0 else selectedChild
    }
    val grades = state.grades.filter { it.childId == selectedChild }.sortedBy { it.date }
    val ratedGrades = grades.filter { it.attended && it.score in 1..5 }
    val attendance = if (grades.isEmpty()) 0 else (grades.count { it.attended } * 100 / grades.size)
    val average = ratedGrades.map { it.score }.average().takeIf { !it.isNaN() } ?: 0.0

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 26.dp)) {
        item { ScreenHeader("Успеваемость", "Оценки, посещаемость и комментарии") }
        if (children.isNotEmpty()) item { ChildSelector(children, selectedChild) { selectedChild = it } }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                if (children.isEmpty()) {
                    EmptyState("Дети пока не добавлены", "Добавьте ребёнка в профиле, чтобы следить за его успеваемостью", Icons.Default.ChildCare)
                } else {
                    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("$attendance%", "Посещаемость", Icons.Default.FactCheck, Modifier.weight(1f), KiberzapisGreen)
                        StatCard("%.1f".format(average), "Средняя оценка", Icons.Default.Star, Modifier.weight(1f), KiberzapisOrange)
                    }
                    SectionTitle("Динамика оценок")
                    AppCard {
                        if (ratedGrades.isEmpty()) {
                            EmptyState("Оценок пока нет", "Преподаватель добавит их после посещённого занятия", Icons.Default.Insights)
                        } else {
                            Column(Modifier.padding(18.dp)) {
                                Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                                    ratedGrades.takeLast(6).forEach { grade ->
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                            Text("${grade.score}", style = MaterialTheme.typography.labelLarge)
                                            Spacer(Modifier.height(5.dp))
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height((22 + grade.score * 21).dp)
                                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                                    .background(if (grade.score >= 4) KiberzapisYellow else KiberzapisOrange)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                grade.date.asDate()?.let { "%02d.%02d".format(it.dayOfMonth, it.monthValue) } ?: "—",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SectionTitle("Результаты по темам")
                }
            }
        }
        if (children.isNotEmpty()) {
            items(grades.sortedByDescending { it.date }, key = { it.gradeId }) { grade ->
                AppCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).background(KiberzapisYellow, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Text(
                                    if (grade.attended && grade.score in 1..5) "${grade.score}" else "—",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(grade.topic, style = MaterialTheme.typography.titleMedium)
                                Text(grade.date.toFullDate(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            InfoPill(if (grade.attended) "Был(а)" else "Пропуск", color = if (grade.attended) KiberzapisGreen else KiberzapisRed)
                        }
                        if (grade.comment.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(grade.comment, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
