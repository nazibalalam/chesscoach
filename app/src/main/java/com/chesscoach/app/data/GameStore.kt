package com.chesscoach.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SavedGameRecord(
    val id: String,
    val title: String,
    val mode: String, // "play" or "free"
    val human: Int,
    val hasControllers: Boolean = false,
    val whiteIsEngine: Boolean = false,
    val blackIsEngine: Boolean = false,
    val whiteElo: Int = 1400,
    val blackElo: Int = 1400,
    val whiteLimitStrength: Boolean = true,
    val blackLimitStrength: Boolean = true,
    val analyseAs: Int,
    val startFen: String,
    val uciMoves: List<String>,
    val result: String,
    val gameOver: Boolean,
    val resigned: Boolean,
    val isVariation: Boolean,
    val branchPly: Int,
    val assisted: Boolean,
    val excludedFromProgress: Boolean,
    val whiteName: String,
    val blackName: String,
    val eventName: String,
    val openingName: String,
    val updatedAtMs: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("mode", mode)
        put("human", human)
        put("whiteIsEngine", whiteIsEngine)
        put("blackIsEngine", blackIsEngine)
        put("whiteElo", whiteElo)
        put("blackElo", blackElo)
        put("whiteLimitStrength", whiteLimitStrength)
        put("blackLimitStrength", blackLimitStrength)
        put("analyseAs", analyseAs)
        put("startFen", startFen)
        put("uciMoves", JSONArray().apply { uciMoves.forEach { put(it) } })
        put("result", result)
        put("gameOver", gameOver)
        put("resigned", resigned)
        put("isVariation", isVariation)
        put("branchPly", branchPly)
        put("assisted", assisted)
        put("excludedFromProgress", excludedFromProgress)
        put("whiteName", whiteName)
        put("blackName", blackName)
        put("eventName", eventName)
        put("openingName", openingName)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJson(o: JSONObject): SavedGameRecord {
            val id = o.optString("id", "").ifBlank { throw IllegalArgumentException("Missing game id") }
            val mode = o.optString("mode", "free")
            if (mode != "play" && mode != "free") throw IllegalArgumentException("Invalid game mode")
            val movesArr = o.optJSONArray("uciMoves") ?: JSONArray()
            val moves = buildList {
                for (i in 0 until movesArr.length()) {
                    val u = movesArr.optString(i, "")
                    if (u.isNotBlank()) add(u)
                }
            }
            val rawTs = o.optLong("updatedAtMs", 0L).let {
                if (it > 0L) it else o.optLong("updatedAt", 0L) * 1000L
            }
            return SavedGameRecord(
                id = id,
                title = o.optString("title", if (mode == "play") "Practice game" else "Analysis"),
                mode = mode,
                human = o.optInt("human", 0).coerceIn(0, 1),
                hasControllers = o.has("whiteIsEngine") && o.has("blackIsEngine"),
                whiteIsEngine = o.optBoolean("whiteIsEngine", mode == "play" && o.optInt("human", 0) == 1),
                blackIsEngine = o.optBoolean("blackIsEngine", mode == "play" && o.optInt("human", 0) == 0),
                whiteElo = o.optInt("whiteElo", 1400).coerceIn(800, 3190),
                blackElo = o.optInt("blackElo", 1400).coerceIn(800, 3190),
                whiteLimitStrength = o.optBoolean("whiteLimitStrength", true),
                blackLimitStrength = o.optBoolean("blackLimitStrength", true),
                analyseAs = o.optInt("analyseAs", -1),
                startFen = o.optString("startFen", ""),
                uciMoves = moves,
                result = o.optString("result", ""),
                gameOver = o.optBoolean("gameOver", false),
                resigned = o.optBoolean("resigned", false),
                isVariation = o.optBoolean("isVariation", false),
                branchPly = o.optInt("branchPly", -1),
                assisted = o.optBoolean("assisted", false),
                excludedFromProgress = o.optBoolean("excludedFromProgress", false),
                whiteName = o.optString("whiteName", ""),
                blackName = o.optString("blackName", ""),
                eventName = o.optString("eventName", ""),
                openingName = o.optString("openingName", ""),
                updatedAtMs = if (rawTs > 0L) rawTs else System.currentTimeMillis(),
            )
        }
    }
}

data class GameListResult(
    val games: List<SavedGameRecord>,
    val corruptedCount: Int = 0,
)

class GameStore(filesDir: File) {
    private val dir = File(filesDir, "games")

    private fun safeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { UUID.randomUUID().toString() }

    private fun fileFor(id: String): File = File(dir, "${safeId(id)}.json")

    @Synchronized
    fun saveGame(record: SavedGameRecord): Boolean {
        return try {
            if (!dir.exists()) dir.mkdirs()
            val target = fileFor(record.id)
            val tmp = File(dir, "${safeId(record.id)}.json.tmp")
            val json = record.copy(updatedAtMs = System.currentTimeMillis()).toJson().toString()
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeText(json, Charsets.UTF_8)
                    tmp.delete()
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun loadGame(id: String): Pair<SavedGameRecord?, String?> {
        val f = fileFor(id)
        if (!f.exists()) return null to null
        return try {
            SavedGameRecord.fromJson(JSONObject(f.readText(Charsets.UTF_8))) to null
        } catch (_: Exception) {
            quarantineBadFile(f)
            null to "A saved game file could not be read and was moved aside."
        }
    }

    @Synchronized
    fun listGames(): GameListResult {
        if (!dir.exists()) return GameListResult(emptyList(), 0)
        val out = mutableListOf<SavedGameRecord>()
        var badCount = 0
        val files = dir.listFiles { _, name -> name.endsWith(".json") } ?: emptyArray()
        for (f in files) {
            try {
                val rec = SavedGameRecord.fromJson(JSONObject(f.readText(Charsets.UTF_8)))
                out += rec
            } catch (_: Exception) {
                quarantineBadFile(f)
                badCount++
            }
        }
        out.sortByDescending { it.updatedAtMs }
        return GameListResult(out, badCount)
    }

    @Synchronized
    fun mostRecentGame(): Pair<SavedGameRecord?, Int> {
        val res = listGames()
        return res.games.firstOrNull() to res.corruptedCount
    }

    @Synchronized
    fun deleteGame(id: String): Boolean {
        val f = fileFor(id)
        return !f.exists() || f.delete()
    }

    @Synchronized
    fun loadAllRawFiles(): List<Pair<String, ByteArray>> {
        if (!dir.exists()) return emptyList()
        val files = dir.listFiles { _, name -> name.endsWith(".json") } ?: emptyArray()
        return files.mapNotNull { f ->
            try {
                f.name to f.readBytes()
            } catch (_: Exception) {
                null
            }
        }
    }

    @Synchronized
    fun replaceAll(records: List<SavedGameRecord>) {
        if (!dir.exists()) dir.mkdirs()
        val existing = dir.listFiles { _, name -> name.endsWith(".json") || name.endsWith(".tmp") } ?: emptyArray()
        existing.forEach { it.delete() }
        for (rec in records) {
            val target = fileFor(rec.id)
            val tmp = File(dir, "${safeId(rec.id)}.json.tmp")
            val json = rec.toJson().toString()
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeText(json, Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    private fun quarantineBadFile(f: File) {
        try {
            val bad = File(f.parentFile, "${f.name}.bad")
            if (bad.exists()) bad.delete()
            f.renameTo(bad)
        } catch (_: Exception) {
        }
    }
}
