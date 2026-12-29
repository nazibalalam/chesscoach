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
    val depth: Int = 12,               // 8..22 (presets: Quick=10, Standard=12, Deep=16, Max=20)
    val threads: Int = 1,              // 1..4 (lite-single defaults to 1)
    val hashMb: Int = 32,              // 16, 32, 64, 128, 256 MB
    val oppMs: Int = 450,              // 100..15000 ms (synced with cvcDelayMs)
    val oppElo: Int = 1400,            // 800..3190
    val limitStrength: Boolean = true, // false = full Stockfish strength
    val whiteElo: Int = 1400,          // 800..3190 (per-side White CPU Elo)
    val blackElo: Int = 1400,          // 800..3190 (per-side Black CPU Elo)
    val whiteLimitStrength: Boolean = true,
    val blackLimitStrength: Boolean = true,
    val cvcAutoPlay: Boolean = true,   // Auto-advance computer turns in CvC
    val cvcDelayMs: Int = 450,         // 100..15000 ms (synced with oppMs)
    val multiPv: Int = 3,              // 1..5 candidate lines
    val searchTimeMs: Int = 0,         // 0 = use depth, else 100..15000 ms per move
    val level: Int = 0,                // 0 Beginner, 1 Intermediate, 2 Advanced
    val liveCoaching: Boolean = true,
    val showArrows: Boolean = true,
    val showSuggestionArrows: Boolean = true,
    val showHintArrows: Boolean = true,
    val showThreatArrows: Boolean = true,
    val showMistakeArrows: Boolean = true,
    val showBookArrows: Boolean = true,
    val showPreviewArrows: Boolean = true,
    val autoHint: Boolean = false,
    val autoHintShowArrow: Boolean = false,
    val arrowOpacity: Int = 88,        // 50..100 %
    val explainTerms: Boolean = true,
    val confirmMove: Boolean = false,  // Play mode only, default off
    val moveAnimationsEnabled: Boolean = true,
    val ambientAnimationsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val pieceSet: String = "classic",  // classic, modern_flat, high_contrast, bold_classic
    val themePreset: String = "slate_dark",
    val accentId: String = "emerald",
    val boardPaletteId: String = "forest",
    val dismissedSuggestedLevel: Int = -1,
) {
    fun normalized(): CoachSettings = copy(
        depth = depth.coerceIn(8, 22),
        threads = threads.coerceIn(1, 4),
        hashMb = normalizeHashMb(hashMb),
        oppMs = oppMs.coerceIn(100, 15000),
        oppElo = oppElo.coerceIn(800, 3190),
        whiteElo = whiteElo.coerceIn(800, 3190),
        blackElo = blackElo.coerceIn(800, 3190),
        cvcDelayMs = oppMs.coerceIn(100, 15000),
        multiPv = multiPv.coerceIn(1, 5),
        searchTimeMs = if (searchTimeMs <= 0) 0 else searchTimeMs.coerceIn(100, 15000),
        arrowOpacity = arrowOpacity.coerceIn(50, 100),
        level = level.coerceIn(0, 2),
        pieceSet = com.chesscoach.app.ui.components.PieceSet.fromId(pieceSet).id,
        themePreset = com.chesscoach.app.ui.theme.ThemePreset.fromId(themePreset).id,
        accentId = com.chesscoach.app.ui.theme.AccentOption.fromId(accentId).id,
        boardPaletteId = com.chesscoach.app.ui.theme.BoardPalette.fromId(boardPaletteId).id,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("depth", depth)
        put("threads", threads)
        put("hashMb", hashMb)
        put("oppMs", oppMs)
        put("oppElo", oppElo)
        put("limitStrength", limitStrength)
        put("whiteElo", whiteElo)
        put("blackElo", blackElo)
        put("whiteLimitStrength", whiteLimitStrength)
        put("blackLimitStrength", blackLimitStrength)
        put("cvcAutoPlay", cvcAutoPlay)
        put("cvcDelayMs", cvcDelayMs)
        put("multiPv", multiPv)
        put("searchTimeMs", searchTimeMs)
        put("level", level)
        put("liveCoaching", liveCoaching)
        put("showArrows", showArrows)
        put("showSuggestionArrows", showSuggestionArrows)
        put("showHintArrows", showHintArrows)
        put("showThreatArrows", showThreatArrows)
        put("showMistakeArrows", showMistakeArrows)
        put("showBookArrows", showBookArrows)
        put("showPreviewArrows", showPreviewArrows)
        put("autoHint", autoHint)
        put("autoHintShowArrow", autoHintShowArrow)
        put("arrowOpacity", arrowOpacity)
        put("explainTerms", explainTerms)
        put("confirmMove", confirmMove)
        put("moveAnimationsEnabled", moveAnimationsEnabled)
        put("ambientAnimationsEnabled", ambientAnimationsEnabled)
        put("soundEnabled", soundEnabled)
        put("hapticsEnabled", hapticsEnabled)
        put("pieceSet", pieceSet)
        put("themePreset", themePreset)
        put("accentId", accentId)
        put("boardPaletteId", boardPaletteId)
        put("dismissedSuggestedLevel", dismissedSuggestedLevel)
    }

    companion object {
        val allowedHashSizes = listOf(16, 32, 64, 128, 256)
        val allowedCvcDelays = listOf(150, 450, 1000, 2000, 5000, 10000, 15000)

        private fun normalizeHashMb(value: Int): Int =
            allowedHashSizes.minByOrNull { kotlin.math.abs(it - value) } ?: 32

        fun fromJson(o: JSONObject): CoachSettings {
            val loadedOppMs = o.optInt("oppMs", o.optInt("cvcDelayMs", 450)).coerceIn(100, 15000)
            return CoachSettings(
            depth = o.optInt("depth", 12),
            threads = o.optInt("threads", 1),
            hashMb = o.optInt("hashMb", 32),
            oppMs = loadedOppMs,
            oppElo = o.optInt("oppElo", 1400),
            limitStrength = o.optBoolean("limitStrength", true),
            whiteElo = o.optInt("whiteElo", o.optInt("oppElo", 1400)),
            blackElo = o.optInt("blackElo", o.optInt("oppElo", 1400)),
            whiteLimitStrength = o.optBoolean("whiteLimitStrength", o.optBoolean("limitStrength", true)),
            blackLimitStrength = o.optBoolean("blackLimitStrength", o.optBoolean("limitStrength", true)),
            cvcAutoPlay = o.optBoolean("cvcAutoPlay", true),
            cvcDelayMs = loadedOppMs,
            multiPv = o.optInt("multiPv", 3),
            searchTimeMs = o.optInt("searchTimeMs", 0),
            level = o.optInt("level", 0),
            liveCoaching = o.optBoolean("liveCoaching", true),
            showArrows = o.optBoolean("showArrows", true),
            showSuggestionArrows = o.optBoolean("showSuggestionArrows", true),
            showHintArrows = o.optBoolean("showHintArrows", true),
            showThreatArrows = o.optBoolean("showThreatArrows", true),
            showMistakeArrows = o.optBoolean("showMistakeArrows", true),
            showBookArrows = o.optBoolean("showBookArrows", true),
            showPreviewArrows = o.optBoolean("showPreviewArrows", true),
            autoHint = o.optBoolean("autoHint", false),
            autoHintShowArrow = o.optBoolean("autoHintShowArrow", false),
            arrowOpacity = o.optInt("arrowOpacity", 88),
            explainTerms = o.optBoolean("explainTerms", true),
            confirmMove = o.optBoolean("confirmMove", false),
            moveAnimationsEnabled = o.optBoolean("moveAnimationsEnabled", true),
            ambientAnimationsEnabled = o.optBoolean("ambientAnimationsEnabled", true),
            soundEnabled = o.optBoolean("soundEnabled", true),
            hapticsEnabled = o.optBoolean("hapticsEnabled", true),
            pieceSet = o.optString("pieceSet", "classic"),
            themePreset = o.optString("themePreset", "slate_dark"),
            accentId = o.optString("accentId", "emerald"),
            boardPaletteId = o.optString("boardPaletteId", "forest"),
            dismissedSuggestedLevel = o.optInt("dismissedSuggestedLevel", -1),
            ).normalized()
        }
    }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEPTH = intPreferencesKey("depth")
        val THREADS = intPreferencesKey("threads")
        val HASH_MB = intPreferencesKey("hash_mb")
        val OPP_MS = intPreferencesKey("opp_ms")
        val OPP_ELO = intPreferencesKey("opp_elo")
        val LIMIT_STRENGTH = booleanPreferencesKey("limit_strength")
        val WHITE_ELO = intPreferencesKey("white_elo")
        val BLACK_ELO = intPreferencesKey("black_elo")
        val WHITE_LIMIT_STRENGTH = booleanPreferencesKey("white_limit_strength")
        val BLACK_LIMIT_STRENGTH = booleanPreferencesKey("black_limit_strength")
        val CVC_AUTO_PLAY = booleanPreferencesKey("cvc_auto_play")
        val CVC_DELAY_MS = intPreferencesKey("cvc_delay_ms")
        val MULTI_PV = intPreferencesKey("multi_pv")
        val SEARCH_TIME_MS = intPreferencesKey("search_time_ms")
        val LEVEL = intPreferencesKey("level")
        val LIVE_COACHING = booleanPreferencesKey("live_coaching")
        val SHOW_ARROWS = booleanPreferencesKey("show_arrows")
        val SHOW_SUGGESTION_ARROWS = booleanPreferencesKey("show_suggestion_arrows")
        val SHOW_HINT_ARROWS = booleanPreferencesKey("show_hint_arrows")
        val SHOW_THREAT_ARROWS = booleanPreferencesKey("show_threat_arrows")
        val SHOW_MISTAKE_ARROWS = booleanPreferencesKey("show_mistake_arrows")
        val SHOW_BOOK_ARROWS = booleanPreferencesKey("show_book_arrows")
        val SHOW_PREVIEW_ARROWS = booleanPreferencesKey("show_preview_arrows")
        val AUTO_HINT = booleanPreferencesKey("auto_hint")
        val AUTO_HINT_SHOW_ARROW = booleanPreferencesKey("auto_hint_show_arrow")
        val ARROW_OPACITY = intPreferencesKey("arrow_opacity")
        val EXPLAIN_TERMS = booleanPreferencesKey("explain_terms")
        val CONFIRM_MOVE = booleanPreferencesKey("confirm_move")
        val MOVE_ANIMATIONS = booleanPreferencesKey("move_animations")
        val AMBIENT_ANIMATIONS = booleanPreferencesKey("ambient_animations")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PIECE_SET = stringPreferencesKey("piece_set")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val BOARD_PALETTE_ID = stringPreferencesKey("board_palette_id")
        val DISMISSED_SUGGESTED_LEVEL = intPreferencesKey("dismissed_suggested_level")
    }

    private fun readFrom(p: Preferences): CoachSettings = CoachSettings(
        depth = p[Keys.DEPTH] ?: 12,
        threads = p[Keys.THREADS] ?: 1,
        hashMb = p[Keys.HASH_MB] ?: 32,
        oppMs = p[Keys.OPP_MS] ?: 450,
        oppElo = p[Keys.OPP_ELO] ?: 1400,
        limitStrength = p[Keys.LIMIT_STRENGTH] ?: true,
        whiteElo = p[Keys.WHITE_ELO] ?: (p[Keys.OPP_ELO] ?: 1400),
        blackElo = p[Keys.BLACK_ELO] ?: (p[Keys.OPP_ELO] ?: 1400),
        whiteLimitStrength = p[Keys.WHITE_LIMIT_STRENGTH] ?: (p[Keys.LIMIT_STRENGTH] ?: true),
        blackLimitStrength = p[Keys.BLACK_LIMIT_STRENGTH] ?: (p[Keys.LIMIT_STRENGTH] ?: true),
        cvcAutoPlay = p[Keys.CVC_AUTO_PLAY] ?: true,
        cvcDelayMs = p[Keys.OPP_MS] ?: (p[Keys.CVC_DELAY_MS] ?: 450),
        multiPv = p[Keys.MULTI_PV] ?: 3,
        searchTimeMs = p[Keys.SEARCH_TIME_MS] ?: 0,
        level = p[Keys.LEVEL] ?: 0,
        liveCoaching = p[Keys.LIVE_COACHING] ?: true,
        showArrows = p[Keys.SHOW_ARROWS] ?: true,
        showSuggestionArrows = p[Keys.SHOW_SUGGESTION_ARROWS] ?: true,
        showHintArrows = p[Keys.SHOW_HINT_ARROWS] ?: true,
        showThreatArrows = p[Keys.SHOW_THREAT_ARROWS] ?: true,
        showMistakeArrows = p[Keys.SHOW_MISTAKE_ARROWS] ?: true,
        showBookArrows = p[Keys.SHOW_BOOK_ARROWS] ?: true,
        showPreviewArrows = p[Keys.SHOW_PREVIEW_ARROWS] ?: true,
        autoHint = p[Keys.AUTO_HINT] ?: false,
        autoHintShowArrow = p[Keys.AUTO_HINT_SHOW_ARROW] ?: false,
        arrowOpacity = p[Keys.ARROW_OPACITY] ?: 88,
        explainTerms = p[Keys.EXPLAIN_TERMS] ?: true,
        confirmMove = p[Keys.CONFIRM_MOVE] ?: false,
        moveAnimationsEnabled = p[Keys.MOVE_ANIMATIONS] ?: true,
        ambientAnimationsEnabled = p[Keys.AMBIENT_ANIMATIONS] ?: true,
        soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
        hapticsEnabled = p[Keys.HAPTICS_ENABLED] ?: true,
        pieceSet = p[Keys.PIECE_SET] ?: "classic",
        themePreset = p[Keys.THEME_PRESET] ?: "slate_dark",
        accentId = p[Keys.ACCENT_ID] ?: "emerald",
        boardPaletteId = p[Keys.BOARD_PALETTE_ID] ?: "forest",
        dismissedSuggestedLevel = p[Keys.DISMISSED_SUGGESTED_LEVEL] ?: -1,
    ).normalized()

    val settingsFlow: Flow<CoachSettings> = context.dataStore.data.map(::readFrom)

    suspend fun current(): CoachSettings = settingsFlow.first()

    suspend fun update(transform: (CoachSettings) -> CoachSettings) {
        context.dataStore.edit { p ->
            val prev = readFrom(p)
            val raw = transform(prev)
            val syncedMs = when {
                raw.cvcDelayMs != prev.cvcDelayMs -> raw.cvcDelayMs
                raw.oppMs != prev.oppMs -> raw.oppMs
                else -> raw.oppMs
            }.coerceIn(100, 15000)
            val next = raw.copy(oppMs = syncedMs, cvcDelayMs = syncedMs).normalized()
            p[Keys.DEPTH] = next.depth
            p[Keys.THREADS] = next.threads
            p[Keys.HASH_MB] = next.hashMb
            p[Keys.OPP_MS] = next.oppMs
            p[Keys.OPP_ELO] = next.oppElo
            p[Keys.LIMIT_STRENGTH] = next.limitStrength
            p[Keys.WHITE_ELO] = next.whiteElo
            p[Keys.BLACK_ELO] = next.blackElo
            p[Keys.WHITE_LIMIT_STRENGTH] = next.whiteLimitStrength
            p[Keys.BLACK_LIMIT_STRENGTH] = next.blackLimitStrength
            p[Keys.CVC_AUTO_PLAY] = next.cvcAutoPlay
            p[Keys.CVC_DELAY_MS] = next.cvcDelayMs
            p[Keys.MULTI_PV] = next.multiPv
            p[Keys.SEARCH_TIME_MS] = next.searchTimeMs
            p[Keys.LEVEL] = next.level
            p[Keys.LIVE_COACHING] = next.liveCoaching
            p[Keys.SHOW_ARROWS] = next.showArrows
            p[Keys.SHOW_SUGGESTION_ARROWS] = next.showSuggestionArrows
            p[Keys.SHOW_HINT_ARROWS] = next.showHintArrows
            p[Keys.SHOW_THREAT_ARROWS] = next.showThreatArrows
            p[Keys.SHOW_MISTAKE_ARROWS] = next.showMistakeArrows
            p[Keys.SHOW_BOOK_ARROWS] = next.showBookArrows
            p[Keys.SHOW_PREVIEW_ARROWS] = next.showPreviewArrows
            p[Keys.AUTO_HINT] = next.autoHint
            p[Keys.AUTO_HINT_SHOW_ARROW] = next.autoHintShowArrow
            p[Keys.ARROW_OPACITY] = next.arrowOpacity
            p[Keys.EXPLAIN_TERMS] = next.explainTerms
            p[Keys.CONFIRM_MOVE] = next.confirmMove
            p[Keys.MOVE_ANIMATIONS] = next.moveAnimationsEnabled
            p[Keys.AMBIENT_ANIMATIONS] = next.ambientAnimationsEnabled
            p[Keys.SOUND_ENABLED] = next.soundEnabled
            p[Keys.HAPTICS_ENABLED] = next.hapticsEnabled
            p[Keys.PIECE_SET] = next.pieceSet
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
