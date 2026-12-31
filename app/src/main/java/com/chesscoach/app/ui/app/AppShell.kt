package com.chesscoach.app.ui.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.state.AppTab
import com.chesscoach.app.state.PlayPanelTab
import com.chesscoach.app.state.TrainSection
import com.chesscoach.app.ui.home.HomeScreen
import com.chesscoach.app.ui.home.HomeUiState
import com.chesscoach.app.ui.learn.LearnScreen
import com.chesscoach.app.ui.learn.rememberLearnBinding
import com.chesscoach.app.ui.navigation.AppModal
import com.chesscoach.app.ui.navigation.AppRoute
import com.chesscoach.app.ui.navigation.FeatureAction
import com.chesscoach.app.ui.navigation.HomeBadgeCounts
import com.chesscoach.app.ui.navigation.rememberAppNavigator
import com.chesscoach.app.ui.play.ExampleGamesDialog
import com.chesscoach.app.ui.play.PlayReviewScreen
import com.chesscoach.app.ui.play.rememberPlayReviewBinding
import com.chesscoach.app.ui.progress.ProgressScreen
import com.chesscoach.app.ui.progress.rememberProgressBinding
import com.chesscoach.app.ui.settings.LicensesDialog
import com.chesscoach.app.ui.settings.SettingsScreen
import com.chesscoach.app.ui.settings.rememberSettingsBinding
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.train.GuidedReviewDialog
import com.chesscoach.app.ui.train.TrainScreen
import com.chesscoach.app.ui.train.rememberTrainBinding
import kotlinx.coroutines.launch

/**
 * Top-level Compose shell routing between full-screen destinations, binding
 * each route directly to its required domain controllers on [ChessCoachViewModel].
 */
@Composable
fun AppShell(
    vm: ChessCoachViewModel,
    activity: ComponentActivity,
    pendingIntentVersion: Int,
    consumePendingIntent: () -> Boolean,
) {
    val navigator = rememberAppNavigator(AppRoute.Home)
    val vmTab by vm.tab.collectAsState()
    val snap by vm.game.snapshot.collectAsState()
    val settings by vm.settings.settings.collectAsState()
    val drills by vm.train.drills.collectAsState()
    val openingHub by vm.train.openingHub.collectAsState()
    val lessons by vm.learn.lessons.collectAsState()
    val savedGames by vm.game.savedGames.collectAsState()
    val progress by vm.progress.progress.collectAsState()
    val engineThinking by vm.engine.engineThinking.collectAsState()
    val toast by vm.toast.collectAsState()
    val showSettings by vm.showSettingsSheet.collectAsState()
    val showLicenses by vm.showLicensesDialog.collectAsState()
    val showNewGame by vm.showNewGameSheet.collectAsState()
    val showGames by vm.showGamesSheet.collectAsState()
    val showGuided by vm.train.showGuidedReview.collectAsState()
    val activeLesson by vm.learn.activeLesson.collectAsState()
    val reviewProgress by vm.review.reviewProgress.collectAsState()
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

    val reviewing = reviewProgress != null
    DisposableEffect(view, reviewing) {
        if (reviewing) view.keepScreenOn = true
        onDispose { if (reviewing) view.keepScreenOn = false }
    }

    LaunchedEffect(pendingIntentVersion) {
        if (consumePendingIntent()) navigator.push(AppRoute.PlayReview)
    }

    LaunchedEffect(showSettings) {
        if (showSettings) {
            vm.openSettingsSheet(false)
            navigator.push(AppRoute.Settings)
        }
    }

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

    fun openRoute(route: AppRoute) {
        val mapped = when (route) {
            AppRoute.Home, AppRoute.Settings -> null
            AppRoute.PlayReview -> AppTab.PLAY
            is AppRoute.Train -> AppTab.TRAIN
            AppRoute.Learn -> AppTab.LEARN
            AppRoute.Progress -> AppTab.PROGRESS
        }
        if (mapped != null) {
            lastSyncedVmTab = mapped
            vm.selectTab(mapped)
        }
        if (route is AppRoute.Train && route.initialSection != null) {
            vm.train.selectSection(route.initialSection)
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
            FeatureAction.OpenRepertoire -> {
                vm.train.openOpeningHub()
                openRoute(AppRoute.Train(TrainSection.REPERTOIRE))
            }
            FeatureAction.OpenPuzzles -> openRoute(AppRoute.Train(TrainSection.PUZZLES))
            FeatureAction.OpenQuiz -> openRoute(AppRoute.Train(TrainSection.QUIZ))
        }
    }

    val anyOverlayOpen = showSettings || showLicenses || showNewGame || showGames ||
        showGuided || navigator.modal != null
    BackHandler(enabled = anyOverlayOpen || activeLesson != null || navigator.canPop) {
        when {
            showLicenses -> vm.openLicensesDialog(false)
            showSettings -> vm.openSettingsSheet(false)
            showGuided -> vm.train.closeGuidedReview()
            showGames -> vm.openGamesSheet(false)
            showNewGame -> vm.openNewGameSheet(false)
            navigator.modal != null -> navigator.dismissModal()
            activeLesson != null -> vm.learn.closeLesson()
            else -> navigator.pop()
        }
    }

    val openPgnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        val text = ShareIntentHandler.readUriText(activity, uri)
        if (!text.isNullOrBlank()) navigator.showModal(AppModal.ChooseSide(text))
        else vm.showToast("That isn't a PGN")
    }

    val savePgnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-chess-pgn")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            vm.settings.exportPgnText(saveAnnotated).onSuccess { pgn ->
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
        vm.settings.exportBackupZip(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        vm.settings.importBackupZip(uri)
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
                AppRoute.Home -> HomeScreen(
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
                            repertoireMastered = openingHub.masteredCount,
                            repertoireTotal = openingHub.totalFamilies,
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

                AppRoute.PlayReview -> {
                    val (playState, playActions) = rememberPlayReviewBinding(
                        game = vm.game,
                        board = vm.board,
                        engine = vm.engine,
                        review = vm.review,
                        ask = vm.ask,
                        train = vm.train,
                        settingsController = vm.settings,
                        progressController = vm.progress,
                        panelTabFlow = vm.playPanelTab,
                        showNewGameSheetFlow = vm.showNewGameSheet,
                        showGamesSheetFlow = vm.showGamesSheet,
                        onSelectPanelTab = vm::selectPlayPanelTab,
                        onOpenNewGameSheet = vm::openNewGameSheet,
                        onOpenGamesSheet = vm::openGamesSheet,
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
                                vm.settings.exportPgnText(false).onSuccess { pgn ->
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
                            val fen = vm.game.snapshot.value.fen
                            activity.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("FEN", fen))
                            vm.showToast("FEN copied to clipboard")
                        },
                        onCopyPgn = {
                            scope.launch {
                                vm.settings.exportPgnText(false).onSuccess { pgn ->
                                    activity.getSystemService(ClipboardManager::class.java)
                                        ?.setPrimaryClip(ClipData.newPlainText("PGN", pgn))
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
                        train = vm.train,
                        progressController = vm.progress,
                        learn = vm.learn,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                    )
                    TrainScreen(state = trainState, actions = trainActions)
                }

                AppRoute.Learn -> {
                    val (learnState, learnActions) = rememberLearnBinding(
                        learn = vm.learn,
                        train = vm.train,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                    )
                    LearnScreen(state = learnState, actions = learnActions)
                }

                AppRoute.Progress -> {
                    val (progressState, progressActions) = rememberProgressBinding(
                        progressController = vm.progress,
                        settingsController = vm.settings,
                        trainController = vm.train,
                        onBack = { navigator.pop() },
                        onOpenSettings = { openRoute(AppRoute.Settings) },
                    )
                    ProgressScreen(state = progressState, actions = progressActions)
                }

                AppRoute.Settings -> {
                    val (settingsState, settingsActions) = rememberSettingsBinding(
                        settingsController = vm.settings,
                        engineController = vm.engine,
                        gameController = vm.game,
                        onBack = { navigator.pop() },
                        onExportBackup = { exportBackupLauncher.launch("chesscoach-backup.zip") },
                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        onOpenLicenses = { vm.openLicensesDialog(true) },
                        onShowToast = vm::showToast,
                    )
                    SettingsScreen(state = settingsState, actions = settingsActions)
                }
            }
        }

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

    when (val activeModal = navigator.modal) {
        AppModal.ExampleGames -> ExampleGamesDialog(
            onSelect = { game -> navigator.showModal(AppModal.ChooseSide(game.pgn)) },
            onDismiss = { navigator.dismissModal() },
        )

        is AppModal.ChooseSide -> ChooseSideImportDialog(
            rawText = activeModal.pgnText,
            onDismiss = { navigator.dismissModal() },
            onLoadFen = { fen ->
                navigator.dismissModal()
                openRoute(AppRoute.PlayReview)
                vm.settings.loadFen(fen)
            },
            onLoadPgn = { pgn, side ->
                navigator.dismissModal()
                openRoute(AppRoute.PlayReview)
                vm.settings.loadPgn(pgn, side)
            },
            onLoadAndContinue = { text, wEng, bEng ->
                navigator.dismissModal()
                openRoute(AppRoute.PlayReview)
                vm.settings.loadPgnAndContinue(text, whiteIsEngine = wEng, blackIsEngine = bEng)
            },
        )

        AppModal.PastePgn -> PastePgnDialog(
            activity = activity,
            draft = pgnDraft,
            onDraftChange = { pgnDraft = it },
            validate = vm.settings::validateImport,
            onShowToast = vm::showToast,
            onDismiss = { navigator.dismissModal() },
            onImportFen = { fen ->
                navigator.dismissModal()
                openRoute(AppRoute.PlayReview)
                vm.settings.loadFen(fen)
            },
            onImportPgn = { pgn -> navigator.showModal(AppModal.ChooseSide(pgn)) },
        )

        AppModal.SetFen -> SetFenDialog(
            fenInput = fenInput,
            onFenChange = { fenInput = it },
            validate = vm.settings::validateImport,
            onDismiss = { navigator.dismissModal() },
            onLoad = { fen, mode ->
                openRoute(AppRoute.PlayReview)
                when (mode) {
                    "pvp" -> vm.settings.loadFenAndContinue(fen, whiteIsEngine = false, blackIsEngine = false)
                    "pvc" -> vm.settings.loadFenAndContinue(fen, whiteIsEngine = false, blackIsEngine = true)
                    "cvp" -> vm.settings.loadFenAndContinue(fen, whiteIsEngine = true, blackIsEngine = false)
                    "cvc" -> vm.settings.loadFenAndContinue(fen, whiteIsEngine = true, blackIsEngine = true)
                    else -> vm.settings.loadFen(fen)
                }
            },
        )

        null -> Unit
    }

    if (showGuided) GuidedReviewDialog(vm.train)
    if (showLicenses) LicensesDialog { vm.openLicensesDialog(false) }
}
