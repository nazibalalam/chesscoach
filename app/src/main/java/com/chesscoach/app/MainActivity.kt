package com.chesscoach.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chesscoach.app.ui.app.AppShell
import com.chesscoach.app.ui.app.ShareIntentHandler
import com.chesscoach.app.ui.components.ArrowPreferences
import com.chesscoach.app.ui.components.MotionPreferences
import com.chesscoach.app.ui.components.PieceSet
import com.chesscoach.app.ui.components.SoundPreferences
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.ChessCoachTheme
import com.chesscoach.app.ui.theme.ThemePreset
import com.chesscoach.app.ui.theme.rememberResolvedThemeSpec

/** Slim Activity host: edge-to-edge theming, share intents, and lifecycle hooks only. */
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
            val settings by vm.settings.settings.collectAsState()
            val preset = ThemePreset.fromId(settings.themePreset)
            val accent = AccentOption.fromId(settings.accentId)
            val board = BoardPalette.fromId(settings.boardPaletteId)
            val pieceSet = PieceSet.fromId(settings.pieceSet)
            val arrowPrefs = ArrowPreferences(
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
            val motionPrefs = MotionPreferences(
                moveAnimationsEnabled = settings.moveAnimationsEnabled,
                ambientAnimationsEnabled = settings.ambientAnimationsEnabled,
            )
            val soundPrefs = SoundPreferences(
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
                AppShell(
                    vm = vm,
                    activity = this,
                    pendingIntentVersion = incomingTrigger,
                    consumePendingIntent = {
                        val incoming = pendingIncomingIntent
                        pendingIncomingIntent = null
                        if (incoming != null) {
                            ShareIntentHandler.handle(
                                activity = this,
                                intent = incoming,
                                onLoadPgn = { text -> vm.settings.loadPgn(text, asSide = -1, isShareIntent = true) },
                                onInvalid = { vm.showToast("That isn't a PGN") },
                            )
                        } else {
                            false
                        }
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

    override fun onStop() {
        super.onStop()
        activeVm?.engine?.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        activeVm?.engine?.onAppResumed()
    }
}
