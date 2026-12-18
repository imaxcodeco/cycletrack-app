package com.seuapp.cycletrack.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.seuapp.cycletrack.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import java.time.LocalDate
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.seuapp.cycletrack.data.local.prefs.OnboardingPrefs
import com.seuapp.cycletrack.domain.model.AuthState
import com.seuapp.cycletrack.presentation.ui.auth.AuthScreen
import com.seuapp.cycletrack.presentation.ui.clinical.ClinicalProfileScreen
import com.seuapp.cycletrack.presentation.ui.contraceptive.AddContraceptiveMethodScreen
import com.seuapp.cycletrack.presentation.ui.contraceptive.ContraceptiveScreen
import com.seuapp.cycletrack.presentation.ui.clinical.ReportsScreen
import com.seuapp.cycletrack.presentation.ui.clinical.SubscriptionScreen
import com.seuapp.cycletrack.presentation.ui.calendar.CalendarScreen
import com.seuapp.cycletrack.presentation.ui.content.ArticleDetailScreen
import com.seuapp.cycletrack.presentation.ui.content.ContentScreen
import com.seuapp.cycletrack.presentation.ui.home.HomeScreen
import com.seuapp.cycletrack.presentation.ui.insights.InsightsScreen
import com.seuapp.cycletrack.presentation.ui.logging.LoggingScreen
import com.seuapp.cycletrack.presentation.ui.logging.LoggingSection
import com.seuapp.cycletrack.presentation.ui.messages.ChatScreen
import com.seuapp.cycletrack.presentation.ui.messages.MessagesScreen
import com.seuapp.cycletrack.presentation.ui.onboarding.OnboardingScreen
import com.seuapp.cycletrack.presentation.ui.partner.PartnerScreen
import com.seuapp.cycletrack.presentation.ui.pregnancy.PregnancyScreen
import com.seuapp.cycletrack.presentation.ui.profile.ProfileScreen
import com.seuapp.cycletrack.presentation.ui.settings.CycleSettingsScreen
import com.seuapp.cycletrack.presentation.ui.settings.LanguageSettingsScreen
import com.seuapp.cycletrack.presentation.ui.settings.RemindersScreen
import com.seuapp.cycletrack.presentation.viewmodel.AuthViewModel

/** Rotas do app. */
object Routes {
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val LOGGING = "logging"
    const val LOGGING_DATE = "logging/date/{epochDay}"
    const val LOGGING_SECTION = "logging/{section}"
    fun loggingSection(section: LoggingSection) = "logging/${section.routeValue}"
    const val INSIGHTS = "insights"
    const val PROFILE = "profile"
    const val CYCLE_SETTINGS = "cycle_settings"
    const val CLINICAL_PROFILE = "clinical_profile"
    const val REPORTS = "reports"
    const val SUBSCRIPTION = "subscription"
    const val LANGUAGE_SETTINGS = "language_settings"
    const val CONTRACEPTIVE = "contraceptive"
    const val ADD_CONTRACEPTIVE_METHOD = "add_contraceptive_method/{mode}"
    fun addContraceptiveMethod(mode: String) = "add_contraceptive_method/$mode"
    const val REMINDERS = "reminders"
    const val CONTENT = "content"
    const val ARTICLE_DETAIL = "article_detail/{articleId}"
    const val MESSAGES = "messages"
    const val CHAT = "chat"
    const val PARTNER = "partner"
    const val PREGNANCY = "pregnancy_tracking"
    fun articleDetail(articleId: String) = "article_detail/$articleId"
}

private data class BottomItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
private fun bottomItems(): List<BottomItem> = listOf(
    BottomItem(Routes.HOME, stringResource(R.string.nav_home), Icons.Filled.Home),
    BottomItem(Routes.CALENDAR, stringResource(R.string.nav_calendar), Icons.Filled.CalendarMonth),
    BottomItem(Routes.LOGGING, stringResource(R.string.nav_logging), Icons.Filled.EditNote),
    BottomItem(Routes.CONTENT, stringResource(R.string.nav_content), Icons.Filled.MenuBook),
    // "Mensagens" (chat de respostas fixas) removido do v1 por ser decorativo. As telas
    // MessagesScreen/ChatScreen e as rotas MESSAGES/CHAT permanecem no código para um v1.1
    // com assistente real — basta readicionar este item para reativar a aba.
    BottomItem(Routes.INSIGHTS, stringResource(R.string.nav_insights), Icons.Filled.Insights),
    BottomItem(Routes.PROFILE, stringResource(R.string.nav_profile), Icons.Filled.Person)
)

@Composable
fun CycleTrackApp() {
    val context = LocalContext.current
    val bottomItems = bottomItems()
    val authViewModel: AuthViewModel = hiltViewModel()
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val isCheckingSession by authViewModel.isCheckingSession.collectAsStateWithLifecycle()

    if (isCheckingSession) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val navController = rememberNavController()
    var onboardingDone by remember { mutableStateOf(OnboardingPrefs.isComplete(context)) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = currentDestination?.hierarchy?.any { dest ->
        bottomItems.any { item -> dest.route == item.route }
    } == true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = when {
                authState !is AuthState.Authenticated -> Routes.AUTH
                !onboardingDone -> Routes.ONBOARDING
                else -> Routes.HOME
            },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.AUTH) {
                AuthScreen(
                    viewModel = authViewModel,
                    onAuthSuccess = {
                        val next = if (onboardingDone) Routes.HOME else Routes.ONBOARDING
                        navController.navigate(next) {
                            popUpTo(Routes.AUTH) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onFinish = { registerCurrentContraceptive ->
                        OnboardingPrefs.setComplete(context)
                        onboardingDone = true
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                        if (registerCurrentContraceptive) {
                            navController.navigate(Routes.addContraceptiveMethod("onboarding"))
                        }
                    }
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onNavigateToLogging = { section ->
                        val route = section?.let { Routes.loggingSection(it) } ?: Routes.LOGGING
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToReports = { navController.navigate(Routes.REPORTS) },
                    onNavigateToContraceptive = { navController.navigate(Routes.CONTRACEPTIVE) },
                    onNavigateToPregnancy = { navController.navigate(Routes.PREGNANCY) },
                )
            }
            composable(Routes.CALENDAR) {
                CalendarScreen(onLogDate = { date ->
                    navController.navigate("logging/date/" + date.toEpochDay())
                })
            }
            composable(
                Routes.LOGGING_DATE,
                arguments = listOf(navArgument("epochDay") { type = NavType.LongType }),
            ) { entry ->
                val epochDay = checkNotNull(entry.arguments).getLong("epochDay")
                LoggingScreen(initialDate = LocalDate.ofEpochDay(epochDay), onBack = { navController.popBackStack() })
            }
            composable(Routes.LOGGING) { LoggingScreen() }
            composable(
                Routes.LOGGING_SECTION,
                arguments = listOf(navArgument("section") { type = NavType.StringType }),
            ) { backStackEntry ->
                val section = LoggingSection.fromRouteValue(backStackEntry.arguments?.getString("section"))
                LoggingScreen(initialSection = section, onBack = { navController.popBackStack() })
            }
            composable(Routes.INSIGHTS) { InsightsScreen() }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    onNavigateToCycleSettings = { navController.navigate(Routes.CYCLE_SETTINGS) },
                    onNavigateToLanguageSettings = { navController.navigate(Routes.LANGUAGE_SETTINGS) },
                    onNavigateToReminders = { navController.navigate(Routes.REMINDERS) },
                    onNavigateToPartner = { navController.navigate(Routes.PARTNER) },
                    onNavigateToClinicalProfile = { navController.navigate(Routes.CLINICAL_PROFILE) },
                    onNavigateToReports = { navController.navigate(Routes.REPORTS) },
                    onNavigateToContraceptive = { navController.navigate(Routes.CONTRACEPTIVE) },
                    onNavigateToPregnancy = { navController.navigate(Routes.PREGNANCY) },
                    onSignOut = {
                        navController.navigate(Routes.AUTH) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    authViewModel = authViewModel
                )
            }
            composable(Routes.PREGNANCY) {
                PregnancyScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.CYCLE_SETTINGS) {
                CycleSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.LANGUAGE_SETTINGS) {
                LanguageSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.CONTRACEPTIVE) {
                ContraceptiveScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateToAddMethod = { mode -> navController.navigate(Routes.addContraceptiveMethod(mode)) },
                    onNavigateToLogging = { section ->
                        val route = section?.let { Routes.loggingSection(it) } ?: Routes.LOGGING
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToSubscription = { navController.navigate(Routes.SUBSCRIPTION) },
                )
            }
            composable(
                Routes.ADD_CONTRACEPTIVE_METHOD,
                arguments = listOf(navArgument("mode") { type = NavType.StringType }),
            ) { backStackEntry ->
                val mode = backStackEntry.arguments?.getString("mode") ?: "new"
                AddContraceptiveMethodScreen(
                    isEditing = mode == "edit",
                    requireStartDate = mode == "onboarding",
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.CLINICAL_PROFILE) {
                ClinicalProfileScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.REPORTS) {
                ReportsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateToSubscription = { navController.navigate(Routes.SUBSCRIPTION) },
                )
            }
            composable(Routes.SUBSCRIPTION) {
                SubscriptionScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.REMINDERS) {
                RemindersScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.CONTENT) {
                ContentScreen(onArticleClick = { articleId -> navController.navigate(Routes.articleDetail(articleId)) })
            }
            composable(
                Routes.ARTICLE_DETAIL,
                arguments = listOf(navArgument("articleId") { type = NavType.StringType })
            ) { backStackEntry ->
                val articleId = backStackEntry.arguments?.getString("articleId") ?: ""
                ArticleDetailScreen(articleId = articleId, onBack = { navController.popBackStack() })
            }
            composable(Routes.MESSAGES) {
                MessagesScreen(onOpenChat = { navController.navigate(Routes.CHAT) })
            }
            composable(Routes.CHAT) {
                ChatScreen(onClose = { navController.popBackStack() })
            }
            composable(Routes.PARTNER) {
                PartnerScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
