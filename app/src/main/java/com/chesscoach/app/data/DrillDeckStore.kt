package com.chesscoach.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

object DrillSchedule {
    private const val DAY_MS = 86_400_000L
    const val STAGE_RETIRED = 3

    fun nextDueMs(stage: Int, nowMs: Long = System.currentTimeMillis()): Long = when (stage) {
        0 -> nowMs + 1L * DAY_MS
        1 -> nowMs + 3L * DAY_MS
        2 -> nowMs + 7L * DAY_MS
        else -> Long.MAX_VALUE
    }

    fun advance(stage: Int, solved: Boolean, nowMs: Long = System.currentTimeMillis()): Pair<Int, Long> {
        if (!solved) return 0 to nextDueMs(0, nowMs)
        val nextStage = (stage + 1).coerceAtMost(STAGE_RETIRED)
        return nextStage to nextDueMs(nextStage, nowMs)
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}

data class MistakeDrillItem(
    val id: String,
    val gameId: String,
    val fen: String,
    val sol: List<String>,
    val accepted: List<String>,
    val themes: List<String>,
    val themeLabels: List<String>,
    val title: String,
    val note: String,
    val explanation: String,
    val rating: Int,
    val stage: Int = 0,
    val dueAtMs: Long = 0L,
) {
    fun isDue(nowMs: Long = System.currentTimeMillis()): Boolean =
        stage < DrillSchedule.STAGE_RETIRED && dueAtMs <= nowMs

    fun isRetired(): Boolean = stage >= DrillSchedule.STAGE_RETIRED

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("gameId", gameId)
        put("fen", fen)
        put("sol", JSONArray().apply { sol.forEach { put(it) } })
        put("accepted", JSONArray().apply { accepted.forEach { put(it) } })
        put("themes", JSONArray().apply { themes.forEach { put(it) } })
        put("themeLabels", JSONArray().apply { themeLabels.forEach { put(it) } })
        put("title", title)
        put("note", note)
        put("explanation", explanation)
        put("rating", rating)
        put("stage", stage)
        put("dueAtMs", dueAtMs)
    }

    companion object {
        fun makeId(beforeFen: String, sol: List<String>): String =
            "m_" + DrillSchedule.sha256("$beforeFen|${sol.joinToString(",")}")

        fun fromJson(o: JSONObject): MistakeDrillItem {
            val id = o.optString("id", "").ifBlank { throw IllegalArgumentException("Missing mistake id") }
            val fen = o.optString("fen", "").ifBlank { throw IllegalArgumentException("Missing mistake fen") }
            return MistakeDrillItem(
                id = id,
                gameId = o.optString("gameId", ""),
                fen = fen,
                sol = jsonStringList(o.optJSONArray("sol")),
                accepted = jsonStringList(o.optJSONArray("accepted")),
                themes = jsonStringList(o.optJSONArray("themes")),
                themeLabels = jsonStringList(o.optJSONArray("themeLabels")),
                title = o.optString("title", "Your mistake"),
                note = o.optString("note", ""),
                explanation = o.optString("explanation", ""),
                rating = o.optInt("rating", 1000),
                stage = o.optInt("stage", 0).coerceIn(0, DrillSchedule.STAGE_RETIRED),
                dueAtMs = o.optLong("dueAtMs", 0L),
            )
        }
    }
}

data class ThreatDrillItem(
    val id: String,
    val gameId: String,
    val fen: String,
    val victimColor: Int,
    val stage: Int = 0,
    val dueAtMs: Long = 0L,
) {
    fun isDue(nowMs: Long = System.currentTimeMillis()): Boolean =
        stage < DrillSchedule.STAGE_RETIRED && dueAtMs <= nowMs

    fun isRetired(): Boolean = stage >= DrillSchedule.STAGE_RETIRED

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("gameId", gameId)
        put("fen", fen)
        put("victimColor", victimColor)
        put("stage", stage)
        put("dueAtMs", dueAtMs)
    }

    companion object {
        fun makeId(fen: String, victimColor: Int): String =
            "t_" + DrillSchedule.sha256("$fen|$victimColor")

        fun fromJson(o: JSONObject): ThreatDrillItem {
            val id = o.optString("id", "").ifBlank { throw IllegalArgumentException("Missing threat id") }
            val fen = o.optString("fen", "").ifBlank { throw IllegalArgumentException("Missing threat fen") }
            return ThreatDrillItem(
                id = id,
                gameId = o.optString("gameId", ""),
                fen = fen,
                victimColor = o.optInt("victimColor", 0).coerceIn(0, 1),
                stage = o.optInt("stage", 0).coerceIn(0, DrillSchedule.STAGE_RETIRED),
                dueAtMs = o.optLong("dueAtMs", 0L),
            )
        }
    }
}

data class OpeningDrillItem(
    val id: String,
    val gameId: String,
    val startFen: String,
    val replayUciMoves: List<String>, // moves BEFORE departure ply
    val departurePly: Int,
    val userColor: Int,
    val theoryMoves: List<String>,    // accepted book moves (SAN or UCI)
    val playedSan: String = "",
    val stage: Int = 0,
    val dueAtMs: Long = 0L,
) {
    fun isDue(nowMs: Long = System.currentTimeMillis()): Boolean =
        stage < DrillSchedule.STAGE_RETIRED && dueAtMs <= nowMs

    fun isRetired(): Boolean = stage >= DrillSchedule.STAGE_RETIRED

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("gameId", gameId)
        put("startFen", startFen)
        put("replayUciMoves", JSONArray().apply { replayUciMoves.forEach { put(it) } })
        put("departurePly", departurePly)
        put("userColor", userColor)
        put("theoryMoves", JSONArray().apply { theoryMoves.forEach { put(it) } })
        put("playedSan", playedSan)
        put("stage", stage)
        put("dueAtMs", dueAtMs)
    }

    companion object {
        fun makeId(startFen: String, replayUciMoves: List<String>, theoryMoves: List<String>): String =
            "o_" + DrillSchedule.sha256("$startFen|${replayUciMoves.joinToString(",")}|${theoryMoves.joinToString(",")}")

        fun fromJson(o: JSONObject): OpeningDrillItem {
            val id = o.optString("id", "").ifBlank { throw IllegalArgumentException("Missing opening id") }
            val theory = jsonStringList(o.optJSONArray("theoryMoves"))
            if (theory.isEmpty()) throw IllegalArgumentException("Opening item has no book moves")
            return OpeningDrillItem(
                id = id,
                gameId = o.optString("gameId", ""),
                startFen = o.optString("startFen", ""),
                replayUciMoves = jsonStringList(o.optJSONArray("replayUciMoves")),
                departurePly = o.optInt("departurePly", 0),
                userColor = o.optInt("userColor", 0).coerceIn(0, 1),
                theoryMoves = theory,
                playedSan = o.optString("playedSan", ""),
                stage = o.optInt("stage", 0).coerceIn(0, DrillSchedule.STAGE_RETIRED),
                dueAtMs = o.optLong("dueAtMs", 0L),
            )
        }
    }
}

data class DrillDeckState(
    val mistakes: List<MistakeDrillItem> = emptyList(),
    val threats: List<ThreatDrillItem> = emptyList(),
    val openings: List<OpeningDrillItem> = emptyList(),
) {
    fun dueMistakes(nowMs: Long = System.currentTimeMillis()): List<MistakeDrillItem> =
        mistakes.filter { it.isDue(nowMs) }.sortedBy { it.dueAtMs }

    fun activeMistakes(): List<MistakeDrillItem> =
        mistakes.filter { !it.isRetired() }

    fun dueThreats(nowMs: Long = System.currentTimeMillis()): List<ThreatDrillItem> =
        threats.filter { it.isDue(nowMs) }.sortedBy { it.dueAtMs }

    fun activeThreats(): List<ThreatDrillItem> =
        threats.filter { !it.isRetired() }

    fun dueOpenings(nowMs: Long = System.currentTimeMillis()): List<OpeningDrillItem> =
        openings.filter { it.isDue(nowMs) }.sortedBy { it.dueAtMs }

    fun activeOpenings(): List<OpeningDrillItem> =
        openings.filter { !it.isRetired() }

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("mistakes", JSONArray().apply { mistakes.forEach { put(it.toJson()) } })
        put("threats", JSONArray().apply { threats.forEach { put(it.toJson()) } })
        put("openings", JSONArray().apply { openings.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): DrillDeckState {
            val ms = buildList {
                val arr = o.optJSONArray("mistakes") ?: JSONArray()
                for (i in 0 until arr.length()) add(MistakeDrillItem.fromJson(arr.getJSONObject(i)))
            }
            val ts = buildList {
                val arr = o.optJSONArray("threats") ?: JSONArray()
                for (i in 0 until arr.length()) add(ThreatDrillItem.fromJson(arr.getJSONObject(i)))
            }
            val os = buildList {
                val arr = o.optJSONArray("openings") ?: JSONArray()
                for (i in 0 until arr.length()) add(OpeningDrillItem.fromJson(arr.getJSONObject(i)))
            }
            return DrillDeckState(ms, ts, os)
        }
    }
}

private fun jsonStringList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) add(s)
        }
    }
}

class DrillDeckStore(filesDir: File) {
    private val file = File(filesDir, "drills.json")

    @Synchronized
    fun load(): Pair<DrillDeckState, String?> {
        if (!file.exists()) return DrillDeckState() to null
        return try {
            val text = file.readText(Charsets.UTF_8)
            DrillDeckState.fromJson(JSONObject(text)) to null
        } catch (_: Exception) {
            try {
                val bad = File(file.parentFile, "drills.json.bad")
                if (bad.exists()) bad.delete()
                file.renameTo(bad)
            } catch (_: Exception) {
            }
            DrillDeckState() to "Your drill deck file could not be read and was reset."
        }
    }

    @Synchronized
    fun save(state: DrillDeckState): Boolean {
        return try {
            val parent = file.parentFile ?: return false
            if (!parent.exists()) parent.mkdirs()
            val tmp = File(parent, "drills.json.tmp")
            val json = state.toJson().toString()
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                if (file.exists()) file.delete()
                if (!tmp.renameTo(file)) {
                    file.writeText(json, Charsets.UTF_8)
                    tmp.delete()
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun loadRawBytes(): ByteArray? = try {
        if (file.exists()) file.readBytes() else null
    } catch (_: Exception) {
        null
    }

    @Synchronized
    fun addMistakes(items: List<MistakeDrillItem>): DrillDeckState {
        val (cur, _) = load()
        val byId = cur.mistakes.associateBy { it.id }.toMutableMap()
        for (item in items) {
            if (!byId.containsKey(item.id)) {
                byId[item.id] = item
            }
        }
        val next = cur.copy(mistakes = byId.values.toList())
        save(next)
        return next
    }

    @Synchronized
    fun addThreats(items: List<ThreatDrillItem>): DrillDeckState {
        val (cur, _) = load()
        val byId = cur.threats.associateBy { it.id }.toMutableMap()
        for (item in items) {
            if (!byId.containsKey(item.id)) {
                byId[item.id] = item
            }
        }
        val next = cur.copy(threats = byId.values.toList())
        save(next)
        return next
    }

    @Synchronized
    fun addOpenings(items: List<OpeningDrillItem>): DrillDeckState {
        val (cur, _) = load()
        val byId = cur.openings.associateBy { it.id }.toMutableMap()
        for (item in items) {
            if (!byId.containsKey(item.id)) {
                byId[item.id] = item
            }
        }
        val next = cur.copy(openings = byId.values.toList())
        save(next)
        return next
    }

    @Synchronized
    fun recordMistakeOutcome(id: String, solved: Boolean, updateSchedule: Boolean): DrillDeckState {
        val (cur, _) = load()
        if (!updateSchedule) return cur
        val next = cur.copy(mistakes = cur.mistakes.map { item ->
            if (item.id != id) item
            else {
                val (s, due) = DrillSchedule.advance(item.stage, solved)
                item.copy(stage = s, dueAtMs = due)
            }
        })
        save(next)
        return next
    }

    @Synchronized
    fun recordThreatOutcome(id: String, solved: Boolean, updateSchedule: Boolean): DrillDeckState {
        val (cur, _) = load()
        if (!updateSchedule) return cur
        val next = cur.copy(threats = cur.threats.map { item ->
            if (item.id != id) item
            else {
                val (s, due) = DrillSchedule.advance(item.stage, solved)
                item.copy(stage = s, dueAtMs = due)
            }
        })
        save(next)
        return next
    }

    @Synchronized
    fun recordOpeningOutcome(id: String, solved: Boolean, updateSchedule: Boolean): DrillDeckState {
        val (cur, _) = load()
        if (!updateSchedule) return cur
        val next = cur.copy(openings = cur.openings.map { item ->
            if (item.id != id) item
            else {
                val (s, due) = DrillSchedule.advance(item.stage, solved)
                item.copy(stage = s, dueAtMs = due)
            }
        })
        save(next)
        return next
    }
}
