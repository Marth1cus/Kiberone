package com.kiberzapis.app.presentation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.kiberzapis.app.data.local.Role
import com.kiberzapis.app.presentation.common.UserProfileScreen
import com.kiberzapis.app.presentation.manager.*
import com.kiberzapis.app.presentation.parent.*
import com.kiberzapis.app.presentation.teacher.*
import com.kiberzapis.app.presentation.theme.KiberzapisBlack
import com.kiberzapis.app.presentation.theme.KiberzapisYellow

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val parentTabs = listOf(
    Tab("parent_home", "Главная", Icons.Default.Home),
    Tab("schedule", "Расписание", Icons.Default.CalendarMonth),
    Tab("bookings", "Записи", Icons.Default.Bookmark),
    Tab("progress", "Прогресс", Icons.Default.Insights),
    Tab("profile", "Профиль", Icons.Default.Person)
)

private val teacherTabs = listOf(
    Tab("teacher_home", "Сегодня", Icons.Default.Home),
    Tab("teacher_schedule", "Занятия", Icons.Default.CalendarMonth),
    Tab("teacher_students", "Дети", Icons.Default.Groups),
    Tab("teacher_reviews", "Отзывы", Icons.Default.RateReview),
    Tab("profile", "Профиль", Icons.Default.Person)
)

private val managerTabs = listOf(
    Tab("manager_dashboard", "Главная", Icons.Default.Dashboard),
    Tab("manager_lessons", "Занятия", Icons.Default.CalendarMonth),
    Tab("manager_people", "Люди", Icons.Default.Groups),
    Tab("manager_content", "Курсы", Icons.Default.MenuBook),
    Tab("profile", "Профиль", Icons.Default.Person)
)

@Composable
fun RoleNavigation(state: AppUiState, appViewModel: AppViewModel) {
    val user = state.currentUser ?: return
    val navController = rememberNavController()
    // у каждой роли свой набор вкладок, но навигация общая
    val tabs = when (user.role) {
        Role.PARENT -> parentTabs
        Role.TEACHER -> teacherTabs
        Role.MANAGER -> managerTabs
    }
    val start = tabs.first().route
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    LaunchedEffect(state.pushDestination, user.role) {
        val destination = state.pushDestination ?: return@LaunchedEffect
        val target = when (destination.route) {
            "lessons" -> when (user.role) {
                Role.PARENT -> destination.lessonId?.let { "lesson/$it" } ?: "schedule"
                Role.TEACHER -> destination.lessonId?.let { "teacher_lesson/$it" } ?: "teacher_schedule"
                Role.MANAGER -> "manager_lessons"
            }
            "progress" -> when (user.role) {
                Role.PARENT -> destination.childId?.let { "progress/$it" } ?: "progress"
                Role.TEACHER -> "teacher_students"
                Role.MANAGER -> "manager_people"
            }
            "reviews" -> when (user.role) {
                Role.PARENT -> "teachers"
                Role.TEACHER -> "teacher_reviews"
                Role.MANAGER -> "manager_dashboard"
            }
            else -> start
        }
        navController.navigate(target) { launchSingleTop = true }
        appViewModel.consumePushDestination()
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            val returnedToTab = navController.popBackStack(tab.route, inclusive = false)
                            if (currentRoute != tab.route && !returnedToTab) {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = {
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = KiberzapisBlack,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = KiberzapisYellow
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = start,
            modifier = Modifier.padding(padding)
        ) {
            composable("parent_home") {
                ParentHomeScreen(
                    state = state,
                    onLesson = { navController.navigate("lesson/$it") },
                    onSchedule = { navController.navigate("schedule") },
                    onWallet = { navController.navigate("wallet") },
                    onTeachers = { navController.navigate("teachers") },
                    onProgress = { navController.navigate("progress") }
                )
            }
            composable("schedule") { ParentScheduleScreen(state = state, onLesson = { navController.navigate("lesson/$it") }) }
            composable("bookings") {
                ParentBookingsScreen(
                    state = state,
                    onCancel = { appViewModel.cancelBooking(it, user.userId) },
                    onLesson = { navController.navigate("lesson/$it") }
                )
            }
            composable("progress") { ChildProgressScreen(state) }
            composable(
                "progress/{childId}",
                arguments = listOf(navArgument("childId") { type = NavType.LongType }),
            ) { entry ->
                ChildProgressScreen(state, requestedChildId = entry.arguments?.getLong("childId") ?: 0L)
            }
            composable("wallet") { CyberonWalletScreen(state, onBack = { navController.popBackStack() }) }
            composable("teachers") {
                ParentTeachersScreen(state = state, onBack = { navController.popBackStack() }, onSaveReview = appViewModel::saveReview)
            }
            composable(
                "lesson/{lessonId}",
                arguments = listOf(navArgument("lessonId") { type = NavType.LongType })
            ) { entry ->
                ParentLessonDetailsScreen(
                    state = state,
                    lessonId = entry.arguments?.getLong("lessonId") ?: 0,
                    onBack = { navController.popBackStack() },
                    onBook = { lessonId, childId -> appViewModel.bookLesson(lessonId, childId, user.userId) }
                )
            }
            composable("profile") {
                UserProfileScreen(
                    state = state,
                    onSaveUser = appViewModel::updateProfile,
                    onSaveChild = appViewModel::saveChild,
                    onSaveSettings = appViewModel::saveNotificationSettings,
                    onThemeChange = appViewModel::setThemeMode,
                    onRefresh = appViewModel::refresh,
                    onLogout = appViewModel::logout
                )
            }

            composable("teacher_home") { TeacherHomeScreen(state = state, onLesson = { navController.navigate("teacher_lesson/$it") }) }
            composable("teacher_schedule") { TeacherScheduleScreen(state = state, onLesson = { navController.navigate("teacher_lesson/$it") }) }
            composable("teacher_students") { TeacherStudentsScreen(state) }
            composable("teacher_reviews") { TeacherReviewsScreen(state = state, onReply = appViewModel::replyToReview) }
            composable(
                "teacher_lesson/{lessonId}",
                arguments = listOf(navArgument("lessonId") { type = NavType.LongType })
            ) { entry ->
                TeacherLessonScreen(
                    state = state,
                    lessonId = entry.arguments?.getLong("lessonId") ?: 0,
                    onBack = { navController.popBackStack() },
                    onSaveGrade = appViewModel::saveGrade,
                    onCyberons = appViewModel::addCyberons
                )
            }

            composable("manager_dashboard") {
                ManagerDashboardScreen(
                    state = state,
                    onCancelBooking = { appViewModel.cancelBooking(it, user.userId) },
                    onCancelLesson = appViewModel::setLessonCancelled
                )
            }
            composable("manager_lessons") {
                ManagerLessonsScreen(
                    state = state,
                    onSave = appViewModel::saveLesson,
                    onDelete = appViewModel::deleteLesson,
                    onCancel = appViewModel::setLessonCancelled,
                    onBook = appViewModel::bookLessonByManager
                )
            }
            composable("manager_people") {
                ManagerPeopleScreen(
                    state = state,
                    onSaveUser = appViewModel::saveUser,
                    onDeleteUser = appViewModel::deleteUser,
                    onSaveChild = appViewModel::saveChild,
                    onDeleteChild = appViewModel::deleteChild
                )
            }
            composable("manager_content") {
                ManagerCoursesScreen(
                    state = state,
                    onSaveTopic = appViewModel::saveTopic,
                    onDeleteTopic = appViewModel::deleteTopic,
                    onSaveGroup = appViewModel::saveGroup,
                    onDeleteGroup = appViewModel::deleteGroup,
                    onSaveMaterial = appViewModel::saveMaterial,
                    onDeleteMaterial = appViewModel::deleteMaterial
                )
            }
        }
    }
}
