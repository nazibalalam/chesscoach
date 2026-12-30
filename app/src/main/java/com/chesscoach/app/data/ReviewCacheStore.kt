package com.chesscoach.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Settings fingerprint stored with every saved branch review so stale reviews trigger a re-review prompt. */
data class ReviewFingerprint(
    val depth: Int,
    val searchTimeMs: Int,
    val multiPv: Int,
    val level: Int,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("depth", depth)
        put("searchTimeMs", searchTimeMs)
        put("multiPv", multiPv)
        put("level", level)
    }

    fun diffLabel(current: ReviewFingerprint): String? {
        if (this == current) return null
        val parts = mutableListOf<String>()
        if (depth != current.depth) {
            parts += "d$depth → d${current.depth}"
        }
        if (searchTimeMs != current.searchTimeMs) {
            val oldLabel = if (searchTimeMs <= 0) "unlimited" else "${searchTimeMs / 1000.0}s"
            val newLabel = if (current.searchTimeMs <= 0) "unlimited" else "${current.searchTimeMs / 1000.0}s"
            parts += "time $oldLabel → $newLabel"
        }
        if (multiPv != current.multiPv) {
            parts += "$multiPv lines → ${current.multiPv}"
        }
        if (level != current.level) {
            parts += "${levelName(level)} → ${levelName(current.level)}"
        }
        return if (parts.isEmpty()) "Reviewed with older settings" else "Settings changed (${parts.joinToString(" · ")})"
    }

    private fun levelName(lv: Int): String = when (lv) {
        0 -> "Beginner"
        1 -> "Intermediate"
        2 -> "Advanced"
        else -> "Level $lv"
    }

    companion object {
        fun fromJson(o: JSONObject?): ReviewFingerprint? {
            if (o == null) return null
            return ReviewFingerprint(
                depth = o.optInt("depth", 12),
                searchTimeMs = o.optInt("searchTimeMs", 0),
                multiPv = o.optInt("multiPv", 3),
                level = o.optInt("level", 0),
            )
        }
    }
}

/** Saved review data for a single line ("main" or "var:<hash>") of a game. */
data class BranchReviewCache(
    val branchKey: String,
    val lineHash: String,
    val fingerprint: ReviewFingerprint,
    val complete: Boolean,
    val statsRecorded: Boolean,
    val reviewsByPlyJson: Map<Int, String>,
    val summaryJson: String?,
    val evalGraph: List<Double?> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("branchKey", branchKey)
        put("lineHash", lineHash)
        put("fingerprint", fingerprint.toJson())
        put("complete", complete)
        put("statsRecorded", statsRecorded)
        put("reviews", JSONObject().apply {
            reviewsByPlyJson.forEach { (ply, json) -> put(ply.toString(), json) }
        })
        if (summaryJson != null) put("summary", summaryJson)
        put("evalGraph", JSONArray().apply {
            evalGraph.forEach { v -> if (v == null || v.isNaN()) put(JSONObject.NULL) else put(v) }
        })
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJson(key: String, o: JSONObject): BranchReviewCache? {
            val fp = ReviewFingerprint.fromJson(o.optJSONObject("fingerprint")) ?: return null
            val lineHash = o.optString("lineHash", "")
            if (lineHash.isBlank()) return null
            val reviewsObj = o.optJSONObject("reviews")
            val reviewsMap = buildMap {
                if (reviewsObj != null) {
                    val it = reviewsObj.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        val ply = k.toIntOrNull() ?: continue
                        val raw = reviewsObj.optString(k, "")
                        if (raw.isNotBlank()) put(ply, raw)
                    }
                }
            }
            val graph = o.optJSONArray("evalGraph")?.let { arr ->
                List(arr.length()) { i -> if (arr.isNull(i)) null else arr.optDouble(i) }
            } ?: emptyList()
            val summaryRaw = if (o.has("summary") && !o.isNull("summary")) {
                o.optString("summary", "").ifBlank { null }
            } else {
                null
            }
            return BranchReviewCache(
                branchKey = o.optString("branchKey", key).ifBlank { key },
                lineHash = lineHash,
                fingerprint = fp,
                complete = o.optBoolean("complete", false),
                statsRecorded = o.optBoolean("statsRecorded", false),
                reviewsByPlyJson = reviewsMap,
                summaryJson = summaryRaw,
                evalGraph = graph,
                updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
        }
    }
}

/** Container holding the saved main-line review plus any separate variation branch reviews for one game. */
data class GameReviewCache(
    val gameId: String,
    val branches: Map<String, BranchReviewCache>,
    val updatedAtMs: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("gameId", gameId)
        put("updatedAtMs", updatedAtMs)
        put("branches", JSONObject().apply {
            branches.forEach { (key, branch) -> put(key, branch.toJson()) }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): GameReviewCache? {
            val gameId = o.optString("gameId", "").ifBlank { return null }
            val branchesObj = o.optJSONObject("branches") ?: return null
            val branches = buildMap {
                val it = branchesObj.keys()
                while (it.hasNext()) {
                    val key = it.next()
                    val bo = branchesObj.optJSONObject(key) ?: continue
                    val parsed = BranchReviewCache.fromJson(key, bo) ?: continue
                    put(key, parsed)
                }
            }
            return GameReviewCache(
                gameId = gameId,
                branches = branches,
                updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
        }
    }
}

/**
 * Persistent disk cache for saved game reviews capped at the [maxSavedReviews] most recent games.
 * Keeps game files inside `games/` completely untouched when pruning old review caches.
 */
class ReviewCacheStore(
    filesDir: File,
    private val maxSavedReviews: Int = 10,
) {
    private val dir = File(filesDir, "reviews")
    private val lock = Any()

    private fun safeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { UUID.randomUUID().toString() }

    private fun fileFor(gameId: String): File = File(dir, "${safeId(gameId)}.review.json")

    fun loadGameReviews(gameId: String): GameReviewCache? = synchronized(lock) {
        if (gameId.isBlank()) return null
        val f = fileFor(gameId)
        if (!f.exists()) return null
        return try {
            GameReviewCache.fromJson(JSONObject(f.readText(Charsets.UTF_8)))
        } catch (_: Exception) {
            null
        }
    }

    fun saveBranch(gameId: String, branch: BranchReviewCache): GameReviewCache = synchronized(lock) {
        if (!dir.exists()) dir.mkdirs()
        val now = branch.updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val existing = loadGameReviews(gameId)
        val mergedBranches = existing?.branches?.toMutableMap() ?: mutableMapOf()
        // Keep at most 12 variation branches per game alongside "main" to bound file size.
        mergedBranches[branch.branchKey] = branch.copy(updatedAtMs = now)
        if (mergedBranches.size > 13) {
            val victims = mergedBranches.entries
                .filter { it.key != MAIN_BRANCH_KEY && it.key != branch.branchKey }
                .sortedBy { it.value.updatedAtMs }
                .take(mergedBranches.size - 13)
            victims.forEach { mergedBranches.remove(it.key) }
        }
        val cache = GameReviewCache(
            gameId = gameId,
            branches = mergedBranches,
            updatedAtMs = now,
        )
        writeAtomically(fileFor(gameId), cache.toJson().toString())
        pruneToLatestLocked(maxSavedReviews)
        cache
    }

    fun deleteGameReviews(gameId: String) = synchronized(lock) {
        if (gameId.isBlank()) return
        val f = fileFor(gameId)
        if (f.exists()) f.delete()
    }

    fun loadAllRawFiles(): List<Pair<String, ByteArray>> = synchronized(lock) {
        if (!dir.exists()) return emptyList()
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".review.json") } ?: return emptyList()
        return files.mapNotNull { f ->
            try {
                f.name to f.readBytes()
            } catch (_: Exception) {
                null
            }
        }
    }

    fun replaceAll(entries: List<GameReviewCache>) = synchronized(lock) {
        if (!dir.exists()) dir.mkdirs()
        val keep = mutableSetOf<String>()
        for (entry in entries) {
            val f = fileFor(entry.gameId)
            writeAtomically(f, entry.toJson().toString())
            keep += f.name
        }
        dir.listFiles { f -> f.isFile && f.name.endsWith(".review.json") }?.forEach { f ->
            if (f.name !in keep) f.delete()
        }
        pruneToLatestLocked(maxSavedReviews)
    }

    private fun pruneToLatestLocked(maxCount: Int) {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".review.json") } ?: return
        if (files.size <= maxCount) return
        val withTs = files.map { f ->
            val ts = try {
                JSONObject(f.readText(Charsets.UTF_8)).optLong("updatedAtMs", f.lastModified())
            } catch (_: Exception) {
                f.lastModified()
            }
            f to ts
        }
        withTs.sortedByDescending { it.second }
            .drop(maxCount)
            .forEach { (f, _) -> f.delete() }
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(dir, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    companion object {
        const val MAIN_BRANCH_KEY = "main"
    }
}
