package com.chesscoach.app.nativebridge

import org.json.JSONArray
import org.json.JSONObject

data class LegalMoveDto(val from: Int, val to: Int, val promo: Int, val uci: String)
data class ArrowDto(val from: Int, val to: Int, val color: String, val kind: String = "")
data class TermDto(val title: String, val text: String)
data class AltLineDto(
    val index: Int,
    val san: String,
    val eval: String,
    val idea: String,
    val line: String,
    val rank: Int = 0,
    val isPlayed: Boolean = false,
    val pvUcis: List<String> = emptyList(),
)
data class PreviewMoveDto(val index: Int, val label: String)
data class PvStepDto(val plyOffset: Int, val moveLabel: String, val uci: String, val san: String, val note: String)
data class AskSectionDto(val heading: String, val items: List<String>)
data class CompareRowDto(val label: String, val played: String, val best: String, val verdict: Int)
data class ConceptDto(val name: String, val idea: String, val spot: String, val habit: String)
data class SideLineMoveDto(
    val nodeId: Int,
    val label: String,
    val san: String,
    val reviewed: Boolean,
    val cls: String,
    val symbol: String,
    val color: String,
    val isActive: Boolean,
)
data class SideLineRowDto(
    val afterPly: Int,
    val depth: Int,
    val moves: List<SideLineMoveDto>,
)
data class ImportValidationDto(
    val valid: Boolean = false,
    val kind: String = "none", // "none", "fen", "pgn"
    val summary: String = "",
    val error: String = "",
)

data class MoveItemDto(
    val ply: Int,
    val nodeId: Int = -1,
    val fullmove: Int,
    val stm: Int,
    val san: String,
    val uci: String,
    val reviewed: Boolean,
    val cls: String,
    val symbol: String,
    val color: String,
    val theme: String = "",
    val drop: Double = 0.0,
    val bestSan: String = "",
    val bestUci: String = "",
    val leftBook: Boolean = false,
    val theoryMoves: List<String> = emptyList(),
    val beforeFen: String = "",
)

data class ReviewDto(
    val ply: Int,
    val label: String,
    val san: String,
    val mover: Int,
    val cls: String,
    val theme: String = "",
    val symbol: String,
    val badge: String,
    val color: String,
    val isBest: Boolean,
    val confirmed: Boolean,
    val drop: Double,
    val wpBest: Double,
    val wpPlayed: Double,
    val bestSan: String,
    val bestUci: String = "",
    val beforeFen: String = "",
    val hasBest: Boolean,
    val hasAfterPv: Boolean,
    val hasBestPv: Boolean,
    val summary: String,
    val special: String,
    val what: List<String>,
    val why: List<String>,
    val fix: List<String>,
    val idea: List<String>,
    val threatsBefore: List<String>,
    val threatsAfter: List<String>,
    val lesson: String,
    val think: String,
    val evalBefore: String = "",
    val evalAfter: String = "",
    val evalBeforePlain: String,
    val evalAfterPlain: String,
    val openingName: String,
    val eco: String,
    val openingIdea: String,
    val book: Boolean,
    val leftBook: Boolean = false,
    val theoryMoves: List<String> = emptyList(),
    val betterWalk: List<String> = emptyList(),
    val punishWalk: List<String> = emptyList(),
    val prevOppErrorKind: String = "",
    val compare: List<CompareRowDto> = emptyList(),
    val concept: ConceptDto? = null,
    val bestSteps: List<PvStepDto> = emptyList(),
    val afterSteps: List<PvStepDto> = emptyList(),
    val terms: List<TermDto>,
    val alts: List<AltLineDto>,
)

data class SessionSnapshot(
    val sessionId: Int = 1,
    val gameId: String = "default",
    val gameTitle: String = "Analysis",
    val isVariation: Boolean = false,
    val branchPly: Int = -1,
    val inVariation: Boolean = false,
    val hasSideLines: Boolean = false,
    val activeNodeId: Int = 0,
    val treeLocked: Boolean = false,
    val branchPointPly: Int = -1,
    val assisted: Boolean = false,
    val excludedFromProgress: Boolean = false,
    val resigned: Boolean = false,
    val allReviewed: Boolean = false,
    val openingName: String = "",
    val whiteName: String = "",
    val blackName: String = "",
    val eventName: String = "",
    val startFen: String = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
    val fen: String = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
    val board: String = "RNBQKBNRPPPPPPPP................................pppppppprnbqkbnr",
    val stm: Int = 0,
    val inCheck: Boolean = false,
    val inCheckSq: Int = -1,
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val mode: String = "free",
    val human: Int = 0,
    val whiteIsEngine: Boolean = false,
    val blackIsEngine: Boolean = false,
    val whiteElo: Int = 1400,
    val blackElo: Int = 1400,
    val whiteLimitStrength: Boolean = true,
    val blackLimitStrength: Boolean = true,
    val isEngineTurn: Boolean = false,
    val isCvC: Boolean = false,
    val hasEngineSide: Boolean = false,
    val analyseAs: Int = -1,
    val flipped: Boolean = false,
    val cursor: Int = 0,
    val totalPlies: Int = 0,
    val gameOver: Boolean = false,
    val gameStatus: String = "ongoing",
    val result: String = "*",
    val level: Int = 0,
    val oppElo: Int = 1400,
    val limitStrength: Boolean = true,
    val depth: Int = 12,
    val multiPv: Int = 3,
    val searchTimeMs: Int = 0,
    val threads: Int = 1,
    val hashMb: Int = 32,
    val oppMs: Int = 450,
    val liveCoaching: Boolean = true,
    val showArrows: Boolean = true,
    val explainTerms: Boolean = true,
    val coachReady: Boolean = false,
    val oppReady: Boolean = false,
    val statusNote: String = "",
    val evalText: String = "",
    val evalWinPct: Double = 50.0,
    val hintSq: Int = -1,
    val badgeSq: Int = -1,
    val badgeText: String = "",
    val badgeColor: String = "",
    val previewing: Boolean = false,
    val previewIdx: Int = 0,
    val previewMoves: List<PreviewMoveDto> = emptyList(),
    val arrows: List<ArrowDto> = emptyList(),
    val moves: List<MoveItemDto> = emptyList(),
    val mainMoves: List<MoveItemDto> = emptyList(),
    val sideLines: List<SideLineRowDto> = emptyList(),
    val evalGraph: List<Double?> = emptyList(),
    val review: ReviewDto? = null,
    val prevUserReview: ReviewDto? = null,
    val oppWarnings: List<String> = emptyList(),
    val oppOpportunity: String = "",
)

data class ThreatMoveDto(
    val uci: String,
    val from: Int,
    val to: Int,
    val kind: String,
    val gain: Int,
    val san: String,
    val text: String,
)

data class ThreatsAgainstDto(
    val kind: String, // "none", "mate", "win"
    val victimColor: Int,
    val maxGain: Int,
    val threats: List<ThreatMoveDto>,
)

data class LegalMovesSeqDto(
    val ok: Boolean,
    val fen: String = "",
    val board: String = "",
    val stm: Int = 0,
    val inCheck: Boolean = false,
    val inCheckSq: Int = -1,
    val moves: List<LegalMoveDto> = emptyList(),
)

data class VariationBranchDto(
    val branchPly: Int,
    val parentTitle: String,
    val startFen: String,
    val newMoves: List<String>,
    val analyseAs: Int,
)

data class FocusInfo(
    val theme: String,
    val title: String,
    val shortPrompt: String,
    val count: Int,
)

data class FocusOutcome(
    val focus: FocusInfo,
    val brokenMoves: List<MoveItemDto>,
)

data class GuidedReviewItem(
    val ply: Int,
    val san: String,
    val moveLabel: String,
    val beforeFen: String,
    val bestSan: String,
    val bestUci: String,
    val acceptedUcis: List<String>,
    val explanation: List<String>,
    val cls: String,
    val drop: Double,
)

data class HintDto(
    val level: Int,
    val highlightSq: Int,
    val san: String,
    val evalText: String,
    val reason: String,
    val line: String,
)

data class PosAnalysisLineDto(
    val san: String,
    val uci: String,
    val evalText: String,
    val pvText: String,
    val idea: String,
    val pvUcis: List<String> = emptyList(),
)
data class PosAnalysisDto(
    val evalText: String,
    val words: String,
    val sideToMove: Int,
    val pressureWhite: List<String>,
    val pressureBlack: List<String>,
    val lines: List<PosAnalysisLineDto>,
    val fen: String = "",
)

data class StoryMomentDto(val ply: Int, val label: String, val cls: String, val color: String, val colorName: String, val summary: String, val wpBest: Int, val wpPlayed: Int)
data class MissedChanceDto(val oppPly: Int, val oppLabel: String, val moverName: String, val playedSan: String, val bestSan: String)
data class SideSummaryDto(
    val color: Int,
    val playerName: String,
    val accuracy: Double,
    val avgCpLoss: Int,
    val counts: List<Int>,
    val openingAcc: Double,
    val middlegameAcc: Double,
    val endgameAcc: Double,
    val critical: List<StoryMomentDto>,
    val advice: List<Pair<String, Int>>,
    val drills: List<String>,
)
data class RecommendationDto(val title: String, val detail: String, val action: String, val arg: String)
data class GameSummaryDto(
    val hasAnyReview: Boolean,
    val resultText: String = "",
    val decisivePly: Int = -1,
    val decisiveLabel: String = "",
    val decisiveWinner: String = "",
    val turningPoints: List<StoryMomentDto> = emptyList(),
    val missedChances: List<MissedChanceDto> = emptyList(),
    val sides: List<SideSummaryDto> = emptyList(),
    val recommendations: List<RecommendationDto> = emptyList(),
)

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

data class AskAltLineDto(
    val rank: Int = 0,
    val isPlayed: Boolean = false,
    val san: String = "",
    val eval: String = "",
    val idea: String = "",
    val line: String = "",
    val previewFen: String = "",
    val pvUcis: List<String> = emptyList(),
)

data class AskAnswerDto(
    val html: String,
    val action: String,
    val arg: String,
    val arrows: List<String>,
    val title: String = "",
    val badgeColor: String = "",
    val evalTag: String = "",
    val evalBefore: String = "",
    val evalAfter: String = "",
    val evalBeforePlain: String = "",
    val evalAfterPlain: String = "",
    val wpBefore: Int = -1,
    val wpAfter: Int = -1,
    val summary: String = "",
    val sections: List<AskSectionDto> = emptyList(),
    val steps: List<PvStepDto> = emptyList(),
    val alts: List<AskAltLineDto> = emptyList(),
    val previewFen: String = "",
    val previewUcis: List<String> = emptyList(),
    val followUps: List<String> = emptyList(),
)

data class AskChatItem(
    val isUser: Boolean,
    val text: String,
    val action: String = "",
    val arg: String = "",
    val title: String = "",
    val badgeColor: String = "",
    val evalTag: String = "",
    val evalBefore: String = "",
    val evalAfter: String = "",
    val evalBeforePlain: String = "",
    val evalAfterPlain: String = "",
    val wpBefore: Int = -1,
    val wpAfter: Int = -1,
    val summary: String = "",
    val sections: List<AskSectionDto> = emptyList(),
    val steps: List<PvStepDto> = emptyList(),
    val alts: List<AskAltLineDto> = emptyList(),
    val previewFen: String = "",
    val previewUcis: List<String> = emptyList(),
    val followUps: List<String> = emptyList(),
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

object BridgeParser {
    private fun safeJsonObject(json: String): JSONObject? = try {
        JSONObject(json)
    } catch (_: Exception) {
        null
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { optString(it) }
    }

    private fun JSONArray?.toIntList(): List<Int> {
        if (this == null) return emptyList()
        return List(length()) { optInt(it) }
    }

    private fun JSONArray?.toPvSteps(): List<PvStepDto> {
        if (this == null) return emptyList()
        return List(length()) { i ->
            getJSONObject(i).let {
                PvStepDto(
                    plyOffset = it.optInt("plyOffset", i),
                    moveLabel = it.optString("moveLabel"),
                    uci = it.optString("uci"),
                    san = it.optString("san"),
                    note = it.optString("note"),
                )
            }
        }
    }

    fun parseReview(o: JSONObject?): ReviewDto? {
        if (o == null) return null
        val terms = o.optJSONArray("terms")?.let { arr ->
            List(arr.length()) { i -> arr.getJSONObject(i).let { TermDto(it.optString("title"), it.optString("text")) } }
        } ?: emptyList()
        val alts = o.optJSONArray("alts")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    AltLineDto(
                        index = it.optInt("index"),
                        san = it.optString("san"),
                        eval = it.optString("eval"),
                        idea = it.optString("idea"),
                        line = it.optString("line"),
                        rank = it.optInt("rank", i + 1),
                        isPlayed = it.optBoolean("isPlayed", false),
                        pvUcis = it.optJSONArray("pvUcis").toStringList(),
                    )
                }
            }
        } ?: emptyList()
        val compare = o.optJSONArray("compare")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    CompareRowDto(
                        label = it.optString("label"),
                        played = it.optString("played"),
                        best = it.optString("best"),
                        verdict = it.optInt("verdict", 0),
                    )
                }
            }
        } ?: emptyList()
        val concept = o.optJSONObject("concept")?.let { c ->
            ConceptDto(
                name = c.optString("name"),
                idea = c.optString("idea"),
                spot = c.optString("spot"),
                habit = c.optString("habit"),
            )
        }
        return ReviewDto(
            ply = o.optInt("ply"),
            label = o.optString("label"),
            san = o.optString("san"),
            mover = o.optInt("mover"),
            cls = o.optString("cls"),
            theme = o.optString("theme", ""),
            symbol = o.optString("symbol"),
            badge = o.optString("badge"),
            color = o.optString("color"),
            isBest = o.optBoolean("isBest"),
            confirmed = o.optBoolean("confirmed"),
            drop = o.optDouble("drop", 0.0),
            wpBest = o.optDouble("wpBest", 50.0),
            wpPlayed = o.optDouble("wpPlayed", 50.0),
            bestSan = o.optString("bestSan"),
            bestUci = o.optString("bestUci", ""),
            beforeFen = o.optString("beforeFen", ""),
            hasBest = o.optBoolean("hasBest"),
            hasAfterPv = o.optBoolean("hasAfterPv"),
            hasBestPv = o.optBoolean("hasBestPv"),
            summary = o.optString("summary"),
            special = o.optString("special"),
            what = o.optJSONArray("what").toStringList(),
            why = o.optJSONArray("why").toStringList(),
            fix = o.optJSONArray("fix").toStringList(),
            idea = o.optJSONArray("idea").toStringList(),
            threatsBefore = o.optJSONArray("threatsBefore").toStringList(),
            threatsAfter = o.optJSONArray("threatsAfter").toStringList(),
            lesson = o.optString("lesson"),
            think = o.optString("think"),
            evalBefore = o.optString("evalBefore", ""),
            evalAfter = o.optString("evalAfter", ""),
            evalBeforePlain = o.optString("evalBeforePlain"),
            evalAfterPlain = o.optString("evalAfterPlain"),
            openingName = o.optString("openingName"),
            eco = o.optString("eco"),
            openingIdea = o.optString("openingIdea"),
            book = o.optBoolean("book"),
            leftBook = o.optBoolean("leftBook", false),
            theoryMoves = o.optJSONArray("theoryMoves").toStringList(),
            betterWalk = o.optJSONArray("betterWalk").toStringList(),
            punishWalk = o.optJSONArray("punishWalk").toStringList(),
            prevOppErrorKind = o.optString("prevOppErrorKind", ""),
            compare = compare,
            concept = concept,
            bestSteps = o.optJSONArray("bestSteps").toPvSteps(),
            afterSteps = o.optJSONArray("afterSteps").toPvSteps(),
            terms = terms,
            alts = alts,
        )
    }

    private fun JSONArray?.toMoveItems(): List<MoveItemDto> {
        if (this == null) return emptyList()
        return List(length()) { i ->
            getJSONObject(i).let {
                MoveItemDto(
                    ply = it.optInt("ply"),
                    nodeId = it.optInt("nodeId", -1),
                    fullmove = it.optInt("fullmove"),
                    stm = it.optInt("stm"),
                    san = it.optString("san"),
                    uci = it.optString("uci"),
                    reviewed = it.optBoolean("reviewed"),
                    cls = it.optString("cls"),
                    symbol = it.optString("symbol"),
                    color = it.optString("color"),
                    theme = it.optString("theme", ""),
                    drop = it.optDouble("drop", 0.0),
                    bestSan = it.optString("bestSan", ""),
                    bestUci = it.optString("bestUci", ""),
                    leftBook = it.optBoolean("leftBook", false),
                    theoryMoves = it.optJSONArray("theoryMoves").toStringList(),
                    beforeFen = it.optString("beforeFen", ""),
                )
            }
        }
    }

    fun parseImportValidation(json: String): ImportValidationDto {
        return try {
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) {
                ImportValidationDto(valid = false, error = o.optString("error", "Could not check input."))
            } else {
                ImportValidationDto(
                    valid = o.optBoolean("valid", false),
                    kind = o.optString("kind", "none"),
                    summary = o.optString("summary", ""),
                    error = o.optString("error", ""),
                )
            }
        } catch (_: Exception) {
            ImportValidationDto(valid = false, error = "Could not check input.")
        }
    }

    fun parseSnapshot(json: String): SessionSnapshot? {
        val o = safeJsonObject(json) ?: return null
        if (!o.optBoolean("ok", false)) return null
        val arrows = o.optJSONArray("arrows")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    ArrowDto(it.optInt("from"), it.optInt("to"), it.optString("color"), it.optString("kind", ""))
                }
            }
        } ?: emptyList()
        val moves = o.optJSONArray("moves").toMoveItems()
        val mainMoves = o.optJSONArray("mainMoves").toMoveItems()
        val sideLines = o.optJSONArray("sideLines")?.let { arr ->
            List(arr.length()) { i ->
                val row = arr.getJSONObject(i)
                val rowMoves = row.optJSONArray("moves")?.let { ma ->
                    List(ma.length()) { j ->
                        val mo = ma.getJSONObject(j)
                        SideLineMoveDto(
                            nodeId = mo.optInt("nodeId", -1),
                            label = mo.optString("label"),
                            san = mo.optString("san"),
                            reviewed = mo.optBoolean("reviewed"),
                            cls = mo.optString("cls"),
                            symbol = mo.optString("symbol"),
                            color = mo.optString("color"),
                            isActive = mo.optBoolean("isActive"),
                        )
                    }
                } ?: emptyList()
                SideLineRowDto(
                    afterPly = row.optInt("afterPly", 0),
                    depth = row.optInt("depth", 0),
                    moves = rowMoves,
                )
            }
        } ?: emptyList()
        val evalGraph = o.optJSONArray("evalGraph")?.let { arr ->
            List(arr.length()) { i -> if (arr.isNull(i)) null else arr.optDouble(i) }
        } ?: emptyList()
        val previewMoves = o.optJSONArray("previewMoves")?.let { arr ->
            List(arr.length()) { i -> arr.getJSONObject(i).let { PreviewMoveDto(it.optInt("index"), it.optString("label")) } }
        } ?: emptyList()
        return SessionSnapshot(
            sessionId = o.optInt("sessionId", 1),
            gameId = o.optString("gameId", "default"),
            gameTitle = o.optString("gameTitle", "Analysis"),
            isVariation = o.optBoolean("isVariation", false),
            branchPly = o.optInt("branchPly", -1),
            inVariation = o.optBoolean("inVariation", false),
            hasSideLines = o.optBoolean("hasSideLines", false),
            activeNodeId = o.optInt("activeNodeId", 0),
            treeLocked = o.optBoolean("treeLocked", false),
            branchPointPly = o.optInt("branchPointPly", -1),
            assisted = o.optBoolean("assisted", false),
            excludedFromProgress = o.optBoolean("excludedFromProgress", false),
            resigned = o.optBoolean("resigned", false),
            allReviewed = o.optBoolean("allReviewed", false),
            openingName = o.optString("openingName", ""),
            whiteName = o.optString("whiteName", ""),
            blackName = o.optString("blackName", ""),
            eventName = o.optString("eventName", ""),
            startFen = o.optString("startFen", "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"),
            fen = o.optString("fen"),
            board = o.optString("board"),
            stm = o.optInt("stm"),
            inCheck = o.optBoolean("inCheck"),
            inCheckSq = o.optInt("inCheckSq", -1),
            lastFrom = o.optInt("lastFrom", -1),
            lastTo = o.optInt("lastTo", -1),
            mode = o.optString("mode", "free"),
            human = o.optInt("human", 0),
            whiteIsEngine = o.optBoolean("whiteIsEngine", o.optString("mode", "free") == "play" && o.optInt("human", 0) == 1),
            blackIsEngine = o.optBoolean("blackIsEngine", o.optString("mode", "free") == "play" && o.optInt("human", 0) == 0),
            whiteElo = o.optInt("whiteElo", o.optInt("oppElo", 1400)),
            blackElo = o.optInt("blackElo", o.optInt("oppElo", 1400)),
            whiteLimitStrength = o.optBoolean("whiteLimitStrength", o.optBoolean("limitStrength", true)),
            blackLimitStrength = o.optBoolean("blackLimitStrength", o.optBoolean("limitStrength", true)),
            isEngineTurn = o.optBoolean("isEngineTurn", false),
            isCvC = o.optBoolean("isCvC", false),
            hasEngineSide = o.optBoolean("hasEngineSide", o.optString("mode", "free") == "play"),
            analyseAs = o.optInt("analyseAs", -1),
            flipped = o.optBoolean("flipped"),
            cursor = o.optInt("cursor"),
            totalPlies = o.optInt("totalPlies"),
            gameOver = o.optBoolean("gameOver"),
            gameStatus = o.optString("gameStatus", "ongoing"),
            result = o.optString("result", "*"),
            level = o.optInt("level", 0),
            oppElo = o.optInt("oppElo", 1400),
            limitStrength = o.optBoolean("limitStrength", true),
            depth = o.optInt("depth", 12),
            multiPv = o.optInt("multiPv", 3),
            searchTimeMs = o.optInt("searchTimeMs", 0),
            threads = o.optInt("threads", 1),
            hashMb = o.optInt("hashMb", 32),
            oppMs = o.optInt("oppMs", 450),
            liveCoaching = o.optBoolean("liveCoaching", true),
            showArrows = o.optBoolean("showArrows", true),
            explainTerms = o.optBoolean("explainTerms", true),
            coachReady = o.optBoolean("coachReady"),
            oppReady = o.optBoolean("oppReady"),
            statusNote = o.optString("statusNote", ""),
            evalText = o.optString("evalText"),
            evalWinPct = o.optDouble("evalWinPct", 50.0),
            hintSq = o.optInt("hintSq", -1),
            badgeSq = o.optInt("badgeSq", -1),
            badgeText = o.optString("badgeText"),
            badgeColor = o.optString("badgeColor"),
            previewing = o.optBoolean("previewing"),
            previewIdx = o.optInt("previewIdx"),
            previewMoves = previewMoves,
            arrows = arrows,
            moves = moves,
            mainMoves = mainMoves,
            sideLines = sideLines,
            evalGraph = evalGraph,
            review = parseReview(o.optJSONObject("review")),
            prevUserReview = parseReview(o.optJSONObject("prevUserReview")),
            oppWarnings = o.optJSONArray("oppWarnings").toStringList(),
            oppOpportunity = o.optString("oppOpportunity"),
        )
    }

    fun parseVariationBranch(json: String): VariationBranchDto? {
        val o = safeJsonObject(json) ?: return null
        if (!o.optBoolean("ok", false) || !o.optBoolean("needsVariation", false)) return null
        return VariationBranchDto(
            branchPly = o.optInt("branchPly", 0),
            parentTitle = o.optString("parentTitle", "Analysis"),
            startFen = o.optString("startFen", ""),
            newMoves = o.optJSONArray("newMoves").toStringList(),
            analyseAs = o.optInt("analyseAs", -1),
        )
    }

    fun parseLegalMoves(json: String): List<LegalMoveDto> {
        val o = safeJsonObject(json) ?: return emptyList()
        if (!o.optBoolean("ok", false)) return emptyList()
        val arr = o.optJSONArray("moves") ?: return emptyList()
        return List(arr.length()) { i ->
            arr.getJSONObject(i).let { LegalMoveDto(it.optInt("from"), it.optInt("to"), it.optInt("promo"), it.optString("uci")) }
        }
    }

    fun parseLegalMovesSeq(json: String): LegalMovesSeqDto {
        val o = safeJsonObject(json) ?: return LegalMovesSeqDto(ok = false)
        if (!o.optBoolean("ok", false)) return LegalMovesSeqDto(ok = false)
        val arr = o.optJSONArray("moves") ?: JSONArray()
        val moves = List(arr.length()) { i ->
            arr.getJSONObject(i).let { LegalMoveDto(it.optInt("from"), it.optInt("to"), it.optInt("promo"), it.optString("uci")) }
        }
        return LegalMovesSeqDto(
            ok = true,
            fen = o.optString("fen", ""),
            board = o.optString("board", ""),
            stm = o.optInt("stm", 0),
            inCheck = o.optBoolean("inCheck", false),
            inCheckSq = o.optInt("inCheckSq", -1),
            moves = moves,
        )
    }

    fun parseThreatsAgainst(json: String): ThreatsAgainstDto? {
        val o = safeJsonObject(json) ?: return null
        if (!o.optBoolean("ok", false)) return null
        val arr = o.optJSONArray("threats") ?: JSONArray()
        val list = List(arr.length()) { i ->
            arr.getJSONObject(i).let {
                ThreatMoveDto(
                    uci = it.optString("uci"),
                    from = it.optInt("from"),
                    to = it.optInt("to"),
                    kind = it.optString("kind"),
                    gain = it.optInt("gain"),
                    san = it.optString("san"),
                    text = it.optString("text"),
                )
            }
        }
        return ThreatsAgainstDto(
            kind = o.optString("kind", "none"),
            victimColor = o.optInt("victimColor", 0),
            maxGain = o.optInt("maxGain", 0),
            threats = list,
        )
    }

    fun parseSummary(json: String): GameSummaryDto {
        val o = safeJsonObject(json) ?: return GameSummaryDto(false)
        if (!o.optBoolean("ok", false) || !o.optBoolean("hasAnyReview", false)) return GameSummaryDto(false)
        fun moments(arr: JSONArray?): List<StoryMomentDto> {
            if (arr == null) return emptyList()
            return List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    StoryMomentDto(
                        it.optInt("ply"), it.optString("label"), it.optString("cls"),
                        it.optString("color"), it.optString("colorName"), it.optString("summary"),
                        it.optInt("wpBest"), it.optInt("wpPlayed")
                    )
                }
            }
        }
        val st = o.optJSONObject("story")
        val missed = st?.optJSONArray("missedChances")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    MissedChanceDto(it.optInt("oppPly"), it.optString("oppLabel"), it.optString("moverName"), it.optString("playedSan"), it.optString("bestSan"))
                }
            }
        } ?: emptyList()
        val sides = o.optJSONArray("sides")?.let { arr ->
            List(arr.length()) { i ->
                val s = arr.getJSONObject(i)
                val adv = s.optJSONArray("advice")?.let { aa ->
                    List(aa.length()) { k -> aa.getJSONObject(k).let { it.optString("text") to it.optInt("count") } }
                } ?: emptyList()
                SideSummaryDto(
                    color = s.optInt("color"),
                    playerName = s.optString("playerName"),
                    accuracy = s.optDouble("accuracy"),
                    avgCpLoss = s.optInt("avgCpLoss"),
                    counts = s.optJSONArray("counts").toIntList(),
                    openingAcc = s.optDouble("openingAcc", -1.0),
                    middlegameAcc = s.optDouble("middlegameAcc", -1.0),
                    endgameAcc = s.optDouble("endgameAcc", -1.0),
                    critical = moments(s.optJSONArray("critical")),
                    advice = adv,
                    drills = s.optJSONArray("drills").toStringList(),
                )
            }
        } ?: emptyList()
        val recs = o.optJSONArray("recommendations")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let { RecommendationDto(it.optString("title"), it.optString("detail"), it.optString("action"), it.optString("arg")) }
            }
        } ?: emptyList()
        return GameSummaryDto(
            hasAnyReview = true,
            resultText = st?.optString("resultText") ?: "",
            decisivePly = st?.optInt("decisivePly", -1) ?: -1,
            decisiveLabel = st?.optString("decisiveLabel") ?: "",
            decisiveWinner = st?.optString("decisiveWinner") ?: "",
            turningPoints = moments(st?.optJSONArray("turningPoints")),
            missedChances = missed,
            sides = sides,
            recommendations = recs,
        )
    }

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

    fun parseAskAnswer(json: String): AskAnswerDto {
        val o = safeJsonObject(json) ?: return AskAnswerDto(html = "<p>Could not read coach response.</p>", action = "", arg = "", arrows = emptyList())
        val sections = o.optJSONArray("sections")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    AskSectionDto(
                        heading = it.optString("heading"),
                        items = it.optJSONArray("items").toStringList(),
                    )
                }
            }
        } ?: emptyList()
        val alts = o.optJSONArray("alts")?.let { arr ->
            List(arr.length()) { i ->
                arr.getJSONObject(i).let {
                    AskAltLineDto(
                        rank = it.optInt("rank", i + 1),
                        isPlayed = it.optBoolean("isPlayed", false),
                        san = it.optString("san"),
                        eval = it.optString("eval"),
                        idea = it.optString("idea"),
                        line = it.optString("line"),
                        previewFen = it.optString("previewFen"),
                        pvUcis = it.optJSONArray("pvUcis").toStringList(),
                    )
                }
            }
        } ?: emptyList()
        return AskAnswerDto(
            html = o.optString("html"),
            action = o.optString("action"),
            arg = o.optString("arg"),
            arrows = o.optJSONArray("arrows").toStringList(),
            title = o.optString("title"),
            badgeColor = o.optString("badgeColor"),
            evalTag = o.optString("evalTag"),
            evalBefore = o.optString("evalBefore"),
            evalAfter = o.optString("evalAfter"),
            evalBeforePlain = o.optString("evalBeforePlain"),
            evalAfterPlain = o.optString("evalAfterPlain"),
            wpBefore = o.optInt("wpBefore", -1),
            wpAfter = o.optInt("wpAfter", -1),
            summary = o.optString("summary"),
            sections = sections,
            steps = o.optJSONArray("steps").toPvSteps(),
            alts = alts,
            previewFen = o.optString("previewFen"),
            previewUcis = o.optJSONArray("previewUcis").toStringList(),
            followUps = o.optJSONArray("followUps").toStringList(),
        )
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
