package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.di.AppContainer
import com.example.data.local.UserPreferences
import com.example.feature.auth.AuthGateScreen
import com.example.feature.grades.GradesScreen
import com.example.feature.grades.GradesViewModel
import com.example.feature.homework.HomeworkScreen
import com.example.feature.homework.HomeworkViewModel
import com.example.feature.pass.MoskvenokMyIdBridge
import com.example.feature.pass.MoskvenokQrPassDialog
import com.example.feature.profile.ProfileScreen
import com.example.feature.profile.ProfileViewModel
import com.example.feature.schedule.ScheduleViewModel
import com.example.feature.schedule.TodayScheduleScreen
import com.example.feature.schedule.components.DockTab
import com.example.feature.schedule.components.FloatingDockBar
import com.example.navigation.KlawdERoute
import com.example.ui.theme.KlawdETheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as KlawdEApp).container

        setContent {
            val prefsState by appContainer.preferences.preferences.collectAsStateWithLifecycle(
                initialValue = null,
            )
            val effectivePrefs = prefsState ?: UserPreferences()
            val scope = rememberCoroutineScope()

            KlawdETheme(
                darkTheme = true,
                amoled = effectivePrefs.amoledDark,
                dynamicColor = effectivePrefs.dynamicColor,
                palette = effectivePrefs.palette,
            ) {
                if (prefsState == null) {
                    // Instant true-AMOLED frame while DataStore loads (~5ms)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    )
                } else {
                    val isAuthenticated = effectivePrefs.hasAuthToken
                    Crossfade(
                        targetState = isAuthenticated,
                        label = "authGateTransition",
                    ) { authorized ->
                        if (authorized) {
                            KlawdERootNav(
                                appContainer = appContainer,
                                prefs = effectivePrefs,
                            )
                        } else {
                            AuthGateScreen(
                                onTokenCaptured = { token ->
                                    scope.launch {
                                        appContainer.preferences.saveEncryptedToken(token)
                                        appContainer.scheduleRepository.prepareRealAccountSession()
                                    }
                                },
                                onSessionCaptured = { token, cookies ->
                                    scope.launch {
                                        appContainer.preferences.saveEncryptedToken(token, cookies)
                                        appContainer.scheduleRepository.prepareRealAccountSession()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KlawdERootNav(
    appContainer: AppContainer,
    prefs: UserPreferences,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteName = backStackEntry?.destination?.route.orEmpty()
    val context = LocalContext.current

    val selectedTab = when {
        currentRouteName.contains("Homework") -> DockTab.HOMEWORK
        currentRouteName.contains("Grades") -> DockTab.GRADES
        currentRouteName.contains("Profile") -> DockTab.PROFILE
        else -> DockTab.TODAY
    }

    var showQrPass by remember { mutableStateOf(false) }
    var moskvenokSheetTab by remember { mutableStateOf<Int?>(null) }
    var showCampusLiveBrowser by remember { mutableStateOf(false) }
    var liveBrowserCreds by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    var isCampusRefreshing by remember { mutableStateOf(false) }
    val rootScope = rememberCoroutineScope()

    val activeProfile by appContainer.scheduleRepository.observeActiveProfile()
        .collectAsStateWithLifecycle(initialValue = null)
    val activeProfileId = activeProfile?.id.orEmpty()
    val campusSnapshot by remember(activeProfileId) {
        if (activeProfileId.isNotBlank()) {
            appContainer.scheduleRepository.observeCampusSnapshot(activeProfileId)
        } else {
            kotlinx.coroutines.flow.flowOf(com.example.data.local.CampusSnapshot())
        }
    }.collectAsStateWithLifecycle(initialValue = com.example.data.local.CampusSnapshot())
    val billingSynced by remember(activeProfileId) {
        if (activeProfileId.isNotBlank()) {
            appContainer.scheduleRepository.observeBillingSynced(activeProfileId)
        } else {
            kotlinx.coroutines.flow.flowOf(false)
        }
    }.collectAsStateWithLifecycle(initialValue = false)

    androidx.compose.runtime.LaunchedEffect(showCampusLiveBrowser) {
        if (showCampusLiveBrowser) {
            liveBrowserCreds = runCatching {
                appContainer.scheduleRepository.getAuthCredentials()
            }.getOrDefault(null to null)
        }
    }

    val handleQrTap: () -> Unit = {
        if (prefs.instantLaunchMyId && MoskvenokMyIdBridge.isMyIdInstalled(context)) {
            MoskvenokMyIdBridge.launchMyId(context)
        } else {
            showQrPass = true
        }
    }
    val handleQrLongPress: () -> Unit = { showQrPass = true }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = KlawdERoute.Today,
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
            modifier = Modifier.fillMaxSize(),
        ) {
            composable<KlawdERoute.Today> {
                val vm: ScheduleViewModel = viewModel(
                    factory = ScheduleViewModel.factory(
                        repository = appContainer.scheduleRepository,
                        preferences = appContainer.preferences,
                    ),
                )
                TodayScheduleScreen(
                    viewModel = vm,
                    onOpenQrPass = handleQrTap,
                    onLongClickQrPass = handleQrLongPress,
                    onOpenMoskvenok = {
                        moskvenokSheetTab = 0
                        if (activeProfileId.isNotBlank()) {
                            rootScope.launch {
                                isCampusRefreshing = true
                                runCatching { appContainer.scheduleRepository.fetchCampusData(activeProfileId) }
                                isCampusRefreshing = false
                            }
                        }
                    },
                    onOpenCanteen = {
                        moskvenokSheetTab = 1
                        if (activeProfileId.isNotBlank()) {
                            rootScope.launch {
                                isCampusRefreshing = true
                                runCatching { appContainer.scheduleRepository.fetchCampusData(activeProfileId) }
                                isCampusRefreshing = false
                            }
                        }
                    },
                )
            }

            composable<KlawdERoute.Homework> {
                val vm: HomeworkViewModel = viewModel(
                    factory = HomeworkViewModel.factory(
                        homeworkRepository = appContainer.homeworkRepository,
                        scheduleRepository = appContainer.scheduleRepository,
                    ),
                )
                HomeworkScreen(
                    viewModel = vm,
                    onOpenQrPass = handleQrTap,
                    onLongClickQrPass = handleQrLongPress,
                )
            }

            composable<KlawdERoute.Grades> {
                val vm: GradesViewModel = viewModel(
                    factory = GradesViewModel.factory(
                        gradesRepository = appContainer.gradesRepository,
                        scheduleRepository = appContainer.scheduleRepository,
                        preferences = appContainer.preferences,
                    ),
                )
                GradesScreen(
                    viewModel = vm,
                    onOpenQrPass = handleQrTap,
                    onLongClickQrPass = handleQrLongPress,
                )
            }

            composable<KlawdERoute.Profile> {
                val vm: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.factory(
                        scheduleRepository = appContainer.scheduleRepository,
                        preferences = appContainer.preferences,
                    ),
                )
                ProfileScreen(
                    viewModel = vm,
                    onOpenQrPass = handleQrTap,
                    onLongClickQrPass = handleQrLongPress,
                )
            }
        }

        FloatingDockBar(
            selectedTab = selectedTab,
            onSelectTab = { tab ->
                val destination: KlawdERoute = when (tab) {
                    DockTab.TODAY -> KlawdERoute.Today
                    DockTab.HOMEWORK -> KlawdERoute.Homework
                    DockTab.GRADES -> KlawdERoute.Grades
                    DockTab.PROFILE -> KlawdERoute.Profile
                }
                navController.navigate(destination) {
                    popUpTo<KlawdERoute.Today> { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        if (showQrPass) {
            MoskvenokQrPassDialog(
                profile = activeProfile,
                scheduleRepository = appContainer.scheduleRepository,
                preferences = appContainer.preferences,
                instantLaunchEnabled = prefs.instantLaunchMyId,
                onDismiss = { showQrPass = false },
            )
        }

        moskvenokSheetTab?.let { initialTab ->
            val hasBalance = campusSnapshot.balanceRub != null ||
                billingSynced ||
                (activeProfile?.moskvenokBalanceRub ?: 0) != 0
            com.example.feature.profile.components.MoskvenokSheet(
                balanceRub = campusSnapshot.balanceRub ?: activeProfile?.moskvenokBalanceRub ?: 0,
                balanceLoaded = hasBalance,
                transactions = campusSnapshot.transactions,
                menu = campusSnapshot.canteenMenu,
                initialTab = initialTab,
                isLoading = isCampusRefreshing,
                statusNote = campusSnapshot.statusNote,
                onRefresh = {
                    if (activeProfileId.isNotBlank()) {
                        rootScope.launch {
                            isCampusRefreshing = true
                            runCatching { appContainer.scheduleRepository.fetchCampusData(activeProfileId) }
                            isCampusRefreshing = false
                        }
                    }
                },
                onOpenQrPass = {
                    moskvenokSheetTab = null
                    showQrPass = true
                },
                onOpenLiveBrowser = { showCampusLiveBrowser = true },
                onDismiss = { moskvenokSheetTab = null },
            )
        }

        if (showCampusLiveBrowser && activeProfileId.isNotBlank()) {
            com.example.feature.profile.components.MoskvenokLiveBrowserSheet(
                profileId = activeProfileId,
                authToken = liveBrowserCreds.first,
                rawCookies = liveBrowserCreds.second,
                onCaptured = { bal, tx, menu ->
                    showCampusLiveBrowser = false
                    rootScope.launch {
                        appContainer.scheduleRepository.applyLiveWebCapture(activeProfileId, bal, tx, menu)
                    }
                },
                onDismiss = { showCampusLiveBrowser = false },
            )
        }
    }
}
