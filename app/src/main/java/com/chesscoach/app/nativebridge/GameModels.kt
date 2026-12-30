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


internal object GameParser {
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
            review = CoachingParser.parseReview(o.optJSONObject("review")),
            prevUserReview = CoachingParser.parseReview(o.optJSONObject("prevUserReview")),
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

}
