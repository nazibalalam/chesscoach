package com.chesscoach.app.state

import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.FocusOutcome
import com.chesscoach.app.nativebridge.ProgressBridge
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.ui.components.isFlaggedCls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Tracks user progress metrics, single focus goal, and focus outcome banner. */
class ProgressController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
) {
    val progress: StateFlow<ProgressDto> = state.progress
    val activeFocus: StateFlow<FocusInfo?> = state.activeFocus
    val focusOutcome: StateFlow<FocusOutcome?> = state.focusOutcome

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
            val prog = ProgressBridge.get()
            state._progress.value = prog
            state._activeFocus.value = computeActiveFocus(prog)
            updateFocusOutcome(state._snapshot.value)
        }
    }
}
