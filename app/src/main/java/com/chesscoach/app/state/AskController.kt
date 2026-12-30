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

/** Manages Ask the Coach Q&A routing (instant engine-free vs Stockfish-backed). */
class AskController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
) {
    fun askAboutMove(prompt: String) {
        state._playPanelTab.value = PlayPanelTab.ASK
        askCoach(prompt)
    }

    fun askCoach(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val sid = state._snapshot.value.sessionId
        state._askHistory.update { it + AskChatItem(isUser = true, text = trimmed) }
        state._askLoading.value = true
        scope.launch(runtime.stateDispatcher) {
            val needsEng = NativeBridge.nativeAskNeedsEngine(trimmed)
            val json = if (needsEng) {
                withContext(runtime.coachDispatcher) { NativeBridge.nativeAskCoach(sid, trimmed) }
            } else {
                NativeBridge.nativeAskCoach(sid, trimmed)
            }
            val o = runtime.safeJsonObject(json) ?: run {
                state._askLoading.value = false
                return@launch
            }
            if (o.optBoolean("cancelled", false) || !state.isCurrentSession(sid)) {
                state._askLoading.value = false
                return@launch
            }
            o.optJSONObject("snapshot")?.let {
                BridgeParser.parseSnapshot(it.toString())?.let(state::applySnapshot)
            }
            val ans: AskAnswerDto = BridgeParser.parseAskAnswer(json)
            state._askLoading.value = false
            state._askHistory.update {
                it + AskChatItem(
                    isUser = false,
                    text = ans.html,
                    action = ans.action,
                    arg = ans.arg,
                    title = ans.title,
                    badgeColor = ans.badgeColor,
                    evalTag = ans.evalTag,
                    evalBefore = ans.evalBefore,
                    evalAfter = ans.evalAfter,
                    evalBeforePlain = ans.evalBeforePlain,
                    evalAfterPlain = ans.evalAfterPlain,
                    wpBefore = ans.wpBefore,
                    wpAfter = ans.wpAfter,
                    summary = ans.summary,
                    sections = ans.sections,
                    steps = ans.steps,
                    alts = ans.alts,
                    previewFen = ans.previewFen,
                    previewUcis = ans.previewUcis,
                    followUps = ans.followUps,
                )
            }
        }
    }

}
