package com.chesscoach.app.state

import android.app.Application
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.nativebridge.NativeBridge
import kotlinx.coroutines.asCoroutineDispatcher
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Dedicated 3-lane threading runtime so UI/state never blocks on Stockfish searches.
 * Shared by all domain controllers inside [com.chesscoach.app.ChessCoachViewModel].
 */
class EngineRuntime(val app: Application) {
    private val stateExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-state") }
    private val coachExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-coach") }
    private val oppExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-opponent") }

    val stateDispatcher = stateExecutor.asCoroutineDispatcher()
    val coachDispatcher = coachExecutor.asCoroutineDispatcher()
    val oppDispatcher = oppExecutor.asCoroutineDispatcher()

    val stockfishPath: String =
        File(app.applicationInfo.nativeLibraryDir, "libstockfish.so").absolutePath

    fun newUuid(): String = UUID.randomUUID().toString()

    fun safeJsonObject(json: String): JSONObject? = try {
        JSONObject(json)
    } catch (_: Exception) {
        null
    }

    fun cpuTag(elo: Int, lim: Boolean): String = if (lim) "$elo" else "Max"

    fun copyOpeningAssetsIfNeeded() {
        val outDir = File(app.filesDir, "openings")
        if (!outDir.exists()) outDir.mkdirs()
        val files = listOf("a.tsv", "b.tsv", "c.tsv", "d.tsv", "e.tsv")
        for (name in files) {
            val target = File(outDir, name)
            if (target.exists() && target.length() > 0L) continue
            try {
                app.assets.open("openings/$name").use { inp ->
                    target.outputStream().use { out -> inp.copyTo(out) }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun restoreGameJson(rec: SavedGameRecord): String = if (rec.hasControllers) {
        NativeBridge.nativeRestoreGameWithControllers(
            rec.id, rec.title, rec.mode, rec.human, rec.analyseAs,
            rec.startFen, rec.uciMoves.toTypedArray(), rec.result, rec.resigned,
            rec.isVariation, rec.branchPly, rec.assisted, rec.excludedFromProgress,
            rec.whiteName, rec.blackName, rec.eventName, -1,
            rec.whiteIsEngine, rec.blackIsEngine,
            rec.whiteElo, rec.blackElo,
            rec.whiteLimitStrength, rec.blackLimitStrength
        )
    } else {
        NativeBridge.nativeRestoreGame(
            rec.id, rec.title, rec.mode, rec.human, rec.analyseAs,
            rec.startFen, rec.uciMoves.toTypedArray(), rec.result, rec.resigned,
            rec.isVariation, rec.branchPly, rec.assisted, rec.excludedFromProgress,
            rec.whiteName, rec.blackName, rec.eventName, -1
        )
    }

    fun shutdown() {
        stateExecutor.shutdownNow()
        coachExecutor.shutdownNow()
        oppExecutor.shutdownNow()
    }
}
