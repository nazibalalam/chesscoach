package com.chesscoach.app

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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.screens.GuidedReviewDialog
import com.chesscoach.app.ui.screens.LearnScreen
import com.chesscoach.app.ui.screens.LicensesDialog
import com.chesscoach.app.ui.screens.PlayReviewScreen
import com.chesscoach.app.ui.screens.ProgressScreen
import com.chesscoach.app.ui.screens.SettingsSheet
import com.chesscoach.app.ui.screens.TrainScreen
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.ChessCoachTheme
import com.chesscoach.app.ui.theme.CoachAmbientBackdrop
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.ThemePreset
import com.chesscoach.app.ui.theme.coachGlassSurface
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var activeVm: ChessCoachViewModel? = null
    private var pendingIncomingIntent: Intent? = null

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

            SideEffect {
                val style = if (preset.isLight) {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LaunchedEffect(vm) {
                pendingIncomingIntent?.let {
                    handleIncomingPgnIntent(it, vm)
                    pendingIncomingIntent = null
                }
            }

            ChessCoachTheme(preset = preset, accent = accent, board = board) {
                ChessCoachApp(vm = vm, activity = this)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val vm = activeVm
        if (vm != null) handleIncomingPgnIntent(intent, vm)
        else pendingIncomingIntent = intent
    }

    private fun handleIncomingPgnIntent(intent: Intent, vm: ChessCoachViewModel) {
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
                val streamUri = @Suppress("DEPRECATION") intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                val text = extraText ?: streamUri?.let { readUriText(it) }
                if (!text.isNullOrBlank()) {
                    vm.loadPgn(text, asSide = -1, isShareIntent = true)
                } else if (intent.type != null) {
                    vm.showToast("That isn't a PGN")
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val text = readUriText(uri)
                if (!text.isNullOrBlank()) {
                    vm.loadPgn(text, asSide = -1, isShareIntent = true)
                } else {
                    vm.showToast("That isn't a PGN")
                }
            }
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
private fun ChessCoachApp(vm: ChessCoachViewModel, activity: ComponentActivity) {
    val tab by vm.tab.collectAsState()
    val toast by vm.toast.collectAsState()
    val showSettings by vm.showSettingsSheet.collectAsState()
    val showLicenses by vm.showLicensesDialog.collectAsState()
    val showNewGame by vm.showNewGameSheet.collectAsState()
    val showGames by vm.showGamesSheet.collectAsState()
    val showGuided by vm.showGuidedReview.collectAsState()
    val activeLesson by vm.activeLesson.collectAsState()
    val reviewProgress by vm.reviewProgress.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    // Task 9: Keep screen on while full review is running
    val reviewing = reviewProgress != null
    DisposableEffect(view, reviewing) {
        if (reviewing) view.keepScreenOn = true
        onDispose { if (reviewing) view.keepScreenOn = false }
    }

    var pendingPgnText by remember { mutableStateOf<String?>(null) }
    var showPastePgnDialog by remember { mutableStateOf(false) }
    var pgnDraft by remember { mutableStateOf("") }
    var showFenDialog by remember { mutableStateOf(false) }
    var fenInput by remember { mutableStateOf("") }
    var saveAnnotated by remember { mutableStateOf(false) }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // Task 9: Back button hierarchy
    val anyOverlayOpen = showSettings || showLicenses || showNewGame || showGames ||
        showGuided || pendingPgnText != null || showPastePgnDialog || showFenDialog
    BackHandler(enabled = anyOverlayOpen || activeLesson != null || tab != AppTab.PLAY) {
        when {
            showLicenses -> vm.openLicensesDialog(false)
            showSettings -> vm.openSettingsSheet(false)
            showGuided -> vm.closeGuidedReview()
            showGames -> vm.openGamesSheet(false)
            showNewGame -> vm.openNewGameSheet(false)
            pendingPgnText != null -> pendingPgnText = null
            showPastePgnDialog -> showPastePgnDialog = false
            showFenDialog -> showFenDialog = false
            activeLesson != null -> vm.closeLesson()
            tab != AppTab.PLAY -> vm.selectTab(AppTab.PLAY)
        }
    }

    val openPgnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            activity.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.onSuccess { text ->
            if (!text.isNullOrBlank()) pendingPgnText = text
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

    // Task 14: Backup export/import zip SAF launchers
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

    Box(modifier = Modifier.fillMaxSize()) {
        CoachAmbientBackdrop(modifier = Modifier.fillMaxSize())
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar for non-Play tabs (Play tab owns its own title/New/Menu/Gear top bar)
            if (tab != AppTab.PLAY) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoachColors.Surface)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CoachDimens.TopBarHeight)
                            .padding(start = CoachDimens.SpaceLg, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            tab.label,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoachColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { vm.openSettingsSheet(true) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = CoachColors.TextSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                    HorizontalDivider(color = CoachColors.Border)
                }
            }

            // Main screen content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .imePadding()
            ) {
                when (tab) {
                    AppTab.PLAY -> PlayReviewScreen(
                        vm = vm,
                        onOpenPgn = { openPgnLauncher.launch(arrayOf("*/*")) },
                        onPastePgn = {
                            pgnDraft = ""
                            showPastePgnDialog = true
                        },
                        onOpenFen = {
                            fenInput = ""
                            showFenDialog = true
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
                        }
                    )
                    AppTab.LEARN -> LearnScreen(vm)
                    AppTab.TRAIN -> TrainScreen(vm)
                    AppTab.PROGRESS -> ProgressScreen(vm)
                }
            }

            // Task 7: 4-tab bottom bar (Play, Learn, Train, Progress)
            if (!imeVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoachColors.Surface)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = CoachColors.Border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CoachDimens.BottomBarHeight)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomNavItem("Play", Icons.Default.SportsEsports, tab == AppTab.PLAY, Modifier.weight(1f)) { vm.selectTab(AppTab.PLAY) }
                        BottomNavItem("Learn", Icons.Default.MenuBook, tab == AppTab.LEARN, Modifier.weight(1f)) { vm.selectTab(AppTab.LEARN) }
                        BottomNavItem("Train", Icons.Default.Extension, tab == AppTab.TRAIN, Modifier.weight(1f)) { vm.selectTab(AppTab.TRAIN) }
                        BottomNavItem("Progress", Icons.Default.BarChart, tab == AppTab.PROGRESS, Modifier.weight(1f)) { vm.selectTab(AppTab.PROGRESS) }
                    }
                }
            }
        }

        // Snackbar anchored cleanly above bottom bar / keyboard
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = if (imeVisible) 8.dp else CoachDimens.BottomBarHeight + 8.dp, start = 12.dp, end = 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = CoachColors.SurfaceHigh,
                contentColor = CoachColors.TextPrimary,
                shape = RoundedCornerShape(CoachDimens.RadiusMd)
            )
        }
    }

    pendingPgnText?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingPgnText = null },
            containerColor = CoachColors.SurfaceElevated,
            shape = RoundedCornerShape(CoachDimens.RadiusLg),
            title = { Text("Which side did you play?", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Only games where you choose your side count toward recurring weaknesses and progress.",
                        fontSize = 13.sp,
                        color = CoachColors.TextSecondary,
                        lineHeight = 19.sp
                    )
                    StackedChoiceRow("I played White", "Track mistakes as White", highlighted = true) {
                        pendingPgnText = null
                        vm.loadPgn(text, 0)
                    }
                    StackedChoiceRow("I played Black", "Track mistakes as Black") {
                        pendingPgnText = null
                        vm.loadPgn(text, 1)
                    }
                    StackedChoiceRow("Neither (just analyse)", "Neutral review without affecting stats") {
                        pendingPgnText = null
                        vm.loadPgn(text, -1)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingPgnText = null }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
        )
    }

    if (showPastePgnDialog) {
        AlertDialog(
            onDismissRequest = { showPastePgnDialog = false },
            containerColor = CoachColors.SurfaceElevated,
            shape = RoundedCornerShape(CoachDimens.RadiusLg),
            title = { Text("Paste PGN", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = pgnDraft,
                    onValueChange = { pgnDraft = it },
                    placeholder = { Text("Paste game moves in PGN format…", color = CoachColors.TextMuted) },
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(CoachDimens.RadiusMd),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoachColors.Accent,
                        unfocusedBorderColor = CoachColors.Border,
                        focusedTextColor = CoachColors.TextPrimary,
                        unfocusedTextColor = CoachColors.TextPrimary,
                        focusedContainerColor = CoachColors.Background,
                        unfocusedContainerColor = CoachColors.Background,
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val text = pgnDraft.trim()
                    showPastePgnDialog = false
                    if (text.isNotEmpty()) pendingPgnText = text
                }) { Text("Continue", color = CoachColors.Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showPastePgnDialog = false }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
        )
    }

    if (showFenDialog) {
        AlertDialog(
            onDismissRequest = { showFenDialog = false },
            containerColor = CoachColors.SurfaceElevated,
            shape = RoundedCornerShape(CoachDimens.RadiusLg),
            title = { Text("Set position (FEN)", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = fenInput,
                    onValueChange = { fenInput = it },
                    placeholder = { Text("Paste FEN string", color = CoachColors.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(CoachDimens.RadiusMd),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoachColors.Accent,
                        unfocusedBorderColor = CoachColors.Border,
                        focusedTextColor = CoachColors.TextPrimary,
                        unfocusedTextColor = CoachColors.TextPrimary,
                        focusedContainerColor = CoachColors.Background,
                        unfocusedContainerColor = CoachColors.Background,
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val f = fenInput.trim().replace("\n", " ")
                    showFenDialog = false
                    if (f.isNotEmpty()) vm.loadFen(f)
                }) { Text("Load", color = CoachColors.Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showFenDialog = false }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
        )
    }

    if (showGuided) GuidedReviewDialog(vm)
    if (showSettings) {
        SettingsSheet(
            vm = vm,
            onExportBackup = { exportBackupLauncher.launch("chesscoach-backup.zip") },
            onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
        )
    }
    if (showLicenses) LicensesDialog { vm.openLicensesDialog(false) }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val fg = if (selected) CoachColors.Accent else CoachColors.TextMuted
    val itemModifier = if (selected && CoachColors.isGlass) {
        modifier
            .height(48.dp)
            .coachGlassSurface(
                shape = RoundedCornerShape(CoachDimens.RadiusMd),
                baseColor = CoachColors.AccentSoft,
                borderWidth = 0.75.dp
            )
            .clickable(onClick = onClick)
    } else {
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(CoachDimens.RadiusMd))
            .background(if (selected) CoachColors.AccentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
    }
    Column(
        modifier = itemModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(21.dp))
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}
