package com.chesscoach.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "chesscoach_settings")

data class CoachSettings(
    val depth: Int = 12,          // lighter mobile default vs desktop 15
    val threads: Int = 2,
    val hashMb: Int = 64,         // lighter mobile default vs desktop 128
    val oppMs: Int = 450,
    val oppElo: Int = 1400,
    val level: Int = 0,           // 0 Beginner, 1 Intermediate, 2 Advanced
    val liveCoaching: Boolean = true,
    val showArrows: Boolean = true,
    val explainTerms: Boolean = true,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val DEPTH = intPreferencesKey("depth")
        val THREADS = intPreferencesKey("threads")
        val HASH_MB = intPreferencesKey("hash_mb")
        val OPP_MS = intPreferencesKey("opp_ms")
        val OPP_ELO = intPreferencesKey("opp_elo")
        val LEVEL = intPreferencesKey("level")
        val LIVE_COACHING = booleanPreferencesKey("live_coaching")
        val SHOW_ARROWS = booleanPreferencesKey("show_arrows")
        val EXPLAIN_TERMS = booleanPreferencesKey("explain_terms")
    }

    val settingsFlow: Flow<CoachSettings> = context.dataStore.data.map { p ->
        CoachSettings(
            depth = p[Keys.DEPTH] ?: 12,
            threads = p[Keys.THREADS] ?: 2,
            hashMb = p[Keys.HASH_MB] ?: 64,
            oppMs = p[Keys.OPP_MS] ?: 450,
            oppElo = p[Keys.OPP_ELO] ?: 1400,
            level = p[Keys.LEVEL] ?: 0,
            liveCoaching = p[Keys.LIVE_COACHING] ?: true,
            showArrows = p[Keys.SHOW_ARROWS] ?: true,
            explainTerms = p[Keys.EXPLAIN_TERMS] ?: true,
        )
    }

    suspend fun update(transform: (CoachSettings) -> CoachSettings) {
        context.dataStore.edit { p ->
            val cur = CoachSettings(
                depth = p[Keys.DEPTH] ?: 12,
                threads = p[Keys.THREADS] ?: 2,
                hashMb = p[Keys.HASH_MB] ?: 64,
                oppMs = p[Keys.OPP_MS] ?: 450,
                oppElo = p[Keys.OPP_ELO] ?: 1400,
                level = p[Keys.LEVEL] ?: 0,
                liveCoaching = p[Keys.LIVE_COACHING] ?: true,
                showArrows = p[Keys.SHOW_ARROWS] ?: true,
                explainTerms = p[Keys.EXPLAIN_TERMS] ?: true,
            )
            val next = transform(cur)
            p[Keys.DEPTH] = next.depth
            p[Keys.THREADS] = next.threads
            p[Keys.HASH_MB] = next.hashMb
            p[Keys.OPP_MS] = next.oppMs
            p[Keys.OPP_ELO] = next.oppElo
            p[Keys.LEVEL] = next.level
            p[Keys.LIVE_COACHING] = next.liveCoaching
            p[Keys.SHOW_ARROWS] = next.showArrows
            p[Keys.EXPLAIN_TERMS] = next.explainTerms
        }
    }
}
