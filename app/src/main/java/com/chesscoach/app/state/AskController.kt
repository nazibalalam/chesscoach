package com.chesscoach.app.state

import com.chesscoach.app.nativebridge.AskBridge
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.BridgeOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manages Ask the Coach Q&A routing (instant engine-free vs Stockfish-backed). */
class AskController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
) {
    val history: StateFlow<List<AskChatItem>> = state.askHistory
    val loading: StateFlow<Boolean> = state.askLoading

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
            val outcome = if (AskBridge.needsEngine(trimmed)) {
                withContext(runtime.coachDispatcher) { AskBridge.ask(sid, trimmed) }
            } else {
                AskBridge.ask(sid, trimmed)
            }
            if (!state.isCurrentSession(sid)) {
                state._askLoading.value = false
                return@launch
            }
            when (outcome) {
                is BridgeOutcome.Ok -> {
                    outcome.value.snapshot?.let(state::applySnapshot)
                    val ans = outcome.value.answer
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
                BridgeOutcome.Cancelled, BridgeOutcome.Skipped -> {
                    state._askLoading.value = false
                }
                is BridgeOutcome.Err -> {
                    state._askLoading.value = false
                    state._toast.value = outcome.message
                }
            }
        }
    }
}
