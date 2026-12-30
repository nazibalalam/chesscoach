package com.chesscoach.app.nativebridge

/** Strongly typed response DTOs returned by [EngineBridge], [GameBridge], [ReviewBridge], [AskBridge], etc. */
data class EngineStartDto(
    val ok: Boolean,
    val engineName: String = "",
    val error: String = "",
)

data class EngineStatusDto(
    val coachReady: Boolean = false,
    val oppReady: Boolean = false,
)

data class SafetyNetDto(
    val warn: Boolean = false,
)

data class ActionAckDto(
    val ok: Boolean,
    val error: String = "",
)

data class GameExportDto(
    val id: String,
    val title: String,
    val mode: String,
    val human: Int,
    val hasControllers: Boolean,
    val whiteIsEngine: Boolean,
    val blackIsEngine: Boolean,
    val whiteElo: Int,
    val blackElo: Int,
    val whiteLimitStrength: Boolean,
    val blackLimitStrength: Boolean,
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
)

data class HintResponseDto(
    val hint: HintDto,
    val snapshot: SessionSnapshot?,
)

data class PosAnalysisResponseDto(
    val analysis: PosAnalysisDto,
    val snapshot: SessionSnapshot?,
)

data class ThreatsResponseDto(
    val html: String,
    val snapshot: SessionSnapshot?,
)

data class AskResponseDto(
    val answer: AskAnswerDto,
    val snapshot: SessionSnapshot?,
)

internal object ResponseParser {
    fun parseEngineStart(json: String): EngineStartDto {
        val o = safeJsonObject(json) ?: return EngineStartDto(ok = false, error = "Failed to start Stockfish")
        val ok = o.optBoolean("ok", false)
        return EngineStartDto(
            ok = ok,
            engineName = o.optString("engineName"),
            error = if (ok) "" else o.optString("error", "Failed to start Stockfish"),
        )
    }

    fun parseEngineStatus(json: String): EngineStatusDto? {
        val o = safeJsonObject(json) ?: return null
        return EngineStatusDto(
            coachReady = o.optBoolean("coachReady", false),
            oppReady = o.optBoolean("oppReady", false),
        )
    }

    fun parseAck(json: String, fallbackError: String = "Operation failed"): ActionAckDto {
        val o = safeJsonObject(json) ?: return ActionAckDto(ok = false, error = fallbackError)
        val ok = o.optBoolean("ok", false)
        return ActionAckDto(ok = ok, error = if (ok) "" else o.optString("error", fallbackError))
    }

    fun parseGameExport(json: String): GameExportDto? {
        val o = safeJsonObject(json) ?: return null
        if (!o.optBoolean("ok", false)) return null
        val id = o.optString("id", "").ifBlank { return null }
        val mode = o.optString("mode", "free")
        if (mode != "play" && mode != "free") return null
        val moves = o.optJSONArray("uciMoves").toStringList().filter { it.isNotBlank() }
        val rawTs = o.optLong("updatedAtMs", 0L).let {
            if (it > 0L) it else o.optLong("updatedAt", 0L) * 1000L
        }
        return GameExportDto(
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

    fun parseSafetyNet(json: String): SafetyNetDto {
        val o = safeJsonObject(json) ?: return SafetyNetDto(warn = false)
        return SafetyNetDto(warn = o.optBoolean("ok", false) && o.optBoolean("warn", false))
    }

    fun parseSnapshotOutcome(json: String, fallbackError: String): BridgeOutcome<SessionSnapshot> {
        val o = safeJsonObject(json) ?: return BridgeOutcome.Err(fallbackError)
        return when {
            o.optBoolean("ok", false) -> {
                val snap = GameParser.parseSnapshot(json)
                if (snap != null) BridgeOutcome.Ok(snap) else BridgeOutcome.Err(fallbackError)
            }
            o.optBoolean("cancelled", false) -> BridgeOutcome.Cancelled
            o.optBoolean("skipped", false) -> BridgeOutcome.Skipped
            else -> BridgeOutcome.Err(o.optString("error", fallbackError).ifBlank { fallbackError })
        }
    }

    fun parseHint(json: String): BridgeOutcome<HintResponseDto> {
        val o = safeJsonObject(json) ?: return BridgeOutcome.Err("Invalid hint response")
        if (!o.optBoolean("ok", false)) {
            return if (o.optBoolean("cancelled", false)) BridgeOutcome.Cancelled
            else BridgeOutcome.Err(o.optString("error", "No hint available"))
        }
        val snap = o.optJSONObject("snapshot")?.let { GameParser.parseSnapshot(it.toString()) }
        return BridgeOutcome.Ok(
            HintResponseDto(
                hint = HintDto(
                    level = o.optInt("level"),
                    highlightSq = o.optInt("highlightSq", -1),
                    san = o.optString("san"),
                    evalText = o.optString("evalText"),
                    reason = o.optString("reason"),
                    line = o.optString("line"),
                ),
                snapshot = snap,
            )
        )
    }

    fun parsePosAnalysis(json: String, fallbackFen: String): BridgeOutcome<PosAnalysisResponseDto> {
        val o = safeJsonObject(json) ?: return BridgeOutcome.Err("Invalid analysis response")
        if (!o.optBoolean("ok", false)) {
            return if (o.optBoolean("cancelled", false)) BridgeOutcome.Cancelled
            else BridgeOutcome.Err(o.optString("error", "Analysis unavailable"))
        }
        val snap = o.optJSONObject("snapshot")?.let { GameParser.parseSnapshot(it.toString()) }
        val linesArr = o.optJSONArray("lines")
        val lines = if (linesArr != null) {
            List(linesArr.length()) { i ->
                linesArr.getJSONObject(i).let {
                    PosAnalysisLineDto(
                        san = it.optString("san"),
                        uci = it.optString("uci"),
                        evalText = it.optString("evalText"),
                        pvText = it.optString("pvText"),
                        idea = it.optString("idea"),
                        pvUcis = it.optJSONArray("pvUcis").toStringList(),
                    )
                }
            }
        } else emptyList()
        return BridgeOutcome.Ok(
            PosAnalysisResponseDto(
                analysis = PosAnalysisDto(
                    evalText = o.optString("evalText"),
                    words = o.optString("words"),
                    sideToMove = o.optInt("sideToMove"),
                    pressureWhite = o.optJSONArray("pressureWhite").toStringList(),
                    pressureBlack = o.optJSONArray("pressureBlack").toStringList(),
                    lines = lines,
                    fen = o.optString("fen", fallbackFen),
                ),
                snapshot = snap,
            )
        )
    }

    fun parseThreats(json: String): BridgeOutcome<ThreatsResponseDto> {
        val o = safeJsonObject(json) ?: return BridgeOutcome.Err("Invalid threats response")
        if (!o.optBoolean("ok", false)) {
            return if (o.optBoolean("cancelled", false)) BridgeOutcome.Cancelled
            else BridgeOutcome.Err(o.optString("error", "Threats unavailable"))
        }
        val snap = o.optJSONObject("snapshot")?.let { GameParser.parseSnapshot(it.toString()) }
        return BridgeOutcome.Ok(ThreatsResponseDto(html = o.optString("html"), snapshot = snap))
    }

    fun parseAsk(json: String): BridgeOutcome<AskResponseDto> {
        val o = safeJsonObject(json) ?: return BridgeOutcome.Err("Could not read coach response.")
        if (o.optBoolean("cancelled", false)) return BridgeOutcome.Cancelled
        val snap = o.optJSONObject("snapshot")?.let { GameParser.parseSnapshot(it.toString()) }
        return BridgeOutcome.Ok(AskResponseDto(answer = CoachingParser.parseAskAnswer(json), snapshot = snap))
    }

    fun parseExportPgn(json: String): BridgeResult<String> {
        val o = safeJsonObject(json) ?: return BridgeResult.Err("Could not export PGN")
        return if (o.optBoolean("ok", false)) BridgeResult.Ok(o.optString("pgn"))
        else BridgeResult.Err(o.optString("error", "Could not export PGN"))
    }

    fun parsePickPuzzle(json: String): BridgeResult<PuzzleDto> {
        val o = safeJsonObject(json) ?: return BridgeResult.Err("No puzzle found")
        val pz = o.optJSONObject("puzzle")
        return if (o.optBoolean("ok", false) && pz != null) {
            BridgeResult.Ok(LearningParser.parsePuzzle(pz))
        } else {
            BridgeResult.Err(o.optString("error", "No puzzle found"))
        }
    }

    fun parseMistakePuzzles(json: String): List<PuzzleDto> {
        val arr = safeJsonObject(json)?.optJSONArray("puzzles") ?: return emptyList()
        return List(arr.length()) { i -> LearningParser.parsePuzzle(arr.getJSONObject(i)) }
    }
}
