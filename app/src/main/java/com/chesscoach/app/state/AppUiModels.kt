package com.chesscoach.app.state

import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.nativebridge.OpeningPunishDto

enum class AppTab(val label: String) {
    PLAY("Play"),
    LEARN("Learn"),
    TRAIN("Train"),
    PROGRESS("Progress"),
}

enum class PlayPanelTab(val label: String) {
    SUMMARY("Summary"),
    COACH("Coach"),
    MOVES("Moves"),
    ASK("Ask"),
}

enum class TrainSection(val label: String) {
    PUZZLES("Puzzles"),
    REPERTOIRE("Openings"),
    QUIZ("Quiz"),
    MISTAKES("My mistakes"),
    THREATS("Spot the threat"),
    OPENINGS("Repair"),
}

enum class OpeningTrainerMode(val label: String) {
    HUB("Hub"),
    BRANCH_SPAR("Sparring"),
    TRAPS("Traps"),
    MOVE_QUIZ("Move quiz"),
    CONCEPT_CHECK("Concepts"),
}

enum class OpeningSparStyle(val label: String) {
    LEARN("Learn"),
    SPAR("Spar"),
    SURPRISE("Surprise"),
}

sealed interface OpeningPunishUiState {
    data object Idle : OpeningPunishUiState
    data class Loading(val requestId: Int) : OpeningPunishUiState
    data object EngineWarming : OpeningPunishUiState
    data class Ready(val result: OpeningPunishDto) : OpeningPunishUiState
    data class Error(val message: String) : OpeningPunishUiState
}

data class PendingConfirmMove(
    val from: Int,
    val to: Int,
    val promoChar: Char?,
    val uci: String,
    val prevFen: String,
)

data class PendingSafetyWarning(
    val uci: String,
    val prevFen: String,
)

data class ActiveMistakeDeckSession(
    val queue: List<MistakeDrillItem>,
    val index: Int,
    val updateSchedule: Boolean,
    val fromCurrentGame: Boolean,
) {
    val current: MistakeDrillItem? get() = queue.getOrNull(index)
}
