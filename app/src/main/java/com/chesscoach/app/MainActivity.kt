package com.chesscoach.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chesscoach.app.ui.components.looksLikeFen
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.home.HomeScreen
import com.chesscoach.app.ui.home.HomeUiState
import com.chesscoach.app.ui.navigation.AppModal
import com.chesscoach.app.ui.navigation.AppRoute
import com.chesscoach.app.ui.navigation.FeatureAction
import com.chesscoach.app.ui.navigation.HomeBadgeCounts
import com.chesscoach.app.ui.navigation.rememberAppNavigator
import com.chesscoach.app.ui.learn.LearnScreen
import com.chesscoach.app.ui.learn.rememberLearnBinding
import com.chesscoach.app.ui.play.PlayReviewScreen
import com.chesscoach.app.ui.play.rememberPlayReviewBinding
import com.chesscoach.app.ui.progress.ProgressScreen
import com.chesscoach.app.ui.progress.rememberProgressBinding
import com.chesscoach.app.ui.settings.LicensesDialog
import com.chesscoach.app.ui.settings.SettingsScreen
import com.chesscoach.app.ui.settings.rememberSettingsBinding
import com.chesscoach.app.ui.train.GuidedReviewDialog
import com.chesscoach.app.ui.train.TrainScreen
import com.chesscoach.app.ui.train.rememberTrainBinding
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.ChessCoachTheme
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.ThemePreset
import com.chesscoach.app.ui.theme.ThemeRegistry
import com.chesscoach.app.ui.theme.rememberResolvedThemeSpec
import com.chesscoach.app.nativebridge.ImportValidationDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var activeVm: ChessCoachViewModel? = null
    private var pendingIncomingIntent: Intent? = null
    private var incomingTrigger by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingIncomingIntent = intent
        setContent {
            val vm: ChessCoachViewModel = viewModel()
            activeVm = vm
            val settings by vm.settings.collectAsState()
            val preset = ThemePreset.fromId(settings.themePreset)
            val accent = AccentOption.fromId(settings.accentId)
            val board = BoardPalette.fromId(settings.boardPaletteId)
            val pieceSet = com.chesscoach.app.ui.components.PieceSet.fromId(settings.pieceSet)
            val arrowPrefs = com.chesscoach.app.ui.components.ArrowPreferences(
                masterEnabled = settings.showArrows,
                showSuggestions = settings.showSuggestionArrows,
                showHints = settings.showHintArrows,
                showThreats = settings.showThreatArrows,
                showMistakes = settings.showMistakeArrows,
                showBook = settings.showBookArrows,
                showPreviews = settings.showPreviewArrows,
                autoHint = settings.autoHint,
                opacityScale = (settings.arrowOpacity / 100f).coerceIn(0.5f, 1f),
            )
            val motionPrefs = com.chesscoach.app.ui.components.MotionPreferences(
                moveAnimationsEnabled = settings.moveAnimationsEnabled,
                ambientAnimationsEnabled = settings.ambientAnimationsEnabled,
            )
            val soundPrefs = com.chesscoach.app.ui.components.SoundPreferences(
                soundEnabled = settings.soundEnabled,
                hapticsEnabled = settings.hapticsEnabled,
            )
            val spec = rememberResolvedThemeSpec(preset.id, accent)

            LaunchedEffect(spec.isLight) {
                val style = if (spec.isLight) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            ChessCoachTheme(
                preset = preset,
                accent = accent,
                board = board,
                pieceSet = pieceSet,
                arrowPrefs = arrowPrefs,
                motionPrefs = motionPrefs,
                soundPrefs = soundPrefs,
                specOverride = spec,
            ) {
                ChessCoachApp(
                    vm = vm,
                    activity = this,
                    pendingIntentVersion = incomingTrigger,
                    consumePendingIntent = {
                        val intent = pendingIncomingIntent
                        pendingIncomingIntent = null
                        if (intent != null) handleIncomingPgnIntent(intent, vm) else false
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingIncomingIntent = intent
        incomingTrigger++
    }

    private fun handleIncomingPgnIntent(intent: Intent, vm: ChessCoachViewModel): Boolean {
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
                val streamUri = @Suppress("DEPRECATION") intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                val text = extraText ?: streamUri?.let { readUriText(it) }
                if (!text.isNullOrBlank()) {
                    vm.loadPgn(text, asSide = -1, isShareIntent = true)
                    true
                } else {
                    if (intent.type != null) vm.showToast("That isn't a PGN")
                    false
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return false
                val text = readUriText(uri)
                if (!text.isNullOrBlank()) {
                    vm.loadPgn(text, asSide = -1, isShareIntent = true)
                    true
                } else {
                    vm.showToast("That isn't a PGN")
                    false
                }
            }
            else -> false
        }
    }

    private fun readUriText(uri: Uri): String? = runCatching {
        contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    }.getOrNull()

    override fun onStop() {
        super.onStop()
        activeVm?.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        activeVm?.onAppResumed()
    }
}

@Composable
private fun ChessCoachApp(
    vm: ChessCoachViewModel,
    activity: ComponentActivity,
    pendingIntentVersion: Int,
    consumePendingIntent: () -> Boolean,
) {
    val navigator = rememberAppNavigator(AppRoute.Home)
    val vmTab by vm.tab.collectAsState()
    val snap by vm.snapshot.collectAsState()
    val settings by vm.settings.collectAsState()
    val drills by vm.drills.collectAsState()
    val lessons by vm.lessons.collectAsState()
    val savedGames by vm.savedGames.collectAsState()
    val progress by vm.progress.collectAsState()
    val engineThinking by vm.engineThinking.collectAsState()
    val toast by vm.toast.collectAsState()
    val showSettings by vm.showSettingsSheet.collectAsState()
    val showLicenses by vm.showLicensesDialog.collectAsState()
    val showNewGame by vm.showNewGameSheet.collectAsState()
    val showGames by vm.showGamesSheet.collectAsState()
    val showGuided by vm.showGuidedReview.collectAsState()
    val activeLesson by vm.activeLesson.collectAsState()
    val reviewProgress by vm.reviewProgress.collectAsState()
    val playPanelTab by vm.playPanelTab.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val spec = LocalThemeSpec.current
    val c = spec.colors

    var pgnDraft by remember { mutableStateOf("") }
    var fenInput by remember { mutableStateOf("") }
    var saveAnnotated by remember { mutableStateOf(false) }
    var lastSyncedVmTab by remember { mutableStateOf(vmTab) }

    // Keep screen on while full review is running
    val reviewing = reviewProgress != null
    DisposableEffect(view, reviewing) {
        if (reviewing) view.keepScreenOn = true
        onDispose { if (reviewing) view.keepScreenOn = false }
    }

    // Consume incoming share / open-with intents and jump straight to Play & Review
    LaunchedEffect(pendingIntentVersion) {
        if (consumePendingIntent()) {
            navigator.push(AppRoute.PlayReview)
        }
    }

    // Bridge legacy ViewModel settings sheet toggle to the full-screen Settings route
    LaunchedEffect(showSettings) {
        if (showSettings) {
            vm.openSettingsSheet(false)
            navigator.push(AppRoute.Settings)
        }
    }

    // Bridge ViewModel-initiated tab switches (e.g. Progress recommendations / Practice mistakes)
    LaunchedEffect(vmTab) {
        if (vmTab != lastSyncedVmTab) {
            lastSyncedVmTab = vmTab
            val target = when (vmTab) {
                AppTab.PLAY -> AppRoute.PlayReview
                AppTab.LEARN -> AppRoute.Learn
                AppTab.TRAIN -> AppRoute.Train()
                AppTab.PROGRESS -> AppRoute.Progress
            }
            navigator.push(target)
        }
    }

    // Keep ViewModel tab aligned when user taps navigation inside Home/AppNavigator
    fun openRoute(route: AppRoute) {
        val mapped = when (route) {
            AppRoute.Home -> null
            AppRoute.PlayReview -> AppTab.PLAY
            is AppRoute.Train -> AppTab.TRAIN
            AppRoute.Learn -> AppTab.LEARN
            AppRoute.Progress -> AppTab.PROGRESS
            AppRoute.Settings -> null
        }
        if (mapped != null) {
            lastSyncedVmTab = mapped
            vm.selectTab(mapped)
        }
        if (route is AppRoute.Train && route.initialSection != null) {
            vm.selectTrainSection(route.initialSection)
        }
        navigator.push(route)
    }

    fun handleFeatureAction(action: FeatureAction) {
        when (action) {
            is FeatureAction.OpenRoute -> openRoute(action.route)
            FeatureAction.OpenSavedGames -> {
                openRoute(AppRoute.PlayReview)
                vm.openGamesSheet(true)
            }
            FeatureAction.OpenPasteImport -> {
                pgnDraft = ""
                navigator.showModal(AppModal.PastePgn)
            }
            FeatureAction.OpenMistakeDrills -> openRoute(AppRoute.Train(TrainSection.MISTAKES))
            FeatureAction.OpenPuzzles -> openRoute(AppRoute.Train(TrainSection.PUZZLES))
            FeatureAction.OpenQuiz -> openRoute(AppRoute.Train(TrainSection.QUIZ))
        }
    }

    // Strict back-button hierarchy
    val anyOverlayOpen = showSettings || showLicenses || showNewGame || showGames ||
        showGuided || navigator.modal != null
    BackHandler(enabled = anyOverlayOpen || activeLesson != null || navigator.canPop) {
        when {
            showLicenses -> vm.openLicensesDialog(false)
            showSettings -> vm.openSettingsSheet(false)
            showGuided -> vm.closeGuidedReview()
            showGames -> vm.openGamesSheet(false)
            showNewGame -> vm.openNewGameSheet(false)
            navigator.modal != null -> navigator.dismissModal()
            activeLesson != null -> vm.closeLesson()
            else -> navigator.pop()
        }
    }

    val openPgnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            activity.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.onSuccess { text ->
            if (!text.isNullOrBlank()) navigator.showModal(AppModal.ChooseSide(text))
            else vm.showToast("That isn't a PGN")
        }
    }

    val savePgnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-chess-pgn")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val res = vm.exportPgnText(saveAnnotated)
            res.onSuccess { pgn ->
                runCatching {
                    activity.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(pgn) }
                }.onSuccess {
                    snackbar.showSnackbar(if (saveAnnotated) "Annotated PGN saved" else "PGN saved")
                }
            }.onFailure { err ->
                snackbar.showSnackbar(err.message ?: "Could not save PGN")
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        vm.exportBackupZip(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        vm.importBackupZip(uri)
    }

    LaunchedEffect(toast) {
        val msg = toast ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.clearToast()
    }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val dueMistakes = remember(drills) { drills.dueMistakes().size }
    val lessonsDone = remember(lessons) { lessons.count { it.done } }
    val hasLevelSuggestion = progress.suggestedLevel > settings.level &&
        progress.suggestedLevel != settings.dismissedSuggestedLevel

    val heroStatus = remember(snap, engineThinking) {
        when {
            snap.gameOver && snap.result.isNotBlank() && snap.result != "*" -> "Game over · ${snap.result}"
            snap.gameOver -> "Game over"
            engineThinking -> "Thinking…"
            snap.inCheck -> if (snap.stm == 0) "White in check" else "Black in check"
            snap.mode == "play" && snap.stm == snap.human -> "Your turn"
            snap.stm == 0 -> "White to move"
            else -> "Black to move"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = navigator.current,
            transitionSpec = {
                val enteringHome = targetState is AppRoute.Home
                if (enteringHome) {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 8 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 })
                } else {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 8 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 10 })
                }
            },
            label = "route_transition",
        ) { route ->
            when (route) {
                AppRoute.Home -> {
                    HomeScreen(
                        state = HomeUiState(
                            board = snap.board,
                            flipped = snap.flipped,
                            lastFrom = snap.lastFrom,
                            lastTo = snap.lastTo,
                            gameTitle = snap.gameTitle,
                            openingName = snap.openingName,
                            statusText = heroStatus,
                            totalPlies = snap.totalPlies,
                            engineElo = settings.oppElo,
                            themeLabel = spec.label,
                            badges = HomeBadgeCounts(
                                dueMistakes = dueMistakes,
                                lessonsDone = lessonsDone,
                                lessonsTotal = lessons.size,
                                savedGames = savedGames.size,
                                hasLevelSuggestion = hasLevelSuggestion,
                            ),
                            engineThinking = engineThinking,
                        ),
                        onResumeGame = { openRoute(AppRoute.PlayReview) },
                        onNewGame = {
                            openRoute(AppRoute.PlayReview)
                            vm.openNewGameSheet(true)
                        },
                        onImportPgn = {
                            pgnDraft = ""
                            navigator.showModal(AppModal.PastePgn)
                        },
                        onOpenExampleGames = { navigator.showModal(AppModal.ExampleGames) },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                        onFeatureAction = ::handleFeatureAction,
                    )
                }

                AppRoute.PlayReview -> {
                    val (playState, playActions) = rememberPlayReviewBinding(
                        vm = vm,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                        onOpenPgnFile = { openPgnLauncher.launch(arrayOf("*/*")) },
                        onPastePgn = {
                            pgnDraft = ""
                            navigator.showModal(AppModal.PastePgn)
                        },
                        onOpenExampleGames = { navigator.showModal(AppModal.ExampleGames) },
                        onOpenFen = {
                            fenInput = ""
                            navigator.showModal(AppModal.SetFen)
                        },
                        onSavePgn = { annotated ->
                            saveAnnotated = annotated
                            savePgnLauncher.launch(if (annotated) "annotated.pgn" else "game.pgn")
                        },
                        onSharePgn = {
                            scope.launch {
                                vm.exportPgnText(false).onSuccess { pgn ->
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, pgn)
                                    }
                                    activity.startActivity(Intent.createChooser(send, "Share PGN"))
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "Could not share PGN")
                                }
                            }
                        },
                        onCopyFen = {
                            val fen = vm.snapshot.value.fen
                            val cb = activity.getSystemService(ClipboardManager::class.java)
                            cb?.setPrimaryClip(ClipData.newPlainText("FEN", fen))
                            vm.showToast("FEN copied to clipboard")
                        },
                        onCopyPgn = {
                            scope.launch {
                                vm.exportPgnText(false).onSuccess { pgn ->
                                    val cb = activity.getSystemService(ClipboardManager::class.java)
                                    cb?.setPrimaryClip(ClipData.newPlainText("PGN", pgn))
                                    vm.showToast("PGN copied to clipboard")
                                }.onFailure { err ->
                                    vm.showToast(err.message ?: "Could not copy PGN")
                                }
                            }
                        },
                    )
                    PlayReviewScreen(state = playState, actions = playActions)
                }

                is AppRoute.Train -> {
                    val (trainState, trainActions) = rememberTrainBinding(
                        vm = vm,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                    )
                    TrainScreen(state = trainState, actions = trainActions)
                }

                AppRoute.Learn -> {
                    val (learnState, learnActions) = rememberLearnBinding(
                        vm = vm,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                    )
                    LearnScreen(state = learnState, actions = learnActions)
                }

                AppRoute.Progress -> {
                    val (progressState, progressActions) = rememberProgressBinding(
                        vm = vm,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                    )
                    ProgressScreen(state = progressState, actions = progressActions)
                }

                AppRoute.Settings -> {
                    val (settingsState, settingsActions) = rememberSettingsBinding(
                        vm = vm,
                        onBack = { navigator.pop() },
                        onExportBackup = { exportBackupLauncher.launch("chesscoach-backup.zip") },
                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    )
                    SettingsScreen(state = settingsState, actions = settingsActions)
                }
            }
        }

        // Single snackbar host anchored cleanly above system navigation / IME / bottom action bars
        val snackbarBottomOffset = when {
            imeVisible -> 8.dp
            navigator.current is AppRoute.PlayReview && playPanelTab == PlayPanelTab.ASK -> 116.dp
            navigator.current is AppRoute.PlayReview -> 68.dp
            navigator.current is AppRoute.Learn && activeLesson != null -> 68.dp
            navigator.current is AppRoute.Train -> 68.dp
            else -> 12.dp
        }
        val snackbarBottomInsets = WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .only(WindowInsetsSides.Bottom)
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(snackbarBottomInsets)
                .padding(bottom = snackbarBottomOffset, start = 12.dp, end = 12.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = c.surfaceHigh,
                contentColor = c.textPrimary,
                shape = RoundedCornerShape(spec.shapes.md),
            )
        }
    }

    // Single centralized typed modal host
    when (val activeModal = navigator.modal) {
        AppModal.ExampleGames -> {
            com.chesscoach.app.ui.play.ExampleGamesDialog(
                onSelect = { game -> navigator.showModal(AppModal.ChooseSide(game.pgn)) },
                onDismiss = { navigator.dismissModal() },
            )
        }

        is AppModal.ChooseSide -> {
            val isFen = looksLikeFen(activeModal.pgnText)
            AlertDialog(
                onDismissRequest = { navigator.dismissModal() },
                containerColor = c.surfaceRaised,
                shape = RoundedCornerShape(spec.shapes.lg),
                title = {
                    Text(
                        if (isFen) "Open FEN position" else "How should we open this game?",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        Text(
                            if (isFen) "Analyse the position or continue playing from it."
                            else "Review and analyse, or continue playing from the end position.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                        Text(
                            if (isFen) "Analyse" else "Review & analyse",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textMuted,
                        )
                        if (isFen) {
                            StackedChoiceRow("Analyse position", "Open in free analysis board", highlighted = true) {
                                navigator.dismissModal()
                                openRoute(AppRoute.PlayReview)
                                vm.loadFen(activeModal.pgnText)
                            }
                        } else {
                            StackedChoiceRow("I played White", "Track mistakes as White", highlighted = true) {
                                navigator.dismissModal()
                                openRoute(AppRoute.PlayReview)
                                vm.loadPgn(activeModal.pgnText, 0)
                            }
                            StackedChoiceRow("I played Black", "Track mistakes as Black") {
                                navigator.dismissModal()
                                openRoute(AppRoute.PlayReview)
                                vm.loadPgn(activeModal.pgnText, 1)
                            }
                            StackedChoiceRow("Neither (just analyse)", "Neutral review without affecting stats") {
                                navigator.dismissModal()
                                openRoute(AppRoute.PlayReview)
                                vm.loadPgn(activeModal.pgnText, -1)
                            }
                        }
                        StudioDivider()
                        Text(
                            if (isFen) "Continue playing as" else "Continue playing from end",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textMuted,
                        )
                        StackedChoiceRow("PvP (both human)", "Play both sides on this device") {
                            navigator.dismissModal()
                            openRoute(AppRoute.PlayReview)
                            vm.loadPgnAndContinue(activeModal.pgnText, whiteIsEngine = false, blackIsEngine = false)
                        }
                        StackedChoiceRow("PvC (White vs CPU)", "You play White against Stockfish") {
                            navigator.dismissModal()
                            openRoute(AppRoute.PlayReview)
                            vm.loadPgnAndContinue(activeModal.pgnText, whiteIsEngine = false, blackIsEngine = true)
                        }
                        StackedChoiceRow("CvP (Black vs CPU)", "You play Black against Stockfish") {
                            navigator.dismissModal()
                            openRoute(AppRoute.PlayReview)
                            vm.loadPgnAndContinue(activeModal.pgnText, whiteIsEngine = true, blackIsEngine = false)
                        }
                        StackedChoiceRow("CvC (CPU vs CPU)", "Watch Stockfish play both sides") {
                            navigator.dismissModal()
                            openRoute(AppRoute.PlayReview)
                            vm.loadPgnAndContinue(activeModal.pgnText, whiteIsEngine = true, blackIsEngine = true)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { navigator.dismissModal() }) {
                        Text("Cancel", color = c.textSecondary)
                    }
                },
            )
        }

        AppModal.PastePgn -> {
            val clipboard = activity.getSystemService(ClipboardManager::class.java)
            var validation by remember { mutableStateOf(ImportValidationDto()) }
            LaunchedEffect(pgnDraft) {
                if (pgnDraft.isBlank()) {
                    validation = ImportValidationDto()
                } else {
                    delay(160)
                    validation = vm.validateImport(pgnDraft)
                }
            }
            val canImport = validation.valid
            AlertDialog(
                onDismissRequest = { navigator.dismissModal() },
                containerColor = c.surfaceRaised,
                shape = RoundedCornerShape(spec.shapes.lg),
                title = {
                    Text(
                        "Paste PGN or FEN",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        Text(
                            "Supports PGN from Chess.com, Lichess, variations, comments, or a raw FEN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                        OutlinedTextField(
                            value = pgnDraft,
                            onValueChange = { pgnDraft = it },
                            placeholder = { Text("1. e4 e5 2. Nf3 Nc6 … or paste FEN", color = c.textMuted) },
                            minLines = 5,
                            maxLines = 10,
                            isError = pgnDraft.isNotBlank() && !validation.valid && validation.error.isNotBlank(),
                            shape = RoundedCornerShape(spec.shapes.md),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (validation.valid) c.accent else c.border,
                                unfocusedBorderColor = if (validation.valid) c.accent.copy(alpha = 0.65f) else c.border,
                                errorBorderColor = c.danger,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary,
                                focusedContainerColor = c.inset,
                                unfocusedContainerColor = c.inset,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paste_pgn_input"),
                        )
                        if (pgnDraft.isNotBlank() && (validation.summary.isNotBlank() || validation.error.isNotBlank())) {
                            Text(
                                text = if (validation.valid) "✓ ${validation.summary}" else validation.error,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = if (validation.valid) c.accent else c.danger,
                                modifier = Modifier.testTag("paste_pgn_validation"),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            TextButton(onClick = {
                                val clipText = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(activity)
                                    ?.toString()
                                    ?.trim()
                                if (!clipText.isNullOrEmpty()) pgnDraft = clipText
                                else vm.showToast("Clipboard is empty")
                            }) {
                                Text("Paste clipboard", color = c.accent, fontWeight = FontWeight.Medium)
                            }
                            if (pgnDraft.isNotEmpty()) {
                                TextButton(onClick = { pgnDraft = "" }) {
                                    Text("Clear", color = c.textSecondary)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = canImport,
                        onClick = {
                            val text = pgnDraft.trim()
                            if (validation.kind == "fen") {
                                navigator.dismissModal()
                                openRoute(AppRoute.PlayReview)
                                vm.loadFen(text)
                            } else {
                                navigator.showModal(AppModal.ChooseSide(text))
                            }
                        },
                        modifier = Modifier.testTag("paste_pgn_import_button"),
                    ) {
                        Text(
                            if (validation.kind == "fen") "Load position" else "Import",
                            color = if (canImport) c.accent else c.textMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { navigator.dismissModal() }) {
                        Text("Cancel", color = c.textSecondary)
                    }
                },
            )
        }

        AppModal.SetFen -> {
            var fenMode by remember { mutableStateOf("analyse") }
            var fenValidation by remember { mutableStateOf(ImportValidationDto()) }
            LaunchedEffect(fenInput) {
                if (fenInput.isBlank()) {
                    fenValidation = ImportValidationDto()
                } else {
                    delay(160)
                    fenValidation = vm.validateImport(fenInput)
                }
            }
            val canLoadFen = fenValidation.valid && fenValidation.kind == "fen"
            AlertDialog(
                onDismissRequest = { navigator.dismissModal() },
                containerColor = c.surfaceRaised,
                shape = RoundedCornerShape(spec.shapes.lg),
                title = {
                    Text(
                        "Set position (FEN)",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        OutlinedTextField(
                            value = fenInput,
                            onValueChange = { fenInput = it },
                            placeholder = { Text("Paste FEN string", color = c.textMuted) },
                            singleLine = true,
                            isError = fenInput.isNotBlank() && !canLoadFen && fenValidation.error.isNotBlank(),
                            shape = RoundedCornerShape(spec.shapes.md),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (canLoadFen) c.accent else c.border,
                                unfocusedBorderColor = if (canLoadFen) c.accent.copy(alpha = 0.65f) else c.border,
                                errorBorderColor = c.danger,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary,
                                focusedContainerColor = c.inset,
                                unfocusedContainerColor = c.inset,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("set_fen_input"),
                        )
                        if (fenInput.isNotBlank() && (canLoadFen || fenValidation.error.isNotBlank() || fenValidation.kind == "pgn")) {
                            val msg = when {
                                canLoadFen -> "✓ ${fenValidation.summary}"
                                fenValidation.kind == "pgn" -> "This looks like a PGN. Use Paste PGN instead."
                                else -> fenValidation.error
                            }
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = if (canLoadFen) c.accent else c.danger,
                                modifier = Modifier.testTag("set_fen_validation"),
                            )
                        }
                        Text(
                            "Open as",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textMuted,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                        ) {
                            listOf(
                                "analyse" to "Analyse",
                                "pvp" to "PvP",
                                "pvc" to "PvC",
                                "cvp" to "CvP",
                                "cvc" to "CvC",
                            ).forEach { (id, label) ->
                                val selected = fenMode == id
                                FilterChip(
                                    selected = selected,
                                    onClick = { fenMode = id },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = c.inset,
                                        labelColor = c.textSecondary,
                                        selectedContainerColor = c.accentSoft,
                                        selectedLabelColor = c.accent,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = c.border,
                                        selectedBorderColor = c.accent,
                                    ),
                                    modifier = Modifier.testTag("fen_mode_chip_$id"),
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = canLoadFen,
                        onClick = {
                            val f = fenInput.trim().replace("\n", " ")
                            navigator.dismissModal()
                            if (f.isNotEmpty()) {
                                openRoute(AppRoute.PlayReview)
                                when (fenMode) {
                                    "pvp" -> vm.loadFenAndContinue(f, whiteIsEngine = false, blackIsEngine = false)
                                    "pvc" -> vm.loadFenAndContinue(f, whiteIsEngine = false, blackIsEngine = true)
                                    "cvp" -> vm.loadFenAndContinue(f, whiteIsEngine = true, blackIsEngine = false)
                                    "cvc" -> vm.loadFenAndContinue(f, whiteIsEngine = true, blackIsEngine = true)
                                    else -> vm.loadFen(f)
                                }
                            }
                        },
                        modifier = Modifier.testTag("fen_load_button"),
                    ) {
                        Text(
                            if (fenMode == "analyse") "Load" else "Continue",
                            color = if (canLoadFen) c.accent else c.textMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { navigator.dismissModal() }) {
                        Text("Cancel", color = c.textSecondary)
                    }
                },
            )
        }

        null -> Unit
    }

    if (showGuided) GuidedReviewDialog(vm)
    if (showLicenses) LicensesDialog { vm.openLicensesDialog(false) }
}
