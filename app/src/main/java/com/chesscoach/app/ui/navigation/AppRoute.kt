package com.chesscoach.app.ui.navigation

import androidx.compose.runtime.Immutable
import com.chesscoach.app.state.TrainSection

/**
 * Typed full-screen destinations for the entire app.
 * Home is the root hub; every other route opens full-screen without a
 * persistent bottom navigation bar competing with boards or lessons.
 */
@Immutable
sealed interface AppRoute {
    val label: String

    data object Home : AppRoute {
        override val label: String = "Chess Coach"
    }

    data object PlayReview : AppRoute {
        override val label: String = "Play & Review"
    }

    data class Train(val initialSection: TrainSection? = null) : AppRoute {
        override val label: String = "Train"
    }

    data object Learn : AppRoute {
        override val label: String = "Learn"
    }

    data object Progress : AppRoute {
        override val label: String = "Progress"
    }

    data object Settings : AppRoute {
        override val label: String = "Settings"
    }
}

/**
 * Single typed modal/dialog slot replacing scattered boolean flags.
 */
@Immutable
sealed interface AppModal {
    data object PastePgn : AppModal
    data class ChooseSide(val pgnText: String) : AppModal
    data object SetFen : AppModal
    data object ExampleGames : AppModal
}
