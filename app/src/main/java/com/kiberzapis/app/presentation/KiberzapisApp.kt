package com.kiberzapis.app.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kiberzapis.app.presentation.auth.LoginScreen
import com.kiberzapis.app.presentation.auth.PasswordRecoveryScreen
import com.kiberzapis.app.presentation.auth.WelcomeScreen
import com.kiberzapis.app.presentation.theme.KiberzapisYellow

@Composable
fun KiberzapisApp(appViewModel: AppViewModel = hiltViewModel()) {
    val state by appViewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            appViewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                !state.initialized -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(16.dp))
                        Text("Загружаем данные…")
                    }
                }
                state.currentUser == null -> {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = "welcome") {
                        composable("welcome") {
                            WelcomeScreen(onLogin = { navController.navigate("login") })
                        }
                        composable("login") {
                            LoginScreen(
                                onBack = { navController.popBackStack() },
                                onLogin = appViewModel::login,
                                onForgotPassword = { navController.navigate("recovery") },
                                termsRequired = state.termsRequired,
                                onDismissTerms = appViewModel::dismissTermsPrompt,
                                busy = state.busy,
                            )
                        }
                        composable("recovery") {
                            PasswordRecoveryScreen(
                                onBack = { navController.popBackStack() },
                                onRequestCode = appViewModel::requestRecoveryCode,
                                onVerifyCode = appViewModel::verifyRecoveryCode,
                                onResetPassword = appViewModel::completeRecovery,
                                onComplete = {
                                    navController.navigate("login") {
                                        popUpTo("welcome") { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                }
                else -> RoleNavigation(state = state, appViewModel = appViewModel)
            }
            Column(Modifier.align(Alignment.TopCenter)) {
                if (state.busy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().statusBarsPadding())
                }
                if (state.isOffline && state.currentUser != null) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = KiberzapisYellow) {
                        Text(
                            "Офлайн-режим: показаны сохранённые данные. Изменения доступны только онлайн.",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
