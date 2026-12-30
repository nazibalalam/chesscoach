package com.chesscoach.app.nativebridge

import org.json.JSONArray
import org.json.JSONObject

data class LessonSummaryDto(val id: String, val title: String, val blurb: String, val level: Int, val pageCount: Int, val done: Boolean)
data class LessonPageDto(
    val kind: String,
    val title: String,
    val body: String,
    val fen: String,
    val demo: List<String>,
    val arrows: List<String>,
    val marks: List<String>,
    val theme: String,
    val count: Int,
)
data class LessonDetailDto(val id: String, val title: String, val blurb: String, val level: Int, val done: Boolean, val pages: List<LessonPageDto>)

data class PuzzleThemeDto(val id: String, val label: String)
data class PuzzleDto(
    val id: String,
    val fen: String,
    val title: String,
    val note: String,
    val rating: Int,
    val fromGame: Boolean,
    val sol: List<String>,
    val accepted: List<String>,
    val themes: List<String>,
    val themeLabels: List<String>,
    val explanation: List<String>,
)

data class QuizQuestionDto(
    val topic: String,
    val prompt: String,
    val fen: String,
    val options: List<String>,
    val correct: Int,
    val explain: String,
    val lesson: String,
    val level: Int,
)


data class GameRecordDto(val ts: Long, val white: String, val black: String, val result: String, val opening: String, val userColor: Int, val accuracy: Double, val moves: Int)
data class WeaknessDto(val theme: String, val title: String, val advice: String, val lesson: String, val puzzleTheme: String, val count: Int)
data class ProgressDto(
    val puzzleRating: Int = 1000,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val level: Int = 0,
    val suggestedLevel: Int = 0,
    val lessonsDone: Int = 0,
    val lessonsTotal: Int = 25,
    val puzzlesSolved: Int = 0,
    val puzzlesTotal: Int = 186,
    val playerGames: Int = 0,
    val avgAccuracy5: Double = -1.0,
    val weakestPhase: Int = -1,
    val games: List<GameRecordDto> = emptyList(),
    val weaknesses: List<WeaknessDto> = emptyList(),
    val recommendations: List<RecommendationDto> = emptyList(),
)

internal object LearningParser {
    fun parseLessons(json: String): List<LessonSummaryDto> {
        val arr = safeJsonObject(json)?.optJSONArray("lessons") ?: return emptyList()
        return List(arr.length()) { i ->
            arr.getJSONObject(i).let {
                LessonSummaryDto(it.optString("id"), it.optString("title"), it.optString("blurb"), it.optInt("level"), it.optInt("pageCount"), it.optBoolean("done"))
            }
        }
    }

    fun parseLessonDetail(json: String): LessonDetailDto? {
        val o = safeJsonObject(json) ?: return null
        if (!o.optBoolean("ok", false)) return null
        val pages = o.optJSONArray("pages")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    LessonPageDto(
                        it.optString("kind"), it.optString("title"), it.optString("body"),
                        it.optString("fen"), it.optJSONArray("demo").toStringList(),
                        it.optJSONArray("arrows").toStringList(), it.optJSONArray("marks").toStringList(),
                        it.optString("theme"), it.optInt("count", 3)
                    )
                }
            }
        } ?: emptyList()
        return LessonDetailDto(o.optString("id"), o.optString("title"), o.optString("blurb"), o.optInt("level"), o.optBoolean("done"), pages)
    }

    fun parsePuzzle(o: JSONObject): PuzzleDto {
        return PuzzleDto(
            id = o.optString("id"),
            fen = o.optString("fen"),
            title = o.optString("title"),
            note = o.optString("note"),
            rating = o.optInt("rating", 1000),
            fromGame = o.optBoolean("fromGame"),
            sol = o.optJSONArray("sol").toStringList(),
            accepted = o.optJSONArray("accepted").toStringList(),
            themes = o.optJSONArray("themes").toStringList(),
            themeLabels = o.optJSONArray("themeLabels").toStringList(),
            explanation = o.optJSONArray("explanation").toStringList(),
        )
    }

    fun parsePuzzleThemes(json: String): Pair<Int, List<PuzzleThemeDto>> {
        val o = safeJsonObject(json) ?: return 0 to emptyList()
        val arr = o.optJSONArray("themes") ?: return 0 to emptyList()
        val list = List(arr.length()) { i -> arr.getJSONObject(i).let { PuzzleThemeDto(it.optString("id"), it.optString("label")) } }
        return o.optInt("totalCount", 186) to list
    }

    fun parseQuiz(json: String): List<QuizQuestionDto> {
        val arr = safeJsonObject(json)?.optJSONArray("questions") ?: return emptyList()
        return List(arr.length()) { i ->
            arr.getJSONObject(i).let {
                QuizQuestionDto(
                    it.optString("topic"), it.optString("prompt"), it.optString("fen"),
                    it.optJSONArray("options").toStringList(), it.optInt("correct"),
                    it.optString("explain"), it.optString("lesson"), it.optInt("level")
                )
            }
        }
    }


    fun parseProgress(json: String): ProgressDto {
        val o = safeJsonObject(json) ?: return ProgressDto()
        if (!o.optBoolean("ok", false)) return ProgressDto()
        val games = o.optJSONArray("games")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    GameRecordDto(
                        it.optLong("ts"), it.optString("white"), it.optString("black"),
                        it.optString("result"), it.optString("opening"), it.optInt("userColor"),
                        it.optDouble("accuracy"), it.optInt("moves")
                    )
                }
            }
        } ?: emptyList()
        val weaknesses = o.optJSONArray("weaknesses")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    WeaknessDto(
                        it.optString("theme"), it.optString("title"), it.optString("advice"),
                        it.optString("lesson"), it.optString("puzzleTheme"), it.optInt("count")
                    )
                }
            }
        } ?: emptyList()
        val recs = o.optJSONArray("recommendations")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let { RecommendationDto(it.optString("title"), it.optString("detail"), it.optString("action"), it.optString("arg")) }
            }
        } ?: emptyList()
        return ProgressDto(
            puzzleRating = o.optInt("puzzleRating", 1000),
            streak = o.optInt("streak"),
            bestStreak = o.optInt("bestStreak"),
            level = o.optInt("level"),
            suggestedLevel = o.optInt("suggestedLevel"),
            lessonsDone = o.optInt("lessonsDone"),
            lessonsTotal = o.optInt("lessonsTotal", 25),
            puzzlesSolved = o.optInt("puzzlesSolved"),
            puzzlesTotal = o.optInt("puzzlesTotal", 186),
            playerGames = o.optInt("playerGames"),
            avgAccuracy5 = o.optDouble("avgAccuracy5", -1.0),
            weakestPhase = o.optInt("weakestPhase", -1),
            games = games,
            weaknesses = weaknesses,
            recommendations = recs,
        )
    }
}
