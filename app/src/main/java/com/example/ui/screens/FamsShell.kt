package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.network.User
import com.example.data.network.UserRole
import com.example.data.preferences.ThemeMode
import com.example.data.repository.FamsRepository
import com.example.notifications.NotificationsSyncWorker
import com.example.ui.components.ThemeCycleButton
import com.example.ui.navigation.FamsRoutes
import com.example.ui.navigation.RoleTab
import com.example.ui.navigation.RoleTabs
import com.example.ui.theme.FamsTheme
import com.example.ui.viewmodel.AccountViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.FocusViewModel
import com.example.ui.viewmodel.GpaViewModel
import com.example.ui.viewmodel.NotificationsViewModel
import com.example.ui.viewmodel.ParentAiViewModel
import com.example.ui.viewmodel.ResultsViewModel

@Composable
fun FamsShell(
    user: User,
    repository: FamsRepository,
    themeMode: ThemeMode,
    deepLinkTab: String? = null,
    openNotificationsRequest: Boolean = false,
    onDeepLinkConsumed: () -> Unit = {},
    onCycleTheme: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onUserUpdated: (User) -> Unit,
    onSessionExpired: () -> Unit,
    onPasswordChangeRequired: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val colors = FamsTheme.colors
    val navController = rememberNavController()
    val role = user.userRole
    val tabs = remember(role) { RoleTabs.forRole(role) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: FamsRoutes.OVERVIEW

    var parentResultsSubTab by rememberSaveable(user.id) { mutableIntStateOf(0) }

    val dashboardViewModel: DashboardViewModel = viewModel(
        key = "dashboard_${user.id}",
        factory = DashboardViewModel.Factory(
            repository = repository,
            onSessionExpired = onSessionExpired,
            onPasswordChangeRequired = onPasswordChangeRequired,
        ),
    )
    val accountViewModel: AccountViewModel = viewModel(
        key = "account_${user.id}",
        factory = AccountViewModel.Factory(
            repository = repository,
            onUserUpdated = onUserUpdated,
            onSessionExpired = onSessionExpired,
        ),
    )
    val resultsViewModel: ResultsViewModel = viewModel(
        key = "results_${user.id}",
        factory = ResultsViewModel.Factory(
            role = role,
            repository = repository,
            onSessionExpired = onSessionExpired,
            onPasswordChangeRequired = onPasswordChangeRequired,
        ),
    )
    val gpaViewModel: GpaViewModel = viewModel(
        key = "gpa_${user.id}",
        factory = GpaViewModel.Factory(
            repository = repository,
            onSessionExpired = onSessionExpired,
            onPasswordChangeRequired = onPasswordChangeRequired,
        ),
    )
    val focusViewModel: FocusViewModel = viewModel(
        key = "focus_${user.id}",
        factory = FocusViewModel.Factory(
            role = role,
            appContext = context,
            repository = repository,
            onSessionExpired = onSessionExpired,
            onPasswordChangeRequired = onPasswordChangeRequired,
        ),
    )
    val notificationsViewModel: NotificationsViewModel = viewModel(
        key = "notifications_${user.id}",
        factory = NotificationsViewModel.Factory(
            repository = repository,
            onSessionExpired = onSessionExpired,
            onPasswordChangeRequired = onPasswordChangeRequired,
        ),
    )
    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    val resultsState by resultsViewModel.uiState.collectAsStateWithLifecycle()
    val gpaState by gpaViewModel.uiState.collectAsStateWithLifecycle()
    val focusState by focusViewModel.uiState.collectAsStateWithLifecycle()
    val notificationsState by notificationsViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(user.id) {
        NotificationsSyncWorker.schedule(context)
    }

    val navigateToTab: (String) -> Unit = { route ->
        val validRoute = if (tabs.any { it.route == route }) route else FamsRoutes.OVERVIEW
        navController.navigate(validRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(deepLinkTab, openNotificationsRequest) {
        if (!deepLinkTab.isNullOrBlank()) {
            when {
                deepLinkTab == FamsRoutes.GPA && role == UserRole.PARENT -> {
                    parentResultsSubTab = 1
                    navigateToTab(FamsRoutes.RESULTS)
                }
                else -> navigateToTab(deepLinkTab)
            }
            onDeepLinkConsumed()
        } else if (openNotificationsRequest) {
            notificationsViewModel.openInbox()
            onDeepLinkConsumed()
        }
    }

    val pdfOpen = resultsState.pdfViewerState != null

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.appBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!pdfOpen) {
                    Surface(
                        color = colors.frostedBar,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(start = 16.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.brand_wordmark),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.brandWordmark,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NotificationsBellButton(
                                        unreadCount = notificationsState.unreadCount,
                                        onClick = notificationsViewModel::openInbox,
                                    )
                                    ThemeCycleButton(
                                        themeMode = themeMode,
                                        onCycle = onCycleTheme,
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.border, thickness = 1.dp)
                        }
                    }
                }
            },
            bottomBar = {
                if (!pdfOpen) {
                    FamsBottomBar(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        onSelectTab = navigateToTab,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.appBackground)
                    .padding(innerPadding),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = FamsRoutes.OVERVIEW,
                ) {
                    for (tab in tabs) {
                        composable(tab.route) {
                            when (tab.route) {
                                FamsRoutes.OVERVIEW -> OverviewScreen(
                                    fallbackUser = user,
                                    uiState = dashboardState,
                                    onRefresh = { dashboardViewModel.load(isRefresh = true) },
                                    onNavigateToTab = navigateToTab,
                                    onOpenChildResults = { studentId ->
                                        resultsViewModel.selectStudentFilter(studentId)
                                        parentResultsSubTab = 0
                                        navigateToTab(FamsRoutes.RESULTS)
                                    },
                                    onOpenChildGpa = { studentId ->
                                        gpaViewModel.selectStudent(studentId)
                                        parentResultsSubTab = 1
                                        navigateToTab(FamsRoutes.RESULTS)
                                    },
                                )

                                FamsRoutes.RESULTS -> {
                                    if (role == UserRole.PARENT) {
                                        ParentResultsHub(
                                            selectedSubTab = parentResultsSubTab,
                                            onSelectSubTab = { parentResultsSubTab = it },
                                            resultsState = resultsState,
                                            resultsViewModel = resultsViewModel,
                                            gpaState = gpaState,
                                            gpaViewModel = gpaViewModel,
                                        )
                                    } else {
                                        ResultsScreen(
                                            role = role,
                                            uiState = resultsState,
                                            viewModel = resultsViewModel,
                                        )
                                    }
                                }

                                FamsRoutes.GPA -> GpaScreen(
                                    role = role,
                                    uiState = gpaState,
                                    viewModel = gpaViewModel,
                                )

                                FamsRoutes.STUDY -> FocusScreen(
                                    role = role,
                                    uiState = focusState,
                                    viewModel = focusViewModel,
                                )

                                FamsRoutes.ACCOUNT -> AccountScreen(
                                    user = user,
                                    themeMode = themeMode,
                                    uiState = accountState,
                                    onSelectTheme = onSelectTheme,
                                    onServerUrlChanged = accountViewModel::onServerUrlChanged,
                                    onSaveServerUrl = accountViewModel::saveServerUrl,
                                    onTestConnection = accountViewModel::testConnection,
                                    onCurrentPasswordChanged = accountViewModel::onCurrentPasswordChanged,
                                    onNewPasswordChanged = accountViewModel::onNewPasswordChanged,
                                    onConfirmPasswordChanged = accountViewModel::onConfirmPasswordChanged,
                                    onSubmitChangePassword = accountViewModel::submitChangePassword,
                                    onRequestSignOut = accountViewModel::requestSignOutDialog,
                                    onDismissSignOut = accountViewModel::dismissSignOutDialog,
                                    onConfirmSignOut = onSignOut,
                                )

                                else -> ComingSoonScreen(
                                    tabTitle = stringResource(tab.labelRes),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Parent-only Floating AI Helper Bubble (preserves chat state across tabs; hidden during PDF viewer)
        if (role == UserRole.PARENT && !notificationsState.isOpen) {
            ParentAiOverlayHost(
                userId = user.id,
                pdfOpen = pdfOpen,
                repository = repository,
                onSessionExpired = onSessionExpired,
                onPasswordChangeRequired = onPasswordChangeRequired,
            )
        }

        // App Notifications Inbox Modal
        if (notificationsState.isOpen) {
            NotificationsInboxOverlay(
                uiState = notificationsState,
                onClose = notificationsViewModel::closeInbox,
                onSetUnreadOnly = notificationsViewModel::setUnreadOnly,
                onMarkAllRead = notificationsViewModel::markAllRead,
                onClickNotification = { dto ->
                    if (!dto.isRead) notificationsViewModel.markRead(dto.id)
                    notificationsViewModel.closeInbox()
                    when (dto.targetTab?.lowercase()) {
                        "results" -> {
                            parentResultsSubTab = 0
                            dto.relatedStudentId?.let { resultsViewModel.selectStudentFilter(it) }
                            navigateToTab(FamsRoutes.RESULTS)
                        }
                        "gpa" -> {
                            dto.relatedStudentId?.let { gpaViewModel.selectStudent(it) }
                            if (role == UserRole.PARENT) {
                                parentResultsSubTab = 1
                                navigateToTab(FamsRoutes.RESULTS)
                            } else {
                                navigateToTab(FamsRoutes.GPA)
                            }
                        }
                        "focus" -> {
                            dto.relatedStudentId?.let { if (role != UserRole.STUDENT) focusViewModel.selectStudent(it) }
                            navigateToTab(FamsRoutes.STUDY)
                        }
                        "home" -> navigateToTab(FamsRoutes.OVERVIEW)
                    }
                },
            )
        }
    }
}

@Composable
private fun ParentAiOverlayHost(
    userId: String,
    pdfOpen: Boolean,
    repository: FamsRepository,
    onSessionExpired: () -> Unit,
    onPasswordChangeRequired: () -> Unit,
) {
    val parentAiViewModel: ParentAiViewModel = viewModel(
        key = "parent_ai_$userId",
        factory = ParentAiViewModel.Factory(
            repository = repository,
            onSessionExpired = onSessionExpired,
            onPasswordChangeRequired = onPasswordChangeRequired,
        ),
    )
    val parentAiState by parentAiViewModel.uiState.collectAsStateWithLifecycle()
    if (!pdfOpen) {
        ParentAiBubbleAndOverlay(
            uiState = parentAiState,
            viewModel = parentAiViewModel,
        )
    }
}

@Composable
private fun FamsBottomBar(
    tabs: List<RoleTab>,
    currentRoute: String,
    onSelectTab: (String) -> Unit,
) {
    val colors = FamsTheme.colors

    Surface(
        color = colors.frostedBar,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = colors.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (tab in tabs) {
                    val selected = tab.route == currentRoute
                    val tint = if (selected) colors.activeNavText else colors.textMuted
                    val label = stringResource(tab.labelRes)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clickable { onSelectTab(tab.route) }
                            .testTag("bottom_tab_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
