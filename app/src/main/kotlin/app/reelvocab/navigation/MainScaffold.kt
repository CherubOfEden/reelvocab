package app.reelvocab.navigation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.Player
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.reelvocab.BuildConfig
import app.reelvocab.R
import app.reelvocab.core.designsystem.guide.GuideTargetRegistry
import app.reelvocab.core.designsystem.guide.LocalGuideTargetRegistry
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.theme.glassBar
import app.reelvocab.core.data.bubble.BubbleSettings
import app.reelvocab.core.data.guide.GuideStep
import app.reelvocab.core.data.notifications.NotificationTarget
import app.reelvocab.core.data.notifications.notificationTarget
import app.reelvocab.core.data.shell.MenuDestination
import app.reelvocab.core.data.shell.MenuItemId
import app.reelvocab.feature.capture.CapturePreferences
import app.reelvocab.feature.capture.BubbleTileService
import app.reelvocab.feature.capture.CaptureSessionService
import app.reelvocab.feature.capture.WordCaptureMode
import app.reelvocab.feature.deck.DeckRoute
import app.reelvocab.feature.deck.DeckScreen
import app.reelvocab.feature.dictionary.DictionaryRoute
import app.reelvocab.feature.dictionary.DictionaryScreen
import app.reelvocab.feature.library.LibraryRoute
import app.reelvocab.feature.library.LibraryScreen
import app.reelvocab.feature.media.EditorRoute
import app.reelvocab.feature.media.MediaEditorScreen
import app.reelvocab.feature.media.MediaMiniPlayer
import app.reelvocab.feature.media.MediaRoute
import app.reelvocab.feature.media.MediaScreen
import app.reelvocab.feature.media.PlayerRoute
import app.reelvocab.feature.media.PlayerScreen
import app.reelvocab.feature.media.PlayerTrack
import app.reelvocab.feature.media.rememberPlaybackController
import app.reelvocab.feature.notes.NoteEditorRoute
import app.reelvocab.feature.notes.NoteEditorScreen
import app.reelvocab.feature.notes.NotesRoute
import app.reelvocab.feature.notes.NotesScreen
import app.reelvocab.feature.settings.CloudSettingsUi
import app.reelvocab.feature.settings.debug.DebugStatsRoute
import app.reelvocab.feature.settings.DiagRoute
import app.reelvocab.feature.settings.DiagScreen
import app.reelvocab.feature.settings.SettingsRoute
import app.reelvocab.feature.settings.debug.DebugStatsScreen
import app.reelvocab.feature.settings.SettingsScreen
import app.reelvocab.feature.settings.ThemeMode
import app.reelvocab.feature.settings.WordMode
import app.reelvocab.feature.today.ReviewRoute
import app.reelvocab.feature.today.ReviewScreen
import app.reelvocab.feature.today.TodayRoute
import app.reelvocab.feature.today.TodayScreen
import app.reelvocab.feature.today.TodayViewModel
import app.reelvocab.guide.GuideViewModel
import app.reelvocab.guide.SpotlightHost
import app.reelvocab.reminders.EnableDailyReminderResult
import app.reelvocab.reminders.ReminderPrefs
import app.reelvocab.reminders.ReminderTimeFormat
import app.reelvocab.reminders.ReminderScheduler
import app.reelvocab.reminders.enableDailyReminder
import app.reelvocab.ui.CloudSettingsState
import app.reelvocab.ui.CloudSettingsViewModel
import app.reelvocab.ui.DesignSystemGallery
import app.reelvocab.ui.DesignSystemRoute
import app.reelvocab.ui.DictionaryProbeRoute
import app.reelvocab.ui.DictionaryProbeScreen
import app.reelvocab.ui.InfoPageRoute
import app.reelvocab.ui.LicensesRoute
import app.reelvocab.ui.LicensesScreen
import app.reelvocab.ui.MenuDrawerContent
import app.reelvocab.ui.MenuInfoPage
import app.reelvocab.ui.NotificationCenterRoute
import app.reelvocab.ui.NotificationCenterScreen
import app.reelvocab.ui.NotificationCenterViewModel
import app.reelvocab.ui.ReminderDiagnosticsRoute
import app.reelvocab.ui.ReminderDiagnosticsScreen
import app.reelvocab.ui.RemindersRoute
import app.reelvocab.ui.RemindersScreen
import kotlin.reflect.KClass
import kotlin.reflect.typeOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private enum class ReelTab(
    val labelRes: Int,
    val icon: ImageVector,
    val route: Any,
    val routeClass: KClass<*>,
) {
    Home(R.string.tab_home, ReelIcons.House, TodayRoute, TodayRoute::class),
    Deck(R.string.tab_deck, ReelIcons.Layers, DeckRoute(), DeckRoute::class),
    Dictionary(R.string.tab_dictionary, ReelIcons.BookA, DictionaryRoute, DictionaryRoute::class),
    Library(R.string.tab_library, ReelIcons.Library, LibraryRoute, LibraryRoute::class),
    Notes(R.string.tab_notes, ReelIcons.NotebookPen, NotesRoute, NotesRoute::class),
}

private enum class PendingReminderSource {
    Home,
    Guide,
}

private object PlayerTrackListNavType : NavType<List<PlayerTrack>>(isNullableAllowed = false) {
    override val name: String = "List<PlayerTrack>"

    override fun put(bundle: Bundle, key: String, value: List<PlayerTrack>) {
        bundle.putString(key, Json.encodeToString<List<PlayerTrack>>(value))
    }

    override fun get(bundle: Bundle, key: String): List<PlayerTrack>? =
        bundle.getString(key)?.let { Json.decodeFromString<List<PlayerTrack>>(it) }

    override fun parseValue(value: String): List<PlayerTrack> =
        Json.decodeFromString<List<PlayerTrack>>(value)

    override fun serializeAsValue(value: List<PlayerTrack>): String =
        Uri.encode(Json.encodeToString<List<PlayerTrack>>(value))
}

@Composable
fun MainScaffold(
    modifier: Modifier = Modifier,
    themeMode: ThemeMode = ThemeMode.System,
    onThemeModeChange: ((ThemeMode) -> Unit)? = null,
    hapticsEnabled: Boolean = false,
    onHapticsEnabledChange: ((Boolean) -> Unit)? = null,
    reduceMotionEnabled: Boolean = false,
    onReduceMotionChange: ((Boolean) -> Unit)? = null,
    openReviewRequest: Boolean = false,
    onReviewRequestHandled: () -> Unit = {},
    openSettingsRequest: Boolean = false,
    onSettingsRequestHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val notificationViewModel: NotificationCenterViewModel = hiltViewModel()
    val notificationState by notificationViewModel.state.collectAsStateWithLifecycle()
    val guideViewModel: GuideViewModel = hiltViewModel()
    val guideState by guideViewModel.state.collectAsStateWithLifecycle()
    val guideTargets = remember { GuideTargetRegistry() }
    var reopenDrawerOnHome by rememberSaveable { mutableStateOf(false) }
    var showAlarmPicker by remember { mutableStateOf(false) }
    var wordMode by remember { mutableStateOf(CapturePreferences.wordCaptureMode(context)) }
    var cropOverlayEnabled by remember {
        mutableStateOf(CapturePreferences.showCropOverlay(context))
    }
    var cropStyle by remember {
        mutableStateOf(CapturePreferences.cropStyle(context))
    }
    var cropMaskEnabled by remember {
        mutableStateOf(CapturePreferences.cropMaskEnabled(context))
    }
    var bubbleSettings by remember { mutableStateOf(CapturePreferences.bubbleSettings(context)) }
    var remindersEnabled by remember { mutableStateOf(ReminderPrefs.isEnabled(context)) }
    var pendingReminderSource by remember { mutableStateOf<PendingReminderSource?>(null) }
    var retryReminderSource by remember { mutableStateOf<PendingReminderSource?>(null) }
    var guideReminderMessage by remember { mutableStateOf<String?>(null) }
    var guideReminderActionLabel by remember { mutableStateOf<String?>(null) }
    var guideReminderIntent by remember { mutableStateOf<Intent?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val appLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(appLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                remindersEnabled = ReminderPrefs.isEnabled(context)
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    suspend fun showHomeReminderDenied(
        message: String,
        actionLabel: String,
        settingsIntent: Intent?,
    ) {
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            val intent = settingsIntent ?: notificationSettingsIntent(context)
            runCatching { context.startActivity(intent) }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val source = pendingReminderSource
        pendingReminderSource = null
        if (source != null) {
            if (granted) {
                retryReminderSource = source
            } else {
                val message = context.getString(R.string.reminder_permission_denied)
                val actionLabel = context.getString(R.string.reminder_open_settings)
                when (source) {
                    PendingReminderSource.Home -> scope.launch {
                        showHomeReminderDenied(
                            message = message,
                            actionLabel = actionLabel,
                            settingsIntent = notificationSettingsIntent(context),
                        )
                    }
                    PendingReminderSource.Guide -> {
                        guideReminderMessage = message
                        guideReminderActionLabel = actionLabel
                        guideReminderIntent = notificationSettingsIntent(context)
                    }
                }
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(openReviewRequest) {
        if (openReviewRequest) {
            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
            navController.navigate(ReviewRoute) {
                launchSingleTop = true
            }
            onReviewRequestHandled()
        }
    }
    LaunchedEffect(openSettingsRequest) {
        if (openSettingsRequest) {
            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
            navController.navigate(SettingsRoute) {
                launchSingleTop = true
            }
            onSettingsRequestHandled()
        }
    }
    val selectedTab = ReelTab.entries.firstOrNull { tab ->
        tab.routeClass.qualifiedName?.let { name -> currentRoute?.contains(name) } == true
    } ?: ReelTab.Home

    val isHomeRoute = currentRoute?.contains(TodayRoute::class.qualifiedName ?: "") == true
    LaunchedEffect(currentRoute) {
        val decision = DrawerBackPolicy.onRouteShown(reopenDrawerOnHome, isHomeRoute)
        if (decision.reopenDrawer && !guideState.active) {
            drawerState.open()
        }
        if (decision.clearFlag) {
            reopenDrawerOnHome = false
        }
    }
    LaunchedEffect(guideState.active) {
        if (guideState.active && drawerState.isOpen) {
            drawerState.close()
        }
    }

    val isPlayerRoute = currentRoute?.contains(PlayerRoute::class.qualifiedName ?: "") == true
    val isEditorRoute = currentRoute?.contains(EditorRoute::class.qualifiedName ?: "") == true
    val isNoteEditorRoute = currentRoute?.contains(NoteEditorRoute::class.qualifiedName ?: "") == true
    val showMiniPlayer = currentRoute?.contains(PlayerRoute::class.qualifiedName ?: "") != true
    val pipActive by CaptureSessionService.runningFlow.collectAsStateWithLifecycle()
    LaunchedEffect(guideState.active, guideState.step, pipActive) {
        if (guideState.active && guideState.step == GuideStep.Bubble && pipActive) {
            guideViewModel.onBubbleTurnedOn()
        }
    }
    val playbackController = rememberPlaybackController()
    var nowPlayingUri by remember { mutableStateOf<String?>(null) }
    DisposableEffect(playbackController) {
        val ctrl = playbackController
        if (ctrl == null) {
            onDispose { }
        } else {
            fun update() {
                nowPlayingUri = ctrl.currentMediaItem?.localConfiguration?.uri?.toString()
            }
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    update()
                }
            }
            ctrl.addListener(listener)
            update()
            onDispose { ctrl.removeListener(listener) }
        }
    }
    val motion = ReelTheme.motion
    val tabRoutes = remember {
        ReelTab.entries.mapNotNull { it.routeClass.qualifiedName }
    }
    val tabSlidePx = with(LocalDensity.current) { motion.tabSlide.roundToPx() }
    var keepPlayerChromeHidden by remember { mutableStateOf(false) }
    LaunchedEffect(isPlayerRoute) {
        if (isPlayerRoute) {
            keepPlayerChromeHidden = true
        } else if (keepPlayerChromeHidden) {
            delay(motion.fastMs.toLong())
            keepPlayerChromeHidden = false
        }
    }
    val showBottomBar = !isPlayerRoute && !isEditorRoute && !isNoteEditorRoute && !keepPlayerChromeHidden
    val immersivePlayer = isPlayerRoute || keepPlayerChromeHidden || isNoteEditorRoute
    fun isTabRoute(route: String?): Boolean =
        tabRoutes.any { name -> route?.contains(name) == true }

    val startPip: () -> Unit = {
        if (Settings.canDrawOverlays(context)) {
            CaptureSessionService.startPill(context)
        } else {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }
    val enableHomeReminder: () -> Unit = {
        scope.launch {
            val outcome = runCatching { enableDailyReminder(context)() }.getOrNull()
            when (outcome) {
                EnableDailyReminderResult.Enabled -> {
                    remindersEnabled = true
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.home_reminder_enabled,
                            ReminderPrefs.timeLabel(context),
                        ),
                        actionLabel = context.getString(R.string.home_reminder_change),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                        navController.navigate(RemindersRoute)
                    }
                }
                EnableDailyReminderResult.NeedsPermission -> {
                    pendingReminderSource = PendingReminderSource.Home
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                is EnableDailyReminderResult.Denied -> {
                    showHomeReminderDenied(
                        message = outcome.message,
                        actionLabel = outcome.actionLabel,
                        settingsIntent = outcome.settingsIntent,
                    )
                }
                null -> {
                    showHomeReminderDenied(
                        message = context.getString(R.string.reminder_enable_failed),
                        actionLabel = context.getString(R.string.reminder_open_settings),
                        settingsIntent = notificationSettingsIntent(context),
                    )
                }
            }
        }
    }
    val enableGuideReminder: () -> Unit = {
        scope.launch {
            val outcome = runCatching { enableDailyReminder(context)() }.getOrNull()
            when (outcome) {
                EnableDailyReminderResult.Enabled -> {
                    guideReminderMessage = null
                    guideReminderActionLabel = null
                    guideReminderIntent = null
                    guideViewModel.onRemindersHandled()
                }
                EnableDailyReminderResult.NeedsPermission -> {
                    pendingReminderSource = PendingReminderSource.Guide
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                is EnableDailyReminderResult.Denied -> {
                    guideReminderMessage = outcome.message
                    guideReminderActionLabel = outcome.actionLabel
                    guideReminderIntent = outcome.settingsIntent
                }
                null -> {
                    guideReminderMessage = context.getString(R.string.reminder_enable_failed)
                    guideReminderActionLabel = context.getString(R.string.reminder_open_settings)
                    guideReminderIntent = notificationSettingsIntent(context)
                }
            }
        }
    }

    LaunchedEffect(retryReminderSource) {
        when (val source = retryReminderSource) {
            PendingReminderSource.Home -> {
                retryReminderSource = null
                enableHomeReminder()
            }
            PendingReminderSource.Guide -> {
                retryReminderSource = null
                enableGuideReminder()
            }
            null -> Unit
        }
    }
    LaunchedEffect(guideState.active) {
        if (!guideState.active) {
            guideReminderMessage = null
            guideReminderActionLabel = null
            guideReminderIntent = null
        }
    }

    CompositionLocalProvider(LocalGuideTargetRegistry provides guideTargets) {
        Box(modifier = modifier.fillMaxSize()) {
            ModalNavigationDrawer(
        modifier = Modifier.fillMaxSize(),
        drawerState = drawerState,
        gesturesEnabled = showBottomBar && selectedTab == ReelTab.Home && !guideState.active,
        drawerContent = {
            ModalDrawerSheet(
                drawerState = drawerState,
                drawerContainerColor = ReelTheme.colors.elevated,
                drawerContentColor = ReelTheme.colors.textPrimary,
                drawerTonalElevation = 0.dp,
            ) {
                MenuDrawerContent(
                    onItemClick = { item ->
                        scope.launch { drawerState.close() }
                        if (item.destination == MenuDestination.Notes) {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                        } else {
                            reopenDrawerOnHome = DrawerBackPolicy.onDrawerEntryClicked()
                        }
                        when (item.destination) {
                            MenuDestination.InfoPage,
                            MenuDestination.Guide,
                            MenuDestination.Games -> navController.navigate(InfoPageRoute(item.id.name))
                            MenuDestination.Notes ->
                                navController.navigateTab(ReelTab.Notes, currentRoute)
                            MenuDestination.Reminders ->
                                navController.navigate(RemindersRoute)
                            MenuDestination.Settings -> navController.navigate(SettingsRoute)
                        }
                    },
                )
            }
        },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = if (immersivePlayer) {
                WindowInsets(0, 0, 0, 0)
            } else {
                ScaffoldDefaults.contentWindowInsets
            },
            bottomBar = {
                Column {
                    if (showMiniPlayer) {
                        MediaMiniPlayer(
                            controller = playbackController,
                            onOpen = { route ->
                                reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                navController.navigate(route)
                            },
                        )
                    }
                    if (showBottomBar) {
                        ReelBottomBar(
                            selectedTab = selectedTab,
                            onSelect = { tab ->
                                reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                navController.navigateTab(tab, currentRoute)
                            },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = TodayRoute,
                modifier = Modifier.padding(innerPadding),
                enterTransition = {
                    val bothTabs = isTabRoute(initialState.destination.route) &&
                        isTabRoute(targetState.destination.route)
                    when {
                        motion.standardMs == 0 -> EnterTransition.None
                        bothTabs -> fadeIn(
                            tween(motion.tabMs, easing = motion.standardEasing),
                        ) + slideInVertically(
                            animationSpec = tween(
                                motion.tabMs,
                                easing = motion.standardEasing,
                            ),
                            initialOffsetY = { tabSlidePx },
                        )
                        else -> fadeIn(
                            tween(motion.pushEnterMs, easing = motion.standardEasing),
                        ) + scaleIn(
                            animationSpec = tween(
                                motion.pushEnterMs,
                                easing = motion.standardEasing,
                            ),
                            initialScale = motion.pushScaleFrom,
                        )
                    }
                },
                exitTransition = {
                    val bothTabs = isTabRoute(initialState.destination.route) &&
                        isTabRoute(targetState.destination.route)
                    when {
                        motion.standardMs == 0 -> ExitTransition.None
                        bothTabs -> fadeOut(
                            tween(motion.tabMs, easing = motion.standardEasing),
                        ) + slideOutVertically(
                            animationSpec = tween(
                                motion.tabMs,
                                easing = motion.standardEasing,
                            ),
                            targetOffsetY = { -tabSlidePx },
                        )
                        else -> fadeOut(
                            tween(motion.pushExitMs, easing = motion.standardEasing),
                        )
                    }
                },
                popEnterTransition = {
                    val bothTabs = isTabRoute(initialState.destination.route) &&
                        isTabRoute(targetState.destination.route)
                    when {
                        motion.standardMs == 0 -> EnterTransition.None
                        bothTabs -> fadeIn(
                            tween(motion.tabMs, easing = motion.standardEasing),
                        ) + slideInVertically(
                            animationSpec = tween(
                                motion.tabMs,
                                easing = motion.standardEasing,
                            ),
                            initialOffsetY = { tabSlidePx },
                        )
                        else -> fadeIn(
                            tween(motion.pushEnterMs, easing = motion.standardEasing),
                        ) + scaleIn(
                            animationSpec = tween(
                                motion.pushEnterMs,
                                easing = motion.standardEasing,
                            ),
                            initialScale = motion.pushScaleFrom,
                        )
                    }
                },
                popExitTransition = {
                    val bothTabs = isTabRoute(initialState.destination.route) &&
                        isTabRoute(targetState.destination.route)
                    when {
                        motion.standardMs == 0 -> ExitTransition.None
                        bothTabs -> fadeOut(
                            tween(motion.tabMs, easing = motion.standardEasing),
                        ) + slideOutVertically(
                            animationSpec = tween(
                                motion.tabMs,
                                easing = motion.standardEasing,
                            ),
                            targetOffsetY = { -tabSlidePx },
                        )
                        else -> fadeOut(
                            tween(motion.pushExitMs, easing = motion.standardEasing),
                        )
                    }
                },
            ) {
                composable<TodayRoute> {
                    val todayViewModel: TodayViewModel = hiltViewModel()
                    val todayState by todayViewModel.state.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) {
                        todayViewModel.refresh()
                    }
                    LaunchedEffect(remindersEnabled) {
                        todayViewModel.setRemindersEnabled(remindersEnabled)
                    }
                    TodayScreen(
                        state = todayState,
                        pipActive = pipActive,
                        onTogglePip = {
                            if (pipActive) {
                                CaptureSessionService.stop(context)
                            } else {
                                startPip()
                            }
                        },
                        onOpenAlarm = { showAlarmPicker = true },
                        onOpenSettings = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(SettingsRoute)
                        },
                        onOpenDeck = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigateTab(ReelTab.Deck, currentRoute)
                        },
                        onStartReview = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(ReviewRoute)
                        },
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onOpenNotifications = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(NotificationCenterRoute)
                        },
                        remindersEnabled = remindersEnabled,
                        onEnableReminders = enableHomeReminder,
                        onDismissReminderPrompt = todayViewModel::dismissReminderPrompt,
                        unreadCount = notificationState.unreadCount,
                        onExploreWord = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(DictionaryRoute)
                        },
                    )
                }

                composable<ReviewRoute> {
                    ReviewScreen(onBack = { navController.popBackStack() })
                }

                composable<NotificationCenterRoute> {
                    NotificationCenterScreen(
                        state = notificationState,
                        onBack = { navController.popBackStack() },
                        onMarkAllRead = notificationViewModel::markAllRead,
                        onDelete = notificationViewModel::delete,
                        onClearAll = notificationViewModel::clearAll,
                        onUndo = notificationViewModel::undo,
                        onUndoDismissed = notificationViewModel::dismissUndo,
                        onItemClick = { item ->
                            notificationViewModel.markRead(item.id)
                            when (notificationTarget(item.deepLink)) {
                                NotificationTarget.Review -> {
                                    reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                    navController.navigate(ReviewRoute)
                                }
                                NotificationTarget.Reminders -> {
                                    reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                    navController.navigate(RemindersRoute)
                                }
                                NotificationTarget.Settings -> {
                                    reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                    navController.navigate(SettingsRoute)
                                }
                                NotificationTarget.None -> Unit
                            }
                        },
                        onAddSampleNotification = if (BuildConfig.DEBUG) {
                            { notificationViewModel.addSample() }
                        } else {
                            null
                        },
                    )
                }

                composable<DeckRoute> { entry ->
                    val route = entry.toRoute<DeckRoute>()
                    DeckScreen(
                        initialFilter = route.filter,
                        onOpenLibrary = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigateTab(ReelTab.Library, currentRoute)
                        },
                    )
                }

                composable<DictionaryRoute> {
                    DictionaryScreen()
                }

                composable<LibraryRoute> {
                    LibraryScreen(
                        onOpenDeck = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigateTab(ReelTab.Deck, currentRoute)
                        },
                        onEdit = { uri, title, kind ->
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(
                                EditorRoute(uri = uri, title = title, kind = kind),
                            )
                        },
                        onPlayMedia = { playerRoute ->
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(playerRoute)
                        },
                        nowPlayingUri = nowPlayingUri,
                    )
                }

                composable<EditorRoute> { entry ->
                    val route = entry.toRoute<EditorRoute>()
                    MediaEditorScreen(
                        route = route,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }

                /*
                composable<Editor2Route> { entry ->
                    val route = entry.toRoute<Editor2Route>()
                    Editor2Screen(
                        onBack = { navController.popBackStack() },
                        uri = route.uri,
                        contentW = route.width,
                        contentH = route.height,
                    )
                }
                */

                composable<NotesRoute> {
                    NotesScreen(
                        onEdit = { id -> navController.navigate(NoteEditorRoute(id)) }
                    )
                }

                composable<NoteEditorRoute> { entry ->
                    val route = entry.toRoute<NoteEditorRoute>()
                    NoteEditorScreen(
                        noteId = route.noteId,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable<MediaRoute> {
                    MediaScreen(
                        onPlay = { playerRoute ->
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(playerRoute)
                        },
                        onEdit = { uri, title, kind ->
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(
                                EditorRoute(uri = uri, title = title, kind = kind),
                            )
                        },
                        nowPlayingUri = nowPlayingUri,
                    )
                }

                composable<PlayerRoute>(
                    typeMap = mapOf(typeOf<List<PlayerTrack>>() to PlayerTrackListNavType),
                ) { entry ->
                    val route = entry.toRoute<PlayerRoute>()
                    PlayerScreen(
                        route = route,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable<RemindersRoute> {
                    RemindersScreen(
                        onBack = { navController.popBackStack() },
                        onOpenReminderDiagnostics = if (BuildConfig.DEBUG) {
                            { navController.navigate(ReminderDiagnosticsRoute) }
                        } else {
                            null
                        },
                    )
                }

                composable<SettingsRoute> {
                    val cloudViewModel: CloudSettingsViewModel = hiltViewModel()
                    val cloudState by cloudViewModel.state.collectAsStateWithLifecycle()
                    var reminderEnabled by remember {
                        mutableStateOf(ReminderPrefs.isEnabled(context))
                    }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                reminderEnabled = ReminderPrefs.isEnabled(context)
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    SettingsScreen(
                        onOpenLicenses = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(LicensesRoute)
                        },
                        onOpenDesignSystem = if (BuildConfig.DEBUG) {
                            {
                                reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                navController.navigate(DesignSystemRoute)
                            }
                        } else {
                            null
                        },
                        onOpenDictionaryProbe = if (BuildConfig.DEBUG) {
                            {
                                reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                navController.navigate(DictionaryProbeRoute)
                            }
                        } else {
                            null
                        },
                        onOpenDiag = if (BuildConfig.DEBUG) {
                            {
                                reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                navController.navigate(DiagRoute)
                            }
                        } else {
                            null
                        },
                        onOpenDebugStats = if (BuildConfig.DEBUG) {
                            {
                                reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                                navController.navigate(DebugStatsRoute)
                            }
                        } else {
                            null
                        },
                        onEnableFloatingCapture = startPip,
                        wordMode = wordMode.toSettingsMode(),
                        onWordModeChange = { mode ->
                            val captureMode = mode.toCaptureMode()
                            CapturePreferences.setWordCaptureMode(context, captureMode)
                            wordMode = captureMode
                        },
                        cropOverlayEnabled = cropOverlayEnabled,
                        onToggleCropOverlay = {
                            val enabled = !cropOverlayEnabled
                            CapturePreferences.setShowCropOverlay(context, enabled)
                            cropOverlayEnabled = enabled
                        },
                        cropStyle = cropStyle,
                        onCropStyleChange = { style ->
                            CapturePreferences.setCropStyle(context, style)
                            cropStyle = style
                        },
                        cropMaskEnabled = cropMaskEnabled,
                        onToggleCropMask = {
                            val enabled = !cropMaskEnabled
                            CapturePreferences.setCropMaskEnabled(context, enabled)
                            cropMaskEnabled = enabled
                        },
                        overlayAvailable = Settings.canDrawOverlays(context),
                        onOpenOverlaySettings = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            }
                        },
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        hapticsEnabled = hapticsEnabled,
                        onHapticsEnabledChange = onHapticsEnabledChange,
                        reduceMotionEnabled = reduceMotionEnabled,
                        onReduceMotionChange = onReduceMotionChange,
                        reminderEnabled = reminderEnabled,
                        onOpenReminders = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigate(RemindersRoute)
                        },
                        appVersion = BuildConfig.VERSION_NAME,
                        appVersionConfig = BuildConfig.VERSION_CONFIG,
                        appBuildSha = BuildConfig.BUILD_SHA.take(7),
                        cloud = CloudSettingsUi(enabled = cloudState.enabled),
                        onCloudChange = { ui ->
                            cloudViewModel.save(CloudSettingsState(enabled = ui.enabled))
                        },
                        bubbleSettings = bubbleSettings,
                        onBubbleSettingsChange = { settings ->
                            CapturePreferences.setBubbleSettings(context, settings)
                            bubbleSettings = settings
                        },
                        onRequestAddTile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            { BubbleTileService.requestAddTile(context) }
                        } else {
                            null
                        },
                    )
                }

                composable<DiagRoute> {
                    DiagScreen(onBack = { navController.popBackStack() })
                }

                if (BuildConfig.DEBUG) {
                    composable<DebugStatsRoute> {
                        DebugStatsScreen()
                    }
                    composable<ReminderDiagnosticsRoute> {
                        ReminderDiagnosticsScreen()
                    }
                }

                composable<LicensesRoute> {
                    LicensesScreen(onBack = { navController.popBackStack() })
                }

                composable<InfoPageRoute> { entry ->
                    val route = entry.toRoute<InfoPageRoute>()
                    val menuId = MenuItemId.entries.firstOrNull { it.name == route.page }
                        ?: MenuItemId.Overview
                    MenuInfoPage(
                        menuId = menuId,
                        onBack = { navController.popBackStack() },
                        onStartGuide = {
                            reopenDrawerOnHome = DrawerBackPolicy.onOtherNavigation()
                            navController.navigateTab(ReelTab.Home, currentRoute)
                            guideViewModel.startGuide()
                        },
                        onResetGuideState = if (BuildConfig.DEBUG) {
                            { guideViewModel.resetGuideState() }
                        } else {
                            null
                        },
                    )
                }

                if (BuildConfig.DEBUG) {
                    composable<DesignSystemRoute> {
                        DesignSystemGallery(onBack = { navController.popBackStack() })
                    }
                    composable<DictionaryProbeRoute> {
                        DictionaryProbeScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
            }
            SpotlightHost(
                state = guideState,
                targetRegistry = guideTargets,
                onNext = guideViewModel::next,
                onSkip = guideViewModel::skip,
                onEnableReminder = enableGuideReminder,
                onRemindersDismiss = {
                    guideReminderMessage = null
                    guideReminderActionLabel = null
                    guideReminderIntent = null
                    guideViewModel.onRemindersHandled()
                },
                reminderMessage = guideReminderMessage,
                reminderActionLabel = guideReminderActionLabel,
                onOpenReminderSettings = {
                    val intent = guideReminderIntent ?: notificationSettingsIntent(context)
                    runCatching { context.startActivity(intent) }
                },
            )
        }
    }

    if (showAlarmPicker) {
        QuickAlarmDialog(
            initialHour = ReminderPrefs.hour(context),
            initialMinute = ReminderPrefs.minute(context),
            initialIs24Hour = ReminderPrefs.is24Hour(context),
            onConfirm = { hour, minute, is24Hour ->
                ReminderPrefs.setTime(context, hour, minute)
                ReminderPrefs.setTimeFormat(
                    context,
                    if (is24Hour) {
                        ReminderTimeFormat.TwentyFourHour
                    } else {
                        ReminderTimeFormat.TwelveHour
                    },
                )
                ReminderPrefs.setEnabled(context, true)
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                ReminderScheduler.schedule(context)
                showAlarmPicker = false
            },
            onDismiss = { showAlarmPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAlarmDialog(
    initialHour: Int,
    initialMinute: Int,
    initialIs24Hour: Boolean,
    onConfirm: (Int, Int, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var is24Hour by remember { mutableStateOf(initialIs24Hour) }
    var hour by remember { mutableIntStateOf(initialHour) }
    var minute by remember { mutableIntStateOf(initialMinute) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.quick_alarm_title),
                style = ReelTheme.type.titleM,
            )
        },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                    TextButton(onClick = { is24Hour = false }) {
                        Text(
                            text = stringResource(R.string.quick_alarm_format_12),
                            style = ReelTheme.type.label,
                            color = if (!is24Hour) colors.accent else colors.textSecondary,
                        )
                    }
                    TextButton(onClick = { is24Hour = true }) {
                        Text(
                            text = stringResource(R.string.quick_alarm_format_24),
                            style = ReelTheme.type.label,
                            color = if (is24Hour) colors.accent else colors.textSecondary,
                        )
                    }
                }
                key(is24Hour) {
                    val picker = rememberTimePickerState(
                        initialHour = hour,
                        initialMinute = minute,
                        is24Hour = is24Hour,
                    )
                    LaunchedEffect(picker.hour, picker.minute) {
                        hour = picker.hour
                        minute = picker.minute
                    }
                    TimePicker(state = picker)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour, minute, is24Hour) }) {
                Text(
                    text = stringResource(R.string.quick_alarm_save),
                    style = ReelTheme.type.label,
                    color = colors.accent,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.quick_alarm_cancel),
                    style = ReelTheme.type.label,
                    color = colors.textSecondary,
                )
            }
        },
    )
}

@Composable
private fun ReelBottomBar(
    selectedTab: ReelTab,
    onSelect: (ReelTab) -> Unit,
) {
    val colors = ReelTheme.colors
    val haptics = ReelTheme.haptics
    Column(modifier = Modifier.glassBar(colors.isDark)) {
        NavigationBar(
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            tonalElevation = 0.dp,
        ) {
            ReelTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = selectedTab == tab,
                    onClick = {
                        haptics.tick()
                        onSelect(tab)
                    },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(tab.labelRes),
                            style = ReelTheme.type.navLabel,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.accent,
                        selectedTextColor = colors.accent,
                        indicatorColor = colors.navIndicator,
                        unselectedIconColor = colors.textTertiary,
                        unselectedTextColor = colors.textTertiary,
                    ),
                )
            }
        }
    }
}

private fun NavController.navigateTab(tab: ReelTab, currentRoute: String?) {
    val onTopLevelDestination = ReelTab.entries.any { candidate ->
        candidate.routeClass.qualifiedName?.let { name -> currentRoute?.contains(name) } == true
    }
    if (!onTopLevelDestination) {
        popBackStack(graph.findStartDestination().id, inclusive = false)
    }
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) {
            inclusive = false
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private fun notificationSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun WordCaptureMode.toSettingsMode(): WordMode = when (this) {
    WordCaptureMode.Ask -> WordMode.Ask
    WordCaptureMode.SmartCopy -> WordMode.SmartCopy
    WordCaptureMode.SmartOk -> WordMode.SmartOk
    WordCaptureMode.GuidedLines -> WordMode.GuidedLines
    WordCaptureMode.QuickWords -> WordMode.QuickWords
}

private fun WordMode.toCaptureMode(): WordCaptureMode = when (this) {
    WordMode.Ask -> WordCaptureMode.Ask
    WordMode.SmartCopy -> WordCaptureMode.SmartCopy
    WordMode.SmartOk -> WordCaptureMode.SmartOk
    WordMode.GuidedLines -> WordCaptureMode.GuidedLines
    WordMode.QuickWords -> WordCaptureMode.QuickWords
}
