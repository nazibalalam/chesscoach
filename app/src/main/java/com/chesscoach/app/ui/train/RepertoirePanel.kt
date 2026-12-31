package com.chesscoach.app.ui.train

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import com.chesscoach.app.state.OpeningTrainerMode

@Composable
fun RepertoirePanel(
    state: TrainUiState,
    actions: TrainActions,
) {
    BackHandler(enabled = state.openingMode != OpeningTrainerMode.HUB) {
        actions.onOpenOpeningHub()
    }

    when (state.openingMode) {
        OpeningTrainerMode.HUB -> {
            OpeningTrainerHub(
                hub = state.openingHub,
                blunderCheckEnabled = state.openingBlunderCheck,
                onToggleBlunderCheck = actions::onSetOpeningBlunderCheck,
                onOpenFamily = actions::onOpenOpeningFamily,
                onStartTraps = actions::onStartOpeningTraps,
                onStartQuizzes = actions::onStartOpeningQuizzes,
                onStartConcepts = actions::onStartOpeningConcepts,
                onResetProgress = actions::onResetOpeningProgress,
            )
        }
        OpeningTrainerMode.BRANCH_SPAR -> {
            val fam = state.activeOpeningFamily
            if (fam != null) {
                OpeningBranchSparView(
                    family = fam,
                    style = state.openingSparStyle,
                    blunderCheckEnabled = state.openingBlunderCheck,
                    punishState = state.openingPunishState,
                    actions = actions,
                )
            } else {
                actions.onOpenOpeningHub()
            }
        }
        OpeningTrainerMode.TRAPS -> {
            OpeningTrapView(
                traps = state.openingTraps,
                trapStreak = state.openingHub.trapStreak,
                punishState = state.openingPunishState,
                actions = actions,
            )
        }
        OpeningTrainerMode.MOVE_QUIZ -> {
            OpeningQuizView(
                quizzes = state.openingQuizzes,
                totalAccuracyPct = state.openingHub.quizAccuracyPct,
                totalAttempts = state.openingHub.quizAttempts,
                actions = actions,
            )
        }
        OpeningTrainerMode.CONCEPT_CHECK -> {
            OpeningConceptView(
                concepts = state.openingConcepts,
                totalAccuracyPct = state.openingHub.conceptAccuracyPct,
                totalAttempts = state.openingHub.conceptAttempts,
                actions = actions,
            )
        }
    }
}
