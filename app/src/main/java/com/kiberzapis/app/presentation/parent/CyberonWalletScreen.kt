package com.kiberzapis.app.presentation.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.presentation.AppUiState
import com.kiberzapis.app.presentation.common.*
import com.kiberzapis.app.presentation.theme.*

@Composable
fun CyberonWalletScreen(state: AppUiState, onBack: () -> Unit) {
    val user = state.currentUser ?: return
    val children = state.children.filter { it.parentId == user.userId }
    var selectedChild by remember { mutableLongStateOf(children.firstOrNull()?.childId ?: 0) }
    LaunchedEffect(children) { if (children.none { it.childId == selectedChild }) selectedChild = children.firstOrNull()?.childId ?: 0 }
    val transactions = state.transactions.filter { it.childId == selectedChild }
    val balance = transactions.sumOf { it.amount }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 26.dp)) {
        item { ScreenHeader("Кибероны", "Валюта за учебные достижения", onBack) }
        if (children.isNotEmpty()) item { ChildSelector(children, selectedChild) { selectedChild = it } }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(18.dp))
                AppCard(containerColor = KiberzapisOrange) {
                    Column(Modifier.padding(22.dp)) {
                        Text("Текущий баланс", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.86f))
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MonetizationOn, null, tint = Color.White, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("$balance", style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text("киберонов", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Получайте валюту за проекты и активность, обменивайте на награды в школе.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
                    }
                }
                SectionTitle("История операций")
                if (transactions.isEmpty()) EmptyState("Операций пока нет", "Баллы появятся после первого занятия", Icons.Default.AccountBalanceWallet)
            }
        }
        items(transactions, key = { it.transactionId }) { transaction ->
            AppCard(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(if (transaction.amount > 0) Color(0xFFE4F5ED) else Color(0xFFFFE9EC), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (transaction.amount > 0) Icons.Default.Add else Icons.Default.Remove, null, tint = if (transaction.amount > 0) KiberzapisGreen else KiberzapisRed)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(transaction.reason, style = MaterialTheme.typography.labelLarge)
                        Text(transaction.date.toFullDate(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        (if (transaction.amount > 0) "+" else "") + transaction.amount,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (transaction.amount > 0) KiberzapisGreen else KiberzapisRed
                    )
                }
            }
        }
    }
}
