package com.chesscoach.app.state

import android.net.Uri
import com.chesscoach.app.ActiveMistakeDeckSession
import com.chesscoach.app.AppTab
import com.chesscoach.app.PendingConfirmMove
import com.chesscoach.app.PendingSafetyWarning
import com.chesscoach.app.PlayPanelTab
import com.chesscoach.app.TrainSection
import com.chesscoach.app.data.BackupManager
import com.chesscoach.app.data.BackupResult
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.DrillDeckState
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.AskAnswerDto
import com.chesscoach.app.nativebridge.AskBridge
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.BridgeParser
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.FocusOutcome
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.GuidedReviewItem
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.ImportBridge
import com.chesscoach.app.nativebridge.ImportValidationDto
import com.chesscoach.app.nativebridge.LearnBridge
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto
import com.chesscoach.app.nativebridge.NativeBridge
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.PosAnalysisLineDto
import com.chesscoach.app.nativebridge.ProgressBridge
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.nativebridge.TrainBridge
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.sqToUci
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Tracks user progress metrics, single focus goal, and focus outcome banner. */
class ProgressController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
) {
    fun computeActiveFocus(progress: ProgressDto): FocusInfo? {
        val ranked = listOf(
            "hung_piece" to "Watch for hanging pieces",
            "ignored_threat" to "Spot opponent threats",
            "allowed_mate" to "Check for mate threats",
            "bad_trade" to "Check trades before taking",
        )
        for ((theme, prompt) in ranked) {
            val w = progress.weaknesses.firstOrNull { it.theme == theme && it.count >= 2 }
            if (w != null) {
                return FocusInfo(theme = theme, title = w.title, shortPrompt = prompt, count = w.count)
            }
        }
        return null
    }

    fun updateFocusOutcome(snap: SessionSnapshot) {
        val focus = state._activeFocus.value
        if (focus == null || !snap.moves.any { it.reviewed }) {
            state._focusOutcome.value = null
            return
        }
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs
        val broken = snap.moves.filter { m ->
            m.reviewed &&
                isFlaggedCls(m.cls) &&
                m.theme == focus.theme &&
                (userSide < 0 || m.stm == userSide)
        }
        state._focusOutcome.value = FocusOutcome(focus = focus, brokenMoves = broken)
    }


    fun refreshProgress() {
        scope.launch(runtime.stateDispatcher) {
            val prog = BridgeParser.parseProgress(NativeBridge.nativeGetProgress())
            state._progress.value = prog
            state._activeFocus.value = computeActiveFocus(prog)
            updateFocusOutcome(state._snapshot.value)
        }
    }

}
