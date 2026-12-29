package com.chesscoach.app.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.ui.theme.StudioColorTokens

/**
 * Semantic board arrow categories.
 * Adding a new arrow overlay in the future only requires adding an enum entry here
 * and a style/visibility rule inside [ArrowLayerRegistry].
 */
enum class ArrowKind(val wireName: String) {
    SUGGESTION("suggestion"),
    THREAT("threat"),
    MISTAKE("mistake"),
    HINT("hint"),
    PREVIEW("preview"),
    BOOK("book"),
    CUSTOM("custom");

    companion object {
        fun resolve(rawKind: String, fallbackColorHex: String): ArrowKind {
            val normalized = rawKind.trim().lowercase()
            if (normalized.isNotEmpty()) {
                entries.firstOrNull { it.wireName == normalized }?.let { return it }
            }
            val hex = fallbackColorHex.trim().lowercase()
            return when {
                hex.startsWith("#ea4b") || hex.startsWith("#c039") -> THREAT
                hex.startsWith("#e677") -> THREAT
                hex.startsWith("#4fb8") || hex.startsWith("#2f9e") -> SUGGESTION
                else -> CUSTOM
            }
        }
    }
}

/** Visual rendering specification for a single [ArrowKind] layer. */
@Immutable
data class ArrowLayerStyle(
    val strokeWidthRatio: Float,
    val headLenRatio: Float,
    val headHalfRatio: Float,
    val alpha: Float,
    val dashed: Boolean = false,
    val zOrder: Int = 0,
    val colorResolver: ((StudioColorTokens) -> Color)? = null,
)

/** User preferences governing which typed arrow layers are painted on boards. */
@Immutable
data class ArrowPreferences(
    val masterEnabled: Boolean = true,
    val showSuggestions: Boolean = true,
    val showHints: Boolean = true,
    val showThreats: Boolean = true,
    val showMistakes: Boolean = true,
    val showBook: Boolean = true,
    val showPreviews: Boolean = true,
    val autoHint: Boolean = false,
    val opacityScale: Float = 1f,
) {
    fun summaryLabel(): String = when {
        !masterEnabled -> if (autoHint) "Arrows off · Auto-hint" else "Off"
        else -> {
            val active = buildList {
                if (showSuggestions) add("Suggestions")
                if (showHints) add("Hints")
                if (showThreats) add("Threats")
                if (showMistakes) add("Mistakes")
                if (showBook) add("Book")
                if (showPreviews) add("Previews")
                if (autoHint) add("Auto-hint")
            }
            if (active.isEmpty()) "None selected" else active.joinToString(" · ")
        }
    }
}

/** CompositionLocal supplying active arrow-layer preferences to every board. */
val LocalArrowPreferences = staticCompositionLocalOf { ArrowPreferences() }

/**
 * Single registry owning arrow layer filtering, deduplication, z-ordering, and styles.
 */
object ArrowLayerRegistry {
    private val styles: Map<ArrowKind, ArrowLayerStyle> = mapOf(
        ArrowKind.THREAT to ArrowLayerStyle(
            strokeWidthRatio = 0.11f,
            headLenRatio = 0.30f,
            headHalfRatio = 0.18f,
            alpha = 0.78f,
            dashed = true,
            zOrder = 1,
            colorResolver = { it.warning },
        ),
        ArrowKind.MISTAKE to ArrowLayerStyle(
            strokeWidthRatio = 0.12f,
            headLenRatio = 0.31f,
            headHalfRatio = 0.18f,
            alpha = 0.80f,
            dashed = false,
            zOrder = 2,
            colorResolver = { it.danger },
        ),
        ArrowKind.BOOK to ArrowLayerStyle(
            strokeWidthRatio = 0.12f,
            headLenRatio = 0.32f,
            headHalfRatio = 0.19f,
            alpha = 0.84f,
            dashed = false,
            zOrder = 3,
            colorResolver = { it.book },
        ),
        ArrowKind.PREVIEW to ArrowLayerStyle(
            strokeWidthRatio = 0.12f,
            headLenRatio = 0.32f,
            headHalfRatio = 0.19f,
            alpha = 0.86f,
            dashed = false,
            zOrder = 4,
            colorResolver = { it.info },
        ),
        ArrowKind.SUGGESTION to ArrowLayerStyle(
            strokeWidthRatio = 0.13f,
            headLenRatio = 0.34f,
            headHalfRatio = 0.20f,
            alpha = 0.88f,
            dashed = false,
            zOrder = 5,
            colorResolver = null, // preserves MultiPV primary/secondary/tertiary colors
        ),
        ArrowKind.HINT to ArrowLayerStyle(
            strokeWidthRatio = 0.14f,
            headLenRatio = 0.35f,
            headHalfRatio = 0.21f,
            alpha = 0.92f,
            dashed = false,
            zOrder = 6,
            colorResolver = { it.accent },
        ),
        ArrowKind.CUSTOM to ArrowLayerStyle(
            strokeWidthRatio = 0.13f,
            headLenRatio = 0.34f,
            headHalfRatio = 0.20f,
            alpha = 0.86f,
            dashed = false,
            zOrder = 3,
            colorResolver = null,
        ),
    )

    fun styleFor(kind: ArrowKind): ArrowLayerStyle = styles[kind] ?: styles.getValue(ArrowKind.CUSTOM)

    fun isVisible(kind: ArrowKind, prefs: ArrowPreferences): Boolean {
        if (!prefs.masterEnabled) return false
        return when (kind) {
            ArrowKind.SUGGESTION -> prefs.showSuggestions
            ArrowKind.HINT -> prefs.showHints
            ArrowKind.BOOK -> prefs.showBook
            ArrowKind.THREAT -> prefs.showThreats
            ArrowKind.MISTAKE -> prefs.showMistakes
            ArrowKind.PREVIEW -> prefs.showPreviews
            ArrowKind.CUSTOM -> true
        }
    }

    /** Returns deduplicated, visible arrows sorted low-to-high by zOrder. */
    fun filterAndSort(arrows: List<ArrowDto>, prefs: ArrowPreferences): List<Pair<ArrowDto, ArrowKind>> {
        if (!prefs.masterEnabled || arrows.isEmpty()) return emptyList()
        val seen = HashSet<Triple<Int, Int, ArrowKind>>()
        return arrows.mapNotNull { dto ->
            if (dto.from !in 0..63 || dto.to !in 0..63 || dto.from == dto.to) return@mapNotNull null
            val kind = ArrowKind.resolve(dto.kind, dto.color)
            if (!isVisible(kind, prefs)) return@mapNotNull null
            val key = Triple(dto.from, dto.to, kind)
            if (!seen.add(key)) return@mapNotNull null
            dto to kind
        }.sortedBy { styleFor(it.second).zOrder }
    }
}
