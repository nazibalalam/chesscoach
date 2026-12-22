package com.chesscoach.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chesscoach.app.ui.screens.AskScreen
import com.chesscoach.app.ui.screens.LearnScreen
import com.chesscoach.app.ui.screens.LicensesDialog
import com.chesscoach.app.ui.screens.PlayReviewScreen
import com.chesscoach.app.ui.screens.ProgressSheet
import com.chesscoach.app.ui.screens.QuizScreen
import com.chesscoach.app.ui.screens.SettingsSheet
import com.chesscoach.app.ui.screens.TrainScreen
import com.chesscoach.app.ui.theme.ChessCoachTheme
import com.chesscoach.app.ui.theme.CoachColors
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var activeVm: ChessCoachViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChessCoachTheme {
                val vm: ChessCoachViewModel = viewModel()
                activeVm = vm
                ChessCoachApp(vm = vm, activity = this)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        activeVm?.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        activeVm?.onAppResumed()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChessCoachApp(vm: ChessCoachViewModel, activity: ComponentActivity) {
    val tab by vm.tab.collectAsState()
    val toast by vm.toast.collectAsState()
    val showProgress by vm.showProgressSheet.collectAsState()
    val showSettings by vm.showSettingsSheet.collectAsState()
    val showLicenses by vm.showLicensesDialog.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingPgnText by remember { mutableStateOf<String?>(null) }
    var showFenDialog by remember { mutableStateOf(false) }
    var fenInput by remember { mutableStateOf("") }
    var saveAnnotated by remember { mutableStateOf(false) }

    val openPgnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            activity.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.onSuccess { text ->
            if (!text.isNullOrBlank()) pendingPgnText = text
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

    LaunchedEffect(toast) {
        val msg = toast ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.clearToast()
    }

    Scaffold(
        containerColor = CoachColors.Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CoachColors.Background),
                title = {
                    Text("ChessCoach", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                },
                actions = {
                    IconButton(onClick = { vm.openProgressSheet(true) }) {
                        Icon(Icons.Default.BarChart, contentDescription = "Progress", tint = CoachColors.TextSecondary)
                    }
                    IconButton(onClick = { vm.openSettingsSheet(true) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = CoachColors.TextSecondary)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CoachColors.Surface) {
                val items = listOf(
                    Triple(AppTab.PLAY, "Play", Icons.Default.SportsEsports),
                    Triple(AppTab.LEARN, "Learn", Icons.Default.MenuBook),
                    Triple(AppTab.TRAIN, "Train", Icons.Default.Extension),
                    Triple(AppTab.QUIZ, "Quiz", Icons.Default.Quiz),
                    Triple(AppTab.ASK, "Ask", Icons.Default.QuestionAnswer),
                )
                items.forEach { (itemTab, label, icon) ->
                    NavigationBarItem(
                        selected = tab == itemTab,
                        onClick = { vm.selectTab(itemTab) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CoachColors.Accent,
                            selectedTextColor = CoachColors.Accent,
                            indicatorColor = CoachColors.AccentSoft,
                            unselectedIconColor = CoachColors.TextMuted,
                            unselectedTextColor = CoachColors.TextMuted,
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                AppTab.PLAY -> PlayReviewScreen(
                    vm = vm,
                    onOpenPgn = { openPgnLauncher.launch(arrayOf("*/*")) },
                    onOpenFen = { showFenDialog = true },
                    onSavePgn = { annotated ->
                        saveAnnotated = annotated
                        savePgnLauncher.launch(if (annotated) "annotated.pgn" else "game.pgn")
                    }
                )
                AppTab.LEARN -> LearnScreen(vm)
                AppTab.TRAIN -> TrainScreen(vm)
                AppTab.QUIZ -> QuizScreen(vm)
                AppTab.ASK -> AskScreen(vm)
            }
        }
    }

    pendingPgnText?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingPgnText = null },
            containerColor = CoachColors.SurfaceElevated,
            title = { Text("Which side did you play?", color = CoachColors.TextPrimary) },
            text = {
                Text(
                    "Only games where you choose your side count toward your recurring weaknesses and progress.",
                    fontSize = 13.sp,
                    color = CoachColors.TextSecondary
                )
            },
            confirmButton = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { pendingPgnText = null; vm.loadPgn(text, 0) }) { Text("I played White", color = CoachColors.Accent) }
                    TextButton(onClick = { pendingPgnText = null; vm.loadPgn(text, 1) }) { Text("I played Black", color = CoachColors.Accent) }
                    TextButton(onClick = { pendingPgnText = null; vm.loadPgn(text, -1) }) { Text("Neither (just analyse)", color = CoachColors.TextSecondary) }
                }
            }
        )
    }

    if (showFenDialog) {
        AlertDialog(
            onDismissRequest = { showFenDialog = false },
            containerColor = CoachColors.SurfaceElevated,
            title = { Text("Load FEN", color = CoachColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = fenInput,
                    onValueChange = { fenInput = it },
                    placeholder = { Text("Paste FEN string") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val f = fenInput.trim()
                    showFenDialog = false
                    if (f.isNotEmpty()) vm.loadFen(f)
                }) { Text("Load", color = CoachColors.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showFenDialog = false }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
        )
    }

    if (showProgress) ProgressSheet(vm)
    if (showSettings) SettingsSheet(vm)
    if (showLicenses) LicensesDialog { vm.openLicensesDialog(false) }
}
