package com.chesscoach.app.engine

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

data class SavedGameStat(
    val ts: Long,
    val white: String,
    val black: String,
    val result: String,
    val opening: String,
    val userColor: Int,
    val accuracy: Double,
    val moves: Int,
)

class ProgressStore {
    private var file: File? = null

    var puzzleRating: Int = 1000
    var streak: Int = 0
    var bestStreak: Int = 0
    var level: Int = 0
    val completedLessons = LinkedHashSet<String>()
    val solvedPuzzles = LinkedHashSet<String>()
    val themeCounts = LinkedHashMap<String, Int>()
    val phaseAccSum = DoubleArray(3)
    val phaseAccCnt = IntArray(3)
    val games = ArrayList<SavedGameStat>()
    var quizzesTaken: Int = 0
    var quizScoreSum: Int = 0
    var quizTotalSum: Int = 0

    fun init(filesDir: String) {
        file = File(filesDir, "progress.json")
        load()
    }

    fun load() {
        val f = file ?: return
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            puzzleRating = o.optInt("puzzleRating", 1000)
            streak = o.optInt("streak", 0)
            bestStreak = o.optInt("bestStreak", 0)
            level = o.optInt("level", 0)
            quizzesTaken = o.optInt("quizzesTaken", 0)
            quizScoreSum = o.optInt("quizScoreSum", 0)
            quizTotalSum = o.optInt("quizTotalSum", 0)
            completedLessons.clear()
            o.optJSONArray("completedLessons")?.let { arr ->
                for (i in 0 until arr.length()) completedLessons.add(arr.optString(i))
            }
            solvedPuzzles.clear()
            o.optJSONArray("solvedPuzzles")?.let { arr ->
                for (i in 0 until arr.length()) solvedPuzzles.add(arr.optString(i))
            }
            themeCounts.clear()
            o.optJSONObject("themeCounts")?.let { tc ->
                tc.keys().forEach { k -> themeCounts[k] = tc.optInt(k, 0) }
            }
            o.optJSONArray("phaseAccSum")?.let { arr ->
                for (i in 0 until minOf(3, arr.length())) phaseAccSum[i] = arr.optDouble(i, 0.0)
            }
            o.optJSONArray("phaseAccCnt")?.let { arr ->
                for (i in 0 until minOf(3, arr.length())) phaseAccCnt[i] = arr.optInt(i, 0)
            }
            games.clear()
            o.optJSONArray("games")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val g = arr.getJSONObject(i)
                    games.add(
                        SavedGameStat(
                            ts = g.optLong("ts"),
                            white = g.optString("white"),
                            black = g.optString("black"),
                            result = g.optString("result"),
                            opening = g.optString("opening"),
                            userColor = g.optInt("userColor"),
                            accuracy = g.optDouble("accuracy"),
                            moves = g.optInt("moves"),
                        )
                    )
                }
            }
        }
    }

    fun save() {
        val f = file ?: return
        runCatching {
            val o = JSONObject()
            o.put("puzzleRating", puzzleRating)
            o.put("streak", streak)
            o.put("bestStreak", bestStreak)
            o.put("level", level)
            o.put("quizzesTaken", quizzesTaken)
            o.put("quizScoreSum", quizScoreSum)
            o.put("quizTotalSum", quizTotalSum)
            o.put("completedLessons", JSONArray(completedLessons.toList()))
            o.put("solvedPuzzles", JSONArray(solvedPuzzles.toList()))
            val tc = JSONObject()
            themeCounts.forEach { (k, v) -> tc.put(k, v) }
            o.put("themeCounts", tc)
            o.put("phaseAccSum", JSONArray(phaseAccSum.toList()))
            o.put("phaseAccCnt", JSONArray(phaseAccCnt.toList()))
            val garr = JSONArray()
            games.takeLast(60).forEach { g ->
                garr.put(
                    JSONObject()
                        .put("ts", g.ts)
                        .put("white", g.white)
                        .put("black", g.black)
                        .put("result", g.result)
                        .put("opening", g.opening)
                        .put("userColor", g.userColor)
                        .put("accuracy", g.accuracy)
                        .put("moves", g.moves)
                )
            }
            o.put("games", garr)
            f.writeText(o.toString())
        }
    }

    fun recordPuzzle(id: String, themes: List<String>, solved: Boolean, rating: Int, hintsUsed: Int) {
        val expected = 1.0 / (1.0 + Math.pow(10.0, (rating - puzzleRating) / 400.0))
        val actual = if (solved && hintsUsed == 0) 1.0 else if (solved) 0.5 else 0.0
        val delta = (28.0 * (actual - expected)).roundToInt()
        puzzleRating = (puzzleRating + delta).coerceIn(400, 2600)
        if (solved) {
            solvedPuzzles.add(id)
            streak++
            if (streak > bestStreak) bestStreak = streak
        } else {
            streak = 0
            for (t in themes) {
                val mapped = when (t) {
                    "hangingPiece" -> "hung_piece"
                    "fork", "pin" -> "allowed_tactic"
                    "backRank", "mateIn1", "mateIn2" -> "missed_mate"
                    "endgame" -> "endgame"
                    else -> "missed_tactic"
                }
                themeCounts[mapped] = (themeCounts[mapped] ?: 0) + 1
            }
        }
        save()
    }

    fun recordQuiz(score: Int, total: Int) {
        quizzesTaken++
        quizScoreSum += score
        quizTotalSum += total
        save()
    }

    fun recordGame(stat: SavedGameStat, mistakeThemes: List<String>, phaseAcc: DoubleArray) {
        games.add(stat)
        mistakeThemes.forEach { t ->
            if (t.isNotEmpty()) themeCounts[t] = (themeCounts[t] ?: 0) + 1
        }
        for (i in 0..2) {
            if (phaseAcc[i] >= 0.0) {
                phaseAccSum[i] += phaseAcc[i]
                phaseAccCnt[i]++
            }
        }
        save()
    }

    fun suggestedLevel(): Int {
        val avg = avgAccuracy5()
        return when {
            puzzleRating >= 1500 && avg >= 82.0 -> 2
            puzzleRating >= 1050 && (avg < 0 || avg >= 68.0) -> 1
            else -> 0
        }
    }

    fun avgAccuracy5(): Double {
        val recent = games.takeLast(5)
        return if (recent.isEmpty()) -1.0 else recent.map { it.accuracy }.average()
    }

    fun weakestPhase(): Int {
        var bestIdx = -1
        var lowest = 101.0
        for (i in 0..2) {
            if (phaseAccCnt[i] > 0) {
                val avg = phaseAccSum[i] / phaseAccCnt[i]
                if (avg < lowest) { lowest = avg; bestIdx = i }
            }
        }
        return bestIdx
    }

    fun topWeaknesses(): List<Pair<String, Int>> =
        themeCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }

    fun recommendationsJson(): JSONArray {
        val arr = JSONArray()
        val top = topWeaknesses().firstOrNull()
        if (top != null) {
            val info = KnowledgeData.findTheme(top.first)
            if (info != null) {
                arr.put(
                    JSONObject()
                        .put("title", "Focus: ${info.title}")
                        .put("detail", info.advice)
                        .put("action", "puzzles")
                        .put("arg", info.puzzleTheme)
                )
                arr.put(
                    JSONObject()
                        .put("title", "Recommended lesson")
                        .put("detail", "Review the concepts behind ${info.title.lowercase()}.")
                        .put("action", "lesson")
                        .put("arg", info.lesson)
                )
            }
        }
        val nextLesson = LessonsData.ALL.firstOrNull { it.id !in completedLessons }
        if (nextLesson != null) {
            arr.put(
                JSONObject()
                    .put("title", "Next lesson: ${nextLesson.title}")
                    .put("detail", nextLesson.blurb)
                    .put("action", "lesson")
                    .put("arg", nextLesson.id)
            )
        }
        if (arr.length() < 3) {
            arr.put(
                JSONObject()
                    .put("title", "Daily tactics drill")
                    .put("detail", "Solve 5 puzzles to sharpen pattern recognition.")
                    .put("action", "puzzles")
                    .put("arg", "any")
            )
        }
        return arr
    }

    fun toJson(): JSONObject {
        val gamesArr = JSONArray()
        games.takeLast(20).reversed().forEach { g ->
            gamesArr.put(
                JSONObject()
                    .put("ts", g.ts)
                    .put("white", g.white)
                    .put("black", g.black)
                    .put("result", g.result)
                    .put("opening", g.opening)
                    .put("userColor", g.userColor)
                    .put("accuracy", g.accuracy)
                    .put("moves", g.moves)
            )
        }
        val weakArr = JSONArray()
        topWeaknesses().forEach { (theme, cnt) ->
            val info = KnowledgeData.findTheme(theme)
            weakArr.put(
                JSONObject()
                    .put("theme", theme)
                    .put("title", info?.title ?: theme)
                    .put("advice", info?.advice ?: "")
                    .put("lesson", info?.lesson ?: "b7-safety")
                    .put("puzzleTheme", info?.puzzleTheme ?: "any")
                    .put("count", cnt)
            )
        }
        return JSONObject()
            .put("ok", true)
            .put("puzzleRating", puzzleRating)
            .put("streak", streak)
            .put("bestStreak", bestStreak)
            .put("level", level)
            .put("suggestedLevel", suggestedLevel())
            .put("lessonsDone", completedLessons.size)
            .put("lessonsTotal", LessonsData.ALL.size)
            .put("puzzlesSolved", solvedPuzzles.size)
            .put("puzzlesTotal", PuzzlesData.ROWS.size)
            .put("playerGames", games.size)
            .put("avgAccuracy5", avgAccuracy5())
            .put("weakestPhase", weakestPhase())
            .put("games", gamesArr)
            .put("weaknesses", weakArr)
            .put("recommendations", recommendationsJson())
    }
}
