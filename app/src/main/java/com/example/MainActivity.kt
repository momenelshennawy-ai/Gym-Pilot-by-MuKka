package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.GymPilotSeedData
import com.example.export.AiReportExportResult
import com.example.pdf.PdfExportResult
import com.example.ui.GymPilotViewModel
import com.example.ui.components.BrandSplashScreen
import com.example.ui.screens.ChooseDayScreen
import com.example.ui.screens.DayOverviewScreen
import com.example.ui.screens.ExerciseDetailScreen
import com.example.ui.screens.HistoryProgressScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlankFinisherScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SuperSetExecutionScreen
import com.example.ui.screens.SupersetRestCardioScreen
import com.example.ui.screens.WorkoutSummaryScreen
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.GymPilotTheme
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private object Routes {
    const val HOME = "home"
    const val DAYS = "days"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val DAY_OVERVIEW = "day_overview/{dayId}/{sessionId}"
    const val SUPERSET = "superset/{sessionId}/{groupId}?slot={slot}"
    const val EXERCISE_DETAIL = "exercise_detail/{sessionId}/{exerciseId}"
    const val REST_CARDIO = "rest_cardio/{sessionId}/{groupId}"
    const val PLANK_GATE = "plank_gate/{sessionId}"
    const val SUMMARY = "session_summary/{sessionId}"

    fun dayOverview(dayId: String, sessionId: String) = "day_overview/$dayId/$sessionId"
    fun superset(sessionId: String, groupId: String, initialSlot: Int = 0) = "superset/$sessionId/$groupId?slot=$initialSlot"
    fun exerciseDetail(sessionId: String, exerciseId: String) = "exercise_detail/$sessionId/$exerciseId"
    fun restCardio(sessionId: String, groupId: String) = "rest_cardio/$sessionId/$groupId"
    fun plankGate(sessionId: String) = "plank_gate/$sessionId"
    fun summary(sessionId: String) = "session_summary/$sessionId"
}

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val viewModel: GymPilotViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            GymPilotApp(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

@Composable
private fun GymPilotApp(viewModel: GymPilotViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefillInfo by viewModel.prefillInfo.collectAsStateWithLifecycle()
    val restTimer by viewModel.restTimer.collectAsStateWithLifecycle()
    val plankTimer by viewModel.plankTimer.collectAsStateWithLifecycle()
    val betweenSetPlankTimer by viewModel.betweenSetPlankTimer.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val undoSnapshot by viewModel.undoSnapshot.collectAsStateWithLifecycle()
    val isExportingAiReport by viewModel.isExportingAiReport.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1100L)
        showSplash = false
    }

    val isArabic = uiState.settings.languageCode == "ar"
    val baseContext = LocalContext.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val backPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val localizedContext = remember(baseContext, uiState.settings.languageCode) {
        createLocalizedContext(baseContext, uiState.settings.languageCode)
    }
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    var pendingPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPdfName by remember { mutableStateOf("pilot_by_mukka_report.pdf") }

    val pdfSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingPdfBytes
        pendingPdfBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        baseContext.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        } ?: error("Unable to open PDF output stream")
                    }
                }
                viewModel.showMessage(
                    result.fold(
                        onSuccess = { "PDF saved: $pendingPdfName" },
                        onFailure = { "PDF save failed: ${it.message}" }
                    )
                )
            }
        }
    }

    fun handlePdfExportResult(result: PdfExportResult) {
        if (!result.success && result.pdfBytes != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            pendingPdfBytes = result.pdfBytes
            pendingPdfName = result.fileName
            pdfSafLauncher.launch(result.fileName)
        } else {
            viewModel.showMessage(result.message)
        }
    }

    var pendingJpegBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingJpegName by remember { mutableStateOf("GymPilot_AI_Report.jpg") }

    val jpegSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri ->
        val bytes = pendingJpegBytes
        pendingJpegBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        baseContext.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                            out.flush()
                        } ?: error("Unable to open JPEG output stream")
                    }
                }
                viewModel.showMessage(
                    result.fold(
                        onSuccess = { "AI Report saved: $pendingJpegName" },
                        onFailure = { "AI Report save failed: ${it.message}" }
                    )
                )
            }
        }
    }

    fun handleAiReportExportResult(result: AiReportExportResult) {
        if (result.needsSafFallback && result.jpegBytes != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            pendingJpegBytes = result.jpegBytes
            pendingJpegName = result.fileName
            jpegSafLauncher.launch(result.fileName)
        } else {
            viewModel.showMessage(result.message)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = viewModel.generateExportJson()
                    withContext(Dispatchers.IO) {
                        baseContext.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }
                viewModel.showMessage(
                    result.fold(
                        onSuccess = { "Backup exported as JSON." },
                        onFailure = { "Export failed: ${it.message}" }
                    )
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val textResult = runCatching {
                    withContext(Dispatchers.IO) {
                        baseContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Unable to read selected file")
                    }
                }
                textResult.fold(
                    onSuccess = { json -> viewModel.importBackupJson(json) },
                    onFailure = { viewModel.showMessage("Import failed: ${it.message}") }
                )
            }
        }
    }

    LaunchedEffect(snackbarMessage, undoSnapshot) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        val hasUndo = undoSnapshot != null && msg.contains("deleted", ignoreCase = true)
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (hasUndo) "Undo" else null,
            duration = if (hasUndo) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && hasUndo) {
            viewModel.undoDeleteSession()
        } else if (hasUndo) {
            viewModel.clearUndoSnapshot()
        }
        viewModel.clearSnackbar()
    }

    // Minimal thin-line outlined icons for Stealth Luxury bottom bar
    val topLevelTabs = listOf(
        TopLevelTab(Routes.HOME, R.string.nav_home, Icons.Outlined.Home, "nav_home"),
        TopLevelTab(Routes.DAYS, R.string.nav_days, Icons.Outlined.FitnessCenter, "nav_days"),
        TopLevelTab(Routes.HISTORY, R.string.nav_history, Icons.Outlined.BarChart, "nav_history"),
        TopLevelTab(Routes.SETTINGS, R.string.nav_settings, Icons.Outlined.Settings, "nav_settings")
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in setOf(Routes.HOME, Routes.DAYS, Routes.HISTORY, Routes.SETTINGS)

    val providedValues = buildList {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedContext.resources.configuration)
        add(LocalLayoutDirection provides layoutDirection)
        activityResultRegistryOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        backPressedDispatcherOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }

    CompositionLocalProvider(*providedValues.toTypedArray()) {
        GymPilotTheme(
            highContrastOutlines = uiState.settings.highContrastMode,
            isArabic = isArabic
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CharcoalBg)
            ) {
                val useRail = maxWidth >= 700.dp && showTopLevelNav

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = CharcoalBg,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            topLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(Routes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ElectricLime,
                                        selectedTextColor = ElectricLime,
                                        indicatorColor = ElectricLimeDim,
                                        unselectedIconColor = MutedSlate,
                                        unselectedTextColor = MutedSlate
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = CharcoalBg,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = {
                            SnackbarHost(hostState = snackbarHostState) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = SlateSurface,
                                    contentColor = PureWhite,
                                    actionColor = ElectricLime
                                )
                            }
                        },
                        bottomBar = {
                            if (showTopLevelNav && !useRail) {
                                Column(modifier = Modifier.background(CharcoalBg)) {
                                    HorizontalDivider(thickness = 1.dp, color = HairlineBorder)
                                    NavigationBar(
                                        containerColor = CharcoalBg,
                                        tonalElevation = 0.dp
                                    ) {
                                        topLevelTabs.forEach { tab ->
                                            val selected = currentRoute == tab.route
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    navController.navigate(tab.route) {
                                                        popUpTo(Routes.HOME) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                icon = {
                                                    Icon(
                                                        imageVector = tab.icon,
                                                        contentDescription = stringResource(tab.labelRes)
                                                    )
                                                },
                                                label = { Text(stringResource(tab.labelRes)) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = ElectricLime,
                                                    selectedTextColor = ElectricLime,
                                                    indicatorColor = Color.Transparent,
                                                    unselectedIconColor = MutedSlate,
                                                    unselectedTextColor = MutedSlate
                                                ),
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = Routes.HOME
                            ) {
                                composable(Routes.HOME) {
                                    HomeScreen(
                                        uiState = uiState,
                                        onStartOrResumeDay = { dayId ->
                                            viewModel.startOrResumeDay(dayId) { sessionId ->
                                                navController.navigate(Routes.dayOverview(dayId, sessionId))
                                            }
                                        },
                                        onOpenDaysTab = {
                                            navController.navigate(Routes.DAYS) {
                                                popUpTo(Routes.HOME) { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenProgressTab = {
                                            navController.navigate(Routes.HISTORY) {
                                                popUpTo(Routes.HOME) { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenSessionSummary = { sessionId ->
                                            navController.navigate(Routes.summary(sessionId))
                                        }
                                    )
                                }

                                composable(Routes.DAYS) {
                                    ChooseDayScreen(
                                        uiState = uiState,
                                        onSelectDay = { dayId ->
                                            viewModel.startOrResumeDay(dayId) { sessionId ->
                                                navController.navigate(Routes.dayOverview(dayId, sessionId))
                                            }
                                        }
                                    )
                                }

                                composable(Routes.HISTORY) {
                                    HistoryProgressScreen(
                                        uiState = uiState,
                                        onOpenSession = { sessionId ->
                                            navController.navigate(Routes.summary(sessionId))
                                        },
                                        onDeleteSession = { sessionId ->
                                            viewModel.deleteSessionWithUndo(sessionId)
                                        },
                                        onExportJson = {
                                            exportLauncher.launch("gym_pilot_by_mukka_backup.json")
                                        },
                                        onImportJson = {
                                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        onExportMonthlyPdf = { year, monthZeroIndexed ->
                                            scope.launch {
                                                handlePdfExportResult(
                                                    viewModel.exportMonthlyPdf(year, monthZeroIndexed)
                                                )
                                            }
                                        },
                                        onExportQuarterlyPdf = { quarter ->
                                            scope.launch {
                                                handlePdfExportResult(
                                                    viewModel.exportQuarterlyPdf(quarter)
                                                )
                                            }
                                        },
                                        isExportingAiReport = isExportingAiReport,
                                        onExportAiReport = { targetSessionId ->
                                            scope.launch {
                                                handleAiReportExportResult(
                                                    viewModel.exportAiReportJpeg(targetSessionId)
                                                )
                                            }
                                        }
                                    )
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        uiState = uiState,
                                        onSetUnit = viewModel::setDefaultUnit,
                                        onSetSound = viewModel::setSoundEnabled,
                                        onSetVibration = viewModel::setVibrationEnabled,
                                        onSetNotifications = viewModel::setNotificationsEnabled,
                                        onSetHighContrast = viewModel::setHighContrastMode,
                                        onSetPlankWeekOverride = viewModel::setPlankWeekOverride,
                                        onSetRestDuration = viewModel::setRestDurationSeconds,
                                        onSetBetweenSetPlankSeconds = viewModel::setBetweenSetPlankSeconds,
                                        onSetLanguage = viewModel::setLanguageCode,
                                        onUpdateExercise = viewModel::updateExercise,
                                        onExportJson = {
                                            exportLauncher.launch("gym_pilot_by_mukka_backup.json")
                                        },
                                        onImportJson = {
                                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        onShowMessage = viewModel::showMessage
                                    )
                                }

                                composable(
                                    route = Routes.DAY_OVERVIEW,
                                    arguments = listOf(
                                        navArgument("dayId") { type = NavType.StringType },
                                        navArgument("sessionId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val dayId = entry.arguments?.getString("dayId") ?: "day1"
                                    val sessionId = entry.arguments?.getString("sessionId") ?: ""
                                    DayOverviewScreen(
                                        dayId = dayId,
                                        sessionId = sessionId,
                                        uiState = uiState,
                                        onBack = { navController.popBackStack() },
                                        onOpenExercise = { exId ->
                                            viewModel.resetBetweenSetPlank()
                                            navController.navigate(Routes.exerciseDetail(sessionId, exId))
                                        },
                                        onOpenSuperset = { groupId, initialSlot ->
                                            viewModel.resetBetweenSetPlank()
                                            navController.navigate(Routes.superset(sessionId, groupId, initialSlot))
                                        },
                                        onOpenRestCardio = { groupId ->
                                            viewModel.resetRestTimer()
                                            navController.navigate(Routes.restCardio(sessionId, groupId))
                                        },
                                        onOpenPlankGate = {
                                            viewModel.restartPlankTimer()
                                            navController.navigate(Routes.plankGate(sessionId))
                                        },
                                        onSaveGroups = { updatedGroups ->
                                            viewModel.saveDayGroups(dayId, updatedGroups)
                                        },
                                        onResetGroups = {
                                            viewModel.resetDayGroups(dayId)
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.SUPERSET,
                                    arguments = listOf(
                                        navArgument("sessionId") { type = NavType.StringType },
                                        navArgument("groupId") { type = NavType.StringType },
                                        navArgument("slot") {
                                            type = NavType.IntType
                                            defaultValue = 0
                                        }
                                    )
                                ) { entry ->
                                    val sessionId = entry.arguments?.getString("sessionId") ?: ""
                                    val groupId = entry.arguments?.getString("groupId") ?: ""
                                    val initialSlot = entry.arguments?.getInt("slot") ?: 0
                                    val session = uiState.sessions.firstOrNull { it.id == sessionId }
                                    val dayGroups = session?.let { uiState.groupsForDay(it.dayId) }.orEmpty()
                                    val hasMoreGroupsAfterThis = dayGroups.any {
                                        it.id != groupId && !uiState.isGroupCompleteInSession(sessionId, it)
                                    }

                                    SuperSetExecutionScreen(
                                        sessionId = sessionId,
                                        groupId = groupId,
                                        initialSlot = initialSlot,
                                        uiState = uiState,
                                        restTimer = restTimer,
                                        betweenSetPlankTimer = betweenSetPlankTimer,
                                        hasMoreGroupsAfterThis = hasMoreGroupsAfterThis,
                                        onPrepareRounds = {
                                            viewModel.prepareSupersetRounds(sessionId, groupId)
                                        },
                                        onAddRound = {
                                            viewModel.addRoundToSuperset(sessionId, groupId)
                                        },
                                        onRemoveLastRound = {
                                            viewModel.removeLastRoundFromSuperset(sessionId, groupId)
                                        },
                                        onSaveSet = { setLog ->
                                            viewModel.saveSetLog(setLog, propagateDefaultToNext = true)
                                        },
                                        onMarkSetSkipped = viewModel::markSetSkipped,
                                        onStartBetweenSetPlank = { exerciseId, afterSet, durationSec ->
                                            viewModel.startBetweenSetPlank(sessionId, exerciseId, afterSet, durationSec)
                                        },
                                        onSkipBetweenSetPlank = { exerciseId, afterSet, durationSec ->
                                            viewModel.skipBetweenSetPlank(sessionId, exerciseId, afterSet, durationSec)
                                        },
                                        onResetBetweenSetPlank = {
                                            viewModel.resetBetweenSetPlank()
                                        },
                                        onAdjustBetweenSetPlankSeconds = viewModel::setBetweenSetPlankSeconds,
                                        onRecordCardio = { type, durationSec, speed, count, customText ->
                                            viewModel.recordCardioEntry(
                                                sessionId = sessionId,
                                                afterGroupId = groupId,
                                                type = type,
                                                durationSeconds = durationSec,
                                                speed = speed,
                                                count = count,
                                                customText = customText
                                            )
                                        },
                                        onStartRest120 = {
                                            viewModel.startRestTimer(uiState.settings.restDurationSeconds)
                                        },
                                        onPauseRest = viewModel::pauseRestTimer,
                                        onResumeRest = viewModel::resumeRestTimer,
                                        onStopSkipRest = { viewModel.resetRestTimer() },
                                        onCompleteGroup = {
                                            viewModel.completeSupersetGroup(
                                                sessionId = sessionId,
                                                groupId = groupId,
                                                onGroupCompleted = {
                                                    viewModel.resetBetweenSetPlank()
                                                    viewModel.resetRestTimer()
                                                    navController.popBackStack()
                                                },
                                                onAllGroupsComplete = {
                                                    viewModel.resetBetweenSetPlank()
                                                    viewModel.resetRestTimer()
                                                    viewModel.restartPlankTimer()
                                                    navController.navigate(Routes.plankGate(sessionId)) {
                                                        popUpTo(Routes.SUPERSET) { inclusive = true }
                                                    }
                                                }
                                            )
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = Routes.EXERCISE_DETAIL,
                                    arguments = listOf(
                                        navArgument("sessionId") { type = NavType.StringType },
                                        navArgument("exerciseId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val sessionId = entry.arguments?.getString("sessionId") ?: ""
                                    val exerciseId = entry.arguments?.getString("exerciseId") ?: ""
                                    ExerciseDetailScreen(
                                        sessionId = sessionId,
                                        exerciseId = exerciseId,
                                        uiState = uiState,
                                        prefillDateMillis = prefillInfo["${sessionId}_$exerciseId"],
                                        betweenSetPlankTimer = betweenSetPlankTimer,
                                        onPrepareSets = {
                                            viewModel.prepareExerciseSets(sessionId, exerciseId)
                                        },
                                        onSaveSet = { setLog ->
                                            viewModel.saveSetLog(setLog, propagateDefaultToNext = true)
                                        },
                                        onAddSet = { viewModel.addSet(sessionId, exerciseId) },
                                        onRemoveSet = viewModel::removeSet,
                                        onStartBetweenSetPlank = { afterSet, durationSec ->
                                            viewModel.startBetweenSetPlank(sessionId, exerciseId, afterSet, durationSec)
                                        },
                                        onSkipBetweenSetPlank = { afterSet, durationSec ->
                                            viewModel.skipBetweenSetPlank(sessionId, exerciseId, afterSet, durationSec)
                                        },
                                        onResetBetweenSetPlank = {
                                            viewModel.resetBetweenSetPlank()
                                        },
                                        onAdjustBetweenSetPlankSeconds = viewModel::setBetweenSetPlankSeconds,
                                        onRecordCardio = { afterSet, type, durationSec, speed, count, customText ->
                                            viewModel.recordCardioEntry(
                                                sessionId = sessionId,
                                                afterGroupId = "${exerciseId}_set_$afterSet",
                                                type = type,
                                                durationSeconds = durationSec,
                                                speed = speed,
                                                count = count,
                                                customText = customText
                                            )
                                        },
                                        onUpdateExercise = viewModel::updateExercise,
                                        onCompleteAndAdvance = {
                                            viewModel.completeExerciseAndCheckGroup(
                                                sessionId = sessionId,
                                                exerciseId = exerciseId,
                                                onGroupCompleted = { groupId ->
                                                    viewModel.resetRestTimer()
                                                    navController.navigate(Routes.restCardio(sessionId, groupId)) {
                                                        popUpTo(Routes.EXERCISE_DETAIL) { inclusive = true }
                                                    }
                                                },
                                                onNextExercise = { nextExId ->
                                                    navController.navigate(Routes.exerciseDetail(sessionId, nextExId)) {
                                                        popUpTo(Routes.EXERCISE_DETAIL) { inclusive = true }
                                                    }
                                                },
                                                onAllGroupsComplete = {
                                                    viewModel.restartPlankTimer()
                                                    navController.navigate(Routes.plankGate(sessionId)) {
                                                        popUpTo(Routes.EXERCISE_DETAIL) { inclusive = true }
                                                    }
                                                }
                                            )
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = Routes.REST_CARDIO,
                                    arguments = listOf(
                                        navArgument("sessionId") { type = NavType.StringType },
                                        navArgument("groupId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val sessionId = entry.arguments?.getString("sessionId") ?: ""
                                    val groupId = entry.arguments?.getString("groupId") ?: ""
                                    SupersetRestCardioScreen(
                                        sessionId = sessionId,
                                        groupId = groupId,
                                        uiState = uiState,
                                        restTimer = restTimer,
                                        onStartRest = { viewModel.startRestTimer() },
                                        onPauseRest = viewModel::pauseRestTimer,
                                        onResumeRest = viewModel::resumeRestTimer,
                                        onResetRest = { viewModel.resetRestTimer() },
                                        onRecordCardioAndContinue = { type, durationSec, speed, count, customText ->
                                            viewModel.recordCardioEntry(
                                                sessionId = sessionId,
                                                afterGroupId = groupId,
                                                type = type,
                                                durationSeconds = durationSec,
                                                speed = speed,
                                                count = count,
                                                customText = customText
                                            )
                                            viewModel.resetRestTimer()
                                            navController.popBackStack()
                                        },
                                        onSaveSet = { updated ->
                                            viewModel.saveSetLog(updated, propagateDefaultToNext = false)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = Routes.PLANK_GATE,
                                    arguments = listOf(
                                        navArgument("sessionId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val sessionId = entry.arguments?.getString("sessionId") ?: ""
                                    PlankFinisherScreen(
                                        sessionId = sessionId,
                                        uiState = uiState,
                                        plankTimer = plankTimer,
                                        onInitPlank = viewModel::initPlankTimerForCurrentWeek,
                                        onPrepareAbsSets = {
                                            viewModel.prepareExerciseSets(sessionId, GymPilotSeedData.ID_FINISHER_ABS)
                                        },
                                        onStartPlank = {
                                            viewModel.startPlankTimer(sessionId)
                                        },
                                        onPausePlank = viewModel::pausePlankTimer,
                                        onResumePlank = {
                                            viewModel.resumePlankTimer(sessionId)
                                        },
                                        onRestartPlank = viewModel::restartPlankTimer,
                                        onSkipPlank = {
                                            viewModel.skipFinisherPlank(sessionId)
                                        },
                                        onSaveAbsSet = { setLog ->
                                            viewModel.saveSetLog(setLog, propagateDefaultToNext = true)
                                        },
                                        onAddAbsSet = {
                                            viewModel.addSet(sessionId, GymPilotSeedData.ID_FINISHER_ABS)
                                        },
                                        onRemoveAbsSet = viewModel::removeSet,
                                        onFinishWorkout = { skipUnfinished ->
                                            viewModel.completeWorkoutSession(
                                                sessionId = sessionId,
                                                skipUnfinishedFinisherAsNotCompleted = skipUnfinished
                                            ) { completedSession ->
                                                navController.navigate(Routes.summary(completedSession.id)) {
                                                    popUpTo(Routes.HOME) { inclusive = false }
                                                }
                                            }
                                        },
                                        onOpenSettings = {
                                            navController.navigate(Routes.SETTINGS)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = Routes.SUMMARY,
                                    arguments = listOf(
                                        navArgument("sessionId") { type = NavType.StringType }
                                    )
                                ) { entry ->
                                    val sessionId = entry.arguments?.getString("sessionId") ?: ""
                                    WorkoutSummaryScreen(
                                        sessionId = sessionId,
                                        uiState = uiState,
                                        onUpdateNotes = { notes ->
                                            viewModel.updateSessionNotes(sessionId, notes)
                                        },
                                        onEditExerciseSets = { exId ->
                                            navController.navigate(Routes.exerciseDetail(sessionId, exId))
                                        },
                                        onExportWorkoutPdf = {
                                            scope.launch {
                                                handlePdfExportResult(
                                                    viewModel.exportWorkoutPdf(sessionId)
                                                )
                                            }
                                        },
                                        isExportingAiReport = isExportingAiReport,
                                        onExportAiReport = {
                                            scope.launch {
                                                handleAiReportExportResult(
                                                    viewModel.exportAiReportJpeg(sessionId)
                                                )
                                            }
                                        },
                                        onDeleteSession = {
                                            viewModel.deleteSessionWithUndo(sessionId)
                                            navController.popBackStack()
                                        },
                                        onDoneHome = {
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.HOME) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSplash,
                    exit = fadeOut(animationSpec = tween(durationMillis = 350))
                ) {
                    BrandSplashScreen()
                }
            }
        }
    }
}

private fun createLocalizedContext(base: Context, languageCode: String): Context {
    val locale = Locale(languageCode)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    val configContext = base.createConfigurationContext(config)
    // Wrap base so Activity/ContextWrapper lookup (findActivity, ActivityResultRegistryOwner, etc.) still reaches MainActivity
    return object : ContextWrapper(base) {
        override fun getResources(): Resources = configContext.resources
        override fun getAssets(): AssetManager = configContext.assets
    }
}
