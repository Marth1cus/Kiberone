package com.kiberzapis.app.presentation.common

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.R
import com.kiberzapis.app.data.local.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun KiberzapisLogo(modifier: Modifier = Modifier, logoWidth: Dp = 250.dp) {
    val darkBackground = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val image: @Composable () -> Unit = {
        Image(
            painter = painterResource(R.drawable.kiberzapis_logo),
            contentDescription = "КиберЗапись",
            modifier = Modifier.width(logoWidth),
            contentScale = ContentScale.Fit,
        )
    }
    if (darkBackground) {
        Surface(
            modifier = modifier,
            color = Color.White,
            shape = RoundedCornerShape(24.dp),
        ) {
            Box(Modifier.padding(10.dp)) { image() }
        }
    } else {
        Box(modifier = modifier) { image() }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    action: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            Spacer(Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) Row(content = action)
    }
}

@Composable
fun SectionTitle(title: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(
                    actionText,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = KiberzapisYellow, contentColor = KiberzapisBlack, disabledContainerColor = Color(0xFFE8E9EB), disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val colors = CardDefaults.cardColors(
        containerColor = containerColor,
        contentColor = if (containerColor.luminance() > 0.45f) KiberzapisBlack else Color.White,
    )
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val cardModifier = modifier.fillMaxWidth()
    if (onClick != null) {
        Card(onClick = onClick, modifier = cardModifier, shape = shape, colors = colors, border = border, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp), content = content)
    } else {
        Card(modifier = cardModifier, shape = shape, colors = colors, border = border, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp), content = content)
    }
}

@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, color: Color = KiberzapisPurple) {
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Box(modifier = modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Text(initials, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun InfoPill(text: String, icon: ImageVector? = null, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, background: Color = MaterialTheme.colorScheme.surfaceVariant) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(background).padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "Поиск",
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(150)) },
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (value.isEmpty()) null else ({
            IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Default.Clear, contentDescription = "Очистить поиск")
            }
        }),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

@Composable
fun rememberSafeUriOpener(): (String) -> Unit {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    return remember(context, uriHandler) {
        { url ->
            runCatching { uriHandler.openUri(url) }
                .onFailure {
                    Toast.makeText(context, "Не удалось открыть ссылку. Проверьте браузер и адрес.", Toast.LENGTH_SHORT).show()
                }
        }
    }
}

@Composable
fun LessonCard(
    lesson: LessonEntity,
    freeSeats: Int,
    booking: BookingEntity? = null,
    onClick: () -> Unit
) {
    AppCard(onClick = onClick) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(lesson.date.dayLabel().uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(lesson.topic, style = MaterialTheme.typography.titleMedium)
                    Text(lesson.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                InfoPill("${lesson.startTime}–${lesson.endTime}", Icons.Default.Schedule, KiberzapisBlack, KiberzapisYellow)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPill(lesson.room, Icons.Default.MeetingRoom)
                InfoPill(lesson.ageRange, Icons.Default.ChildCare)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(lesson.teacherName, Modifier.size(34.dp), KiberzapisOrange)
                Spacer(Modifier.width(8.dp))
                Text(lesson.teacherName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                when {
                    lesson.isCancelled -> InfoPill("Отменено", color = KiberzapisRed, background = Color(0xFFFFE9EC))
                    booking?.status == BookingStatus.ACTIVE -> InfoPill("Вы записаны", Icons.Default.Check, KiberzapisGreen, Color(0xFFE4F5ED))
                    booking?.status == BookingStatus.WAITING -> InfoPill("Лист ожидания", color = KiberzapisOrange, background = Color(0xFFFFF0E3))
                    freeSeats == 0 -> InfoPill("Нет мест", color = KiberzapisRed, background = Color(0xFFFFE9EC))
                    else -> Text(pluralSeats(freeSeats), style = MaterialTheme.typography.labelMedium, color = KiberzapisGreen)
                }
            }
        }
    }
}

@Composable
fun ChildSelector(children: List<ChildEntity>, selectedId: Long?, onSelected: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(children, key = { it.childId }) { child ->
            FilterChip(
                selected = child.childId == selectedId,
                onClick = { onSelected(child.childId) },
                label = { Text(child.name.substringBefore(" ")) },
                leadingIcon = if (child.childId == selectedId) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null,
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiberzapisYellow, selectedLabelColor = KiberzapisBlack)
            )
        }
    }
}

@Composable
fun EmptyState(title: String, text: String, icon: ImageVector = Icons.Default.EventBusy, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun StatCard(value: String, label: String, icon: ImageVector, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    AppCard(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(25.dp))
            Spacer(Modifier.height(12.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmText: String = "Удалить", onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirmText, color = KiberzapisRed) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
fun RatingStars(rating: Int, onRating: ((Int) -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(5) { index ->
            val value = index + 1
            val icon = if (value <= rating) Icons.Default.Star else Icons.Default.StarBorder
            if (onRating != null) {
                IconButton(onClick = { onRating(value) }, modifier = Modifier.size(44.dp)) {
                    Icon(icon, contentDescription = "$value из 5", tint = KiberzapisOrange)
                }
            } else {
                Icon(icon, contentDescription = null, tint = KiberzapisOrange, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun QuickAction(title: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 106.dp)
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(KiberzapisYellow),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = KiberzapisBlack)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                title,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}
