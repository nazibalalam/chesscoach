package com.chesscoach.app.state

import com.chesscoach.app.data.MistakeDrillItem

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
    QUIZ("Quiz"),
    MISTAKES("My mistakes"),
    THREATS("Spot the threat"),
    OPENINGS("Opening repair"),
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
