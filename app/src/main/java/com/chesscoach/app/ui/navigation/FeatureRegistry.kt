package com.chesscoach.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/** Live counters surfaced by Home Hub tiles without coupling cards to ViewModel. */
@Immutable
data class HomeBadgeCounts(
    val dueMistakes: Int = 0,
    val repertoireMastered: Int = 0,
    val repertoireTotal: Int = 0,
    val lessonsDone: Int = 0,
    val lessonsTotal: Int = 0,
    val savedGames: Int = 0,
    val hasLevelSuggestion: Boolean = false,
)

/** Declarative definition of a Home Hub feature tile. */
@Immutable
data class FeatureEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badgeProvider: (HomeBadgeCounts) -> Pair<String?, Boolean>,
    val action: FeatureAction,
)

/** Declarative quick action displayed in the Home Hub quick-start row. */
@Immutable
data class QuickActionEntry(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeProvider: (HomeBadgeCounts) -> String? = { null },
    val action: FeatureAction,
)

sealed interface FeatureAction {
    data class OpenRoute(val route: AppRoute) : FeatureAction
    data object OpenSavedGames : FeatureAction
    data object OpenPasteImport : FeatureAction
    data object OpenMistakeDrills : FeatureAction
    data object OpenRepertoire : FeatureAction
    data object OpenPuzzles : FeatureAction
    data object OpenQuiz : FeatureAction
}

/**
 * SINGLE FEATURE REGISTRY.
 * Adding, reordering, or removing a top-level feature in the future only
 * requires editing this list plus its corresponding screen/route.
 */
object FeatureRegistry {
    val primaryTiles: List<FeatureEntry> = listOf(
        FeatureEntry(
            id = "train",
            title = "Train",
            subtitle = "Puzzles, openings & drills",
            icon = Icons.Outlined.Extension,
            badgeProvider = { b ->
                if (b.dueMistakes > 0) "${b.dueMistakes} due" to true else null to false
            },
            action = FeatureAction.OpenPuzzles,
        ),
        FeatureEntry(
            id = "learn",
            title = "Learn",
            subtitle = "Guided curriculum",
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            badgeProvider = { b ->
                if (b.lessonsTotal > 0) "${b.lessonsDone}/${b.lessonsTotal}" to false else null to false
            },
            action = FeatureAction.OpenRoute(AppRoute.Learn),
        ),
        FeatureEntry(
            id = "progress",
            title = "Progress",
            subtitle = "Trends & weak spots",
            icon = Icons.Outlined.BarChart,
            badgeProvider = { b ->
                if (b.hasLevelSuggestion) "Level up" to true else null to false
            },
            action = FeatureAction.OpenRoute(AppRoute.Progress),
        ),
        FeatureEntry(
            id = "library",
            title = "Games",
            subtitle = "Saved & reviewed",
            icon = Icons.Outlined.FolderOpen,
            badgeProvider = { b ->
                if (b.savedGames > 0) "${b.savedGames}" to false else null to false
            },
            action = FeatureAction.OpenSavedGames,
        ),
    )

    val quickActions: List<QuickActionEntry> = listOf(
        QuickActionEntry(
            id = "quick_puzzles",
            label = "Puzzles",
            icon = Icons.Outlined.Extension,
            action = FeatureAction.OpenPuzzles,
        ),
        QuickActionEntry(
            id = "quick_quiz",
            label = "Quiz",
            icon = Icons.Outlined.Quiz,
            action = FeatureAction.OpenQuiz,
        ),
        QuickActionEntry(
            id = "quick_mistakes",
            label = "Mistakes",
            icon = Icons.Outlined.Psychology,
            badgeProvider = { b -> if (b.dueMistakes > 0) "${b.dueMistakes}" else null },
            action = FeatureAction.OpenMistakeDrills,
        ),
        QuickActionEntry(
            id = "quick_import",
            label = "Import",
            icon = Icons.Outlined.UploadFile,
            action = FeatureAction.OpenPasteImport,
        ),
    )
}
