package com.kiberzapis.app.presentation.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.kiberzapis.app.R
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kiberzapis.app.presentation.common.AppCard
import com.kiberzapis.app.presentation.common.KiberzapisLogo
import com.kiberzapis.app.presentation.common.LegalLinks
import com.kiberzapis.app.presentation.common.PrimaryButton
import com.kiberzapis.app.presentation.common.ScreenHeader
import com.kiberzapis.app.presentation.theme.KiberzapisBlack
import com.kiberzapis.app.presentation.theme.KiberzapisYellow

@Composable
fun WelcomeScreen(onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(52.dp))
        KiberzapisLogo(logoWidth = 260.dp)
        Spacer(Modifier.height(30.dp))
        AppCard(containerColor = KiberzapisYellow) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    "Всё обучение ребёнка — в одном месте",
                    style = MaterialTheme.typography.headlineMedium,
                    color = KiberzapisBlack,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Расписание, прогресс, кибероны и обратная связь от преподавателей",
                    style = MaterialTheme.typography.bodyLarge,
                    color = KiberzapisBlack.copy(alpha = 0.76f),
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onLogin,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KiberzapisBlack, contentColor = Color.White),
                ) { Text("Войти в кабинет", style = MaterialTheme.typography.labelLarge) }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

private const val TERMS_VERSION = "2026-12-09"

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLogin: (String, String, String?) -> Unit,
    onForgotPassword: () -> Unit,
    termsRequired: Boolean,
    onDismissTerms: () -> Unit,
    busy: Boolean,
) {
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader("Вход", "С возвращением в КиберЗапись", onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {
            KiberzapisLogo(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
            Spacer(Modifier.height(12.dp))
            AppCard {
                Column(Modifier.padding(18.dp)) {
                    Text("Ваш кабинет", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Используйте email или телефон, указанные менеджером",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it.take(255) },
                        label = { Text("Email или телефон") },
                        leadingIcon = { Icon(Icons.Default.Person, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128) },
                        label = { Text("Пароль") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { visible = !visible }) {
                                Icon(
                                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (visible) "Скрыть пароль" else "Показать пароль",
                                )
                            }
                        },
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    TextButton(onClick = onForgotPassword, modifier = Modifier.align(Alignment.End)) {
                        Text("Забыли пароль?")
                    }
                    PrimaryButton(
                        "Войти",
                        { onLogin(identifier.trim(), password, null) },
                        Modifier.fillMaxWidth(),
                        enabled = !busy && identifier.isNotBlank() && password.isNotBlank(),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Самостоятельная регистрация недоступна. Аккаунт и первый пароль выдаёт менеджер школы.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            LegalLinks()
            Spacer(Modifier.height(12.dp))
        }
    }

    if (termsRequired) {
        AlertDialog(
            onDismissRequest = onDismissTerms,
            title = { Text(stringResource(R.string.legal_terms)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.legal_terms_first_login))
                    LegalLinks()
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onLogin(identifier.trim(), password, TERMS_VERSION) },
                    enabled = !busy && identifier.isNotBlank() && password.isNotBlank(),
                ) { Text(stringResource(R.string.legal_accept_terms)) }
            },
            dismissButton = {
                TextButton(onClick = onDismissTerms) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
fun PasswordRecoveryScreen(
    onBack: () -> Unit,
    onRequestCode: (String, () -> Unit) -> Unit,
    onVerifyCode: (String, String, (String) -> Unit) -> Unit,
    onResetPassword: (String, String, () -> Unit) -> Unit,
    onComplete: () -> Unit,
) {
    var stage by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var resetToken by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
    ) {
        ScreenHeader(
            "Восстановление",
            when (stage) {
                0 -> "Шаг 1 из 3 · получение кода"
                1 -> "Шаг 2 из 3 · проверка кода"
                else -> "Шаг 3 из 3 · новый пароль"
            },
            onBack,
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            AppCard {
                Column(Modifier.padding(18.dp)) {
                    when (stage) {
                        0 -> {
                            Text("Получите код на почту", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Код действует 10 минут. Ответ приложения не раскрывает, зарегистрирован ли email.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(18.dp))
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it.take(255) },
                                label = { Text("Email аккаунта") },
                                leadingIcon = { Icon(Icons.Default.Email, null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(18.dp))
                            PrimaryButton(
                                "Отправить код",
                                { onRequestCode(email.trim()) { stage = 1 } },
                                Modifier.fillMaxWidth(),
                                enabled = email.contains("@"),
                            )
                        }
                        1 -> {
                            Text("Введите код из письма", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Проверьте папку «Спам». После пяти неверных попыток потребуется новый код.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(18.dp))
                            OutlinedTextField(
                                value = code,
                                onValueChange = { code = it.filter(Char::isDigit).take(6) },
                                label = { Text("Шестизначный код") },
                                leadingIcon = { Icon(Icons.Default.Pin, null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(18.dp))
                            PrimaryButton(
                                "Подтвердить код",
                                {
                                    onVerifyCode(email.trim(), code) { token ->
                                        resetToken = token
                                        stage = 2
                                    }
                                },
                                Modifier.fillMaxWidth(),
                                enabled = code.length == 6,
                            )
                            TextButton(
                                onClick = { onRequestCode(email.trim()) { code = ""; resetToken = "" } },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) { Text("Отправить код повторно") }
                        }
                        else -> {
                            Text("Придумайте новый пароль", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "От 8 до 128 символов. После сохранения потребуется новый вход на всех устройствах.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(18.dp))
                            RecoveryPasswordField(password, { password = it }, "Новый пароль", visible) { visible = !visible }
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = confirmation,
                                onValueChange = { confirmation = it.take(128) },
                                label = { Text("Повторите пароль") },
                                leadingIcon = { Icon(Icons.Default.Lock, null) },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                isError = confirmation.isNotEmpty() && confirmation != password,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (confirmation.isNotEmpty() && confirmation != password) {
                                Text(
                                    "Пароли не совпадают",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            PrimaryButton(
                                "Сохранить пароль",
                                { onResetPassword(resetToken, password, onComplete) },
                                Modifier.fillMaxWidth(),
                                enabled = resetToken.isNotBlank() && password.length >= 8 && password == confirmation,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RecoveryPasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onVisibilityChange: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(128)) },
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Lock, null) },
        trailingIcon = {
            IconButton(onClick = onVisibilityChange) {
                Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Показать или скрыть пароль")
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
