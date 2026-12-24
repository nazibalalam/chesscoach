package com.chesscoach.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "chesscoach_settings")

data class CoachSettings(
    val depth: Int = 12,          // Quick=10, Standard=12, Deep=16
    val threads: Int = 2,         // Fixed for mobile (Task 8)
    val hashMb: Int = 64,         // Fixed for mobile (Task 8)
    val oppMs: Int = 450,         // Fixed for mobile (Task 8)
    val oppElo: Int = 1400,
    val level: Int = 0,           // 0 Beginner, 1 Intermediate, 2 Advanced
    val liveCoaching: Boolean = true,
    val showArrows: Boolean = true,
    val explainTerms: Boolean = true,
    val confirmMove: Boolean = false, // Task 20: Play mode only, default off
    val themePreset: String = "slate_dark",
    val accentId: String = "emerald",
    val boardPaletteId: String = "forest",
    val dismissedSuggestedLevel: Int = -1,  // Task 11
) {
    fun normalized(): CoachSettings = copy(
        depth = when {
            depth <= 10 -> 10
            depth <= 14 -> 12
            else -> 16
        },
        threads = 2,
        hashMb = 64,
        oppMs = 450,
        oppElo = oppElo.coerceIn(800, 3000),
        level = level.coerceIn(0, 2),
        themePreset = com.chesscoach.app.ui.theme.ThemePreset.fromId(themePreset).id,
        accentId = com.chesscoach.app.ui.theme.AccentOption.fromId(accentId).id,
        boardPaletteId = com.chesscoach.app.ui.theme.BoardPalette.fromId(boardPaletteId).id,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("depth", depth)
        put("oppElo", oppElo)
        put("level", level)
        put("liveCoaching", liveCoaching)
        put("showArrows", showArrows)
        put("explainTerms", explainTerms)
        put("confirmMove", confirmMove)
        put("themePreset", themePreset)
        put("accentId", accentId)
        put("boardPaletteId", boardPaletteId)
        put("dismissedSuggestedLevel", dismissedSuggestedLevel)
    }

    companion object {
        fun fromJson(o: JSONObject): CoachSettings = CoachSettings(
            depth = o.optInt("depth", 12),
            threads = 2,
            hashMb = 64,
            oppMs = 450,
            oppElo = o.optInt("oppElo", 1400),
            level = o.optInt("level", 0),
            liveCoaching = o.optBoolean("liveCoaching", true),
            showArrows = o.optBoolean("showArrows", true),
            explainTerms = o.optBoolean("explainTerms", true),
            confirmMove = o.optBoolean("confirmMove", false),
            themePreset = o.optString("themePreset", "slate_dark"),
            accentId = o.optString("accentId", "emerald"),
            boardPaletteId = o.optString("boardPaletteId", "forest"),
            dismissedSuggestedLevel = o.optInt("dismissedSuggestedLevel", -1),
        ).normalized()
    }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEPTH = intPreferencesKey("depth")
        val OPP_ELO = intPreferencesKey("opp_elo")
        val LEVEL = intPreferencesKey("level")
        val LIVE_COACHING = booleanPreferencesKey("live_coaching")
        val SHOW_ARROWS = booleanPreferencesKey("show_arrows")
        val EXPLAIN_TERMS = booleanPreferencesKey("explain_terms")
        val CONFIRM_MOVE = booleanPreferencesKey("confirm_move")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val BOARD_PALETTE_ID = stringPreferencesKey("board_palette_id")
        val DISMISSED_SUGGESTED_LEVEL = intPreferencesKey("dismissed_suggested_level")
    }

    private fun readFrom(p: Preferences): CoachSettings = CoachSettings(
        depth = p[Keys.DEPTH] ?: 12,
        threads = 2,
        hashMb = 64,
        oppMs = 450,
        oppElo = p[Keys.OPP_ELO] ?: 1400,
        level = p[Keys.LEVEL] ?: 0,
        liveCoaching = p[Keys.LIVE_COACHING] ?: true,
        showArrows = p[Keys.SHOW_ARROWS] ?: true,
        explainTerms = p[Keys.EXPLAIN_TERMS] ?: true,
        confirmMove = p[Keys.CONFIRM_MOVE] ?: false,
        themePreset = p[Keys.THEME_PRESET] ?: "slate_dark",
        accentId = p[Keys.ACCENT_ID] ?: "emerald",
        boardPaletteId = p[Keys.BOARD_PALETTE_ID] ?: "forest",
        dismissedSuggestedLevel = p[Keys.DISMISSED_SUGGESTED_LEVEL] ?: -1,
    ).normalized()

    val settingsFlow: Flow<CoachSettings> = context.dataStore.data.map(::readFrom)

    suspend fun current(): CoachSettings = settingsFlow.first()

    suspend fun update(transform: (CoachSettings) -> CoachSettings) {
        context.dataStore.edit { p ->
            val next = transform(readFrom(p)).normalized()
            p[Keys.DEPTH] = next.depth
            p[Keys.OPP_ELO] = next.oppElo
            p[Keys.LEVEL] = next.level
            p[Keys.LIVE_COACHING] = next.liveCoaching
            p[Keys.SHOW_ARROWS] = next.showArrows
            p[Keys.EXPLAIN_TERMS] = next.explainTerms
            p[Keys.CONFIRM_MOVE] = next.confirmMove
            p[Keys.THEME_PRESET] = next.themePreset
            p[Keys.ACCENT_ID] = next.accentId
            p[Keys.BOARD_PALETTE_ID] = next.boardPaletteId
            p[Keys.DISMISSED_SUGGESTED_LEVEL] = next.dismissedSuggestedLevel
        }
    }

    suspend fun replaceAll(settings: CoachSettings) {
        update { settings.normalized() }
    }
}
