package com.chesscoach.app.nativebridge

import org.json.JSONArray

data class OpeningMoveDto(
    val san: String = "",
    val uci: String = "",
    val from: Int = -1,
    val to: Int = -1,
    val promo: Int = 0,
)

data class OpeningSidelineDto(
    val label: String = "",
    val moves: List<OpeningMoveDto> = emptyList(),
)

data class OpeningFamilyDto(
    val id: String = "",
    val eco: String = "",
    val name: String = "",
    val category: String = "",
    val side: Int = 0,
    val difficulty: Int = 0,
    val tagline: String = "",
    val idea: String = "",
    val keyPlans: List<String> = emptyList(),
    val mainMoves: List<OpeningMoveDto> = emptyList(),
    val sidelines: List<OpeningSidelineDto> = emptyList(),
    val trapCount: Int = 0,
    val quizCount: Int = 0,
    val conceptCount: Int = 0,
    val attempts: Int = 0,
    val cleanRuns: Int = 0,
    val bestAccuracy: Int = 0,
    val blundersCaught: Int = 0,
    val stage: Int = 0,
    val dueAtSec: Long = 0L,
    val lastPracticedSec: Long = 0L,
    val isMastered: Boolean = false,
    val isDue: Boolean = false,
)

data class OpeningHubDto(
    val bookPositionCount: Int = 0,
    val totalFamilies: Int = 0,
    val masteredCount: Int = 0,
    val dueCount: Int = 0,
    val trapsTotal: Int = 0,
    val trapsSolved: Int = 0,
    val trapStreak: Int = 0,
    val bestTrapStreak: Int = 0,
    val quizTotal: Int = 0,
    val quizAttempts: Int = 0,
    val quizCorrect: Int = 0,
    val conceptTotal: Int = 0,
    val conceptAttempts: Int = 0,
    val conceptCorrect: Int = 0,
    val families: List<OpeningFamilyDto> = emptyList(),
) {
    val quizAccuracyPct: Int get() = if (quizAttempts > 0) (quizCorrect * 100) / quizAttempts else 0
    val conceptAccuracyPct: Int get() = if (conceptAttempts > 0) (conceptCorrect * 100) / conceptAttempts else 0
}

data class BookBranchDto(
    val san: String = "",
    val uci: String = "",
    val from: Int = -1,
    val to: Int = -1,
    val nextFen: String = "",
    val nextName: String = "",
    val nextEco: String = "",
    val replyCount: Int = 0,
    val isMainline: Boolean = false,
    val isCuratedLine: Boolean = false,
    val isSurprise: Boolean = false,
)

data class OpeningPositionDto(
    val fen: String = "",
    val name: String = "",
    val eco: String = "",
    val idea: String = "",
    val ply: Int = 0,
    val isBook: Boolean = false,
    val branches: List<BookBranchDto> = emptyList(),
)

data class OpeningMoveEvalDto(
    val legal: Boolean = false,
    val severity: String = "sound", // repertoire | book | sound | inaccuracy | tactical_blunder | trap_blunder | mate_blunder
    val title: String = "",
    val explanation: String = "",
    val playedSan: String = "",
    val playedUci: String = "",
    val afterFen: String = "",
    val openingName: String = "",
    val openingEco: String = "",
    val bestSan: String = "",
    val bestUci: String = "",
    val bestFrom: Int = -1,
    val bestTo: Int = -1,
    val threatFrom: Int = -1,
    val threatTo: Int = -1,
    val threatSan: String = "",
    val refutationUcis: List<String> = emptyList(),
    val refutationSans: List<String> = emptyList(),
    val materialLoss: Int = 0,
    val inTrap: Boolean = false,
    val trapId: String = "",
)

data class OpeningTrapDto(
    val id: String = "",
    val familyId: String = "",
    val title: String = "",
    val eco: String = "",
    val side: Int = 0,
    val difficulty: Int = 0,
    val setupFen: String = "",
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val triggerNote: String = "",
    val objective: String = "avoid", // avoid | punish
    val prompt: String = "",
    val goodMoves: List<OpeningMoveDto> = emptyList(),
    val trapMoves: List<OpeningMoveDto> = emptyList(),
    val refutationUcis: List<String> = emptyList(),
    val refutationSans: List<String> = emptyList(),
    val explanation: String = "",
    val takeaway: String = "",
    val attempts: Int = 0,
    val solved: Int = 0,
)

data class OpeningQuizOptionDto(
    val san: String = "",
    val uci: String = "",
    val from: Int = -1,
    val to: Int = -1,
    val quality: String = "inaccuracy", // best | ok | inaccuracy | blunder
    val explain: String = "",
)

data class OpeningQuizDto(
    val id: String = "",
    val familyId: String = "",
    val title: String = "",
    val eco: String = "",
    val side: Int = 0,
    val difficulty: Int = 0,
    val setupFen: String = "",
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val prompt: String = "",
    val options: List<OpeningQuizOptionDto> = emptyList(),
)

data class OpeningConceptDto(
    val id: String = "",
    val familyId: String = "",
    val title: String = "",
    val eco: String = "",
    val side: Int = 0,
    val difficulty: Int = 0,
    val setupFen: String = "",
    val afterFen: String = "",
    val highlightSan: String = "",
    val highlightUci: String = "",
    val highlightFrom: Int = -1,
    val highlightTo: Int = -1,
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explain: String = "",
    val followupFrom: Int = -1,
    val followupTo: Int = -1,
    val followupSan: String = "",
)

data class OpeningPunishDto(
    val engineReady: Boolean = false,
    val requestId: Int = 0,
    val evalBeforeText: String = "",
    val evalAfterText: String = "",
    val cpSwing: Int = 0,
    val bestAltSan: String = "",
    val bestAltUci: String = "",
    val punishFrom: Int = -1,
    val punishTo: Int = -1,
    val punishUcis: List<String> = emptyList(),
    val punishSans: List<String> = emptyList(),
    val afterFen: String = "",
)

internal object OpeningParser {
    private fun parseMoveList(arr: JSONArray?): List<OpeningMoveDto> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.optJSONObject(i) ?: return@List OpeningMoveDto()
            OpeningMoveDto(
                san = o.optString("san"),
                uci = o.optString("uci"),
                from = o.optInt("from", -1),
                to = o.optInt("to", -1),
                promo = o.optInt("promo", 0),
            )
        }
    }

    private fun parseBranchObj(o: org.json.JSONObject?): BookBranchDto? {
        o ?: return null
        return BookBranchDto(
            san = o.optString("san"),
            uci = o.optString("uci"),
            from = o.optInt("from", -1),
            to = o.optInt("to", -1),
            nextFen = o.optString("nextFen"),
            nextName = o.optString("nextName"),
            nextEco = o.optString("nextEco"),
            replyCount = o.optInt("replyCount", 0),
            isMainline = o.optBoolean("isMainline", false),
            isCuratedLine = o.optBoolean("isCuratedLine", false),
            isSurprise = o.optBoolean("isSurprise", false),
        )
    }

    fun parseHub(raw: String): OpeningHubDto {
        val o = safeJsonObject(raw) ?: return OpeningHubDto()
        if (!o.optBoolean("ok", false)) return OpeningHubDto()
        val famArr = o.optJSONArray("families")
        val fams = if (famArr == null) emptyList() else List(famArr.length()) { i ->
            val fo = famArr.optJSONObject(i) ?: return@List OpeningFamilyDto()
            val slArr = fo.optJSONArray("sidelines")
            val sidelines = if (slArr == null) emptyList() else List(slArr.length()) { j ->
                val so = slArr.optJSONObject(j) ?: return@List OpeningSidelineDto()
                OpeningSidelineDto(
                    label = so.optString("label"),
                    moves = parseMoveList(so.optJSONArray("moves")),
                )
            }
            OpeningFamilyDto(
                id = fo.optString("id"),
                eco = fo.optString("eco"),
                name = fo.optString("name"),
                category = fo.optString("category"),
                side = fo.optInt("side", 0),
                difficulty = fo.optInt("difficulty", 0),
                tagline = fo.optString("tagline"),
                idea = fo.optString("idea"),
                keyPlans = fo.optJSONArray("keyPlans").toStringList(),
                mainMoves = parseMoveList(fo.optJSONArray("mainMoves")),
                sidelines = sidelines,
                trapCount = fo.optInt("trapCount", 0),
                quizCount = fo.optInt("quizCount", 0),
                conceptCount = fo.optInt("conceptCount", 0),
                attempts = fo.optInt("attempts", 0),
                cleanRuns = fo.optInt("cleanRuns", 0),
                bestAccuracy = fo.optInt("bestAccuracy", 0),
                blundersCaught = fo.optInt("blundersCaught", 0),
                stage = fo.optInt("stage", 0),
                dueAtSec = fo.optLong("dueAt", 0L),
                lastPracticedSec = fo.optLong("lastPracticed", 0L),
                isMastered = fo.optBoolean("isMastered", false),
                isDue = fo.optBoolean("isDue", false),
            )
        }
        return OpeningHubDto(
            bookPositionCount = o.optInt("bookPositionCount", 0),
            totalFamilies = o.optInt("totalFamilies", fams.size),
            masteredCount = o.optInt("masteredCount", 0),
            dueCount = o.optInt("dueCount", 0),
            trapsTotal = o.optInt("trapsTotal", 0),
            trapsSolved = o.optInt("trapsSolved", 0),
            trapStreak = o.optInt("trapStreak", 0),
            bestTrapStreak = o.optInt("bestTrapStreak", 0),
            quizTotal = o.optInt("quizTotal", 0),
            quizAttempts = o.optInt("quizAttempts", 0),
            quizCorrect = o.optInt("quizCorrect", 0),
            conceptTotal = o.optInt("conceptTotal", 0),
            conceptAttempts = o.optInt("conceptAttempts", 0),
            conceptCorrect = o.optInt("conceptCorrect", 0),
            families = fams,
        )
    }

    fun parsePosition(raw: String): OpeningPositionDto {
        val o = safeJsonObject(raw) ?: return OpeningPositionDto()
        val arr = o.optJSONArray("branches")
        val branches = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { parseBranchObj(arr.optJSONObject(it)) }
        return OpeningPositionDto(
            fen = o.optString("fen"),
            name = o.optString("name"),
            eco = o.optString("eco"),
            idea = o.optString("idea"),
            ply = o.optInt("ply", 0),
            isBook = o.optBoolean("isBook", false),
            branches = branches,
        )
    }

    fun parseSparringReply(raw: String): BookBranchDto? {
        val o = safeJsonObject(raw) ?: return null
        if (!o.optBoolean("hasReply", false)) return null
        return parseBranchObj(o.optJSONObject("reply"))
    }

    fun parseMoveEval(raw: String): OpeningMoveEvalDto {
        val o = safeJsonObject(raw) ?: return OpeningMoveEvalDto()
        return OpeningMoveEvalDto(
            legal = o.optBoolean("legal", false),
            severity = o.optString("severity", "sound"),
            title = o.optString("title"),
            explanation = o.optString("explanation"),
            playedSan = o.optString("playedSan"),
            playedUci = o.optString("playedUci"),
            afterFen = o.optString("afterFen"),
            openingName = o.optString("openingName"),
            openingEco = o.optString("openingEco"),
            bestSan = o.optString("bestSan"),
            bestUci = o.optString("bestUci"),
            bestFrom = o.optInt("bestFrom", -1),
            bestTo = o.optInt("bestTo", -1),
            threatFrom = o.optInt("threatFrom", -1),
            threatTo = o.optInt("threatTo", -1),
            threatSan = o.optString("threatSan"),
            refutationUcis = o.optJSONArray("refutationUcis").toStringList(),
            refutationSans = o.optJSONArray("refutationSans").toStringList(),
            materialLoss = o.optInt("materialLoss", 0),
            inTrap = o.optBoolean("inTrap", false),
            trapId = o.optString("trapId"),
        )
    }

    fun parseTraps(raw: String): List<OpeningTrapDto> {
        val o = safeJsonObject(raw) ?: return emptyList()
        val arr = o.optJSONArray("traps") ?: return emptyList()
        return List(arr.length()) { i ->
            val t = arr.optJSONObject(i) ?: return@List OpeningTrapDto()
            OpeningTrapDto(
                id = t.optString("id"),
                familyId = t.optString("familyId"),
                title = t.optString("title"),
                eco = t.optString("eco"),
                side = t.optInt("side", 0),
                difficulty = t.optInt("difficulty", 0),
                setupFen = t.optString("setupFen"),
                lastFrom = t.optInt("lastFrom", -1),
                lastTo = t.optInt("lastTo", -1),
                triggerNote = t.optString("triggerNote"),
                objective = t.optString("objective", "avoid"),
                prompt = t.optString("prompt"),
                goodMoves = parseMoveList(t.optJSONArray("goodMoves")),
                trapMoves = parseMoveList(t.optJSONArray("trapMoves")),
                refutationUcis = t.optJSONArray("refutationUcis").toStringList(),
                refutationSans = t.optJSONArray("refutationSans").toStringList(),
                explanation = t.optString("explanation"),
                takeaway = t.optString("takeaway"),
                attempts = t.optInt("attempts", 0),
                solved = t.optInt("solved", 0),
            )
        }.filter { it.id.isNotBlank() }
    }

    fun parseQuizzes(raw: String): List<OpeningQuizDto> {
        val o = safeJsonObject(raw) ?: return emptyList()
        val arr = o.optJSONArray("quizzes") ?: return emptyList()
        return List(arr.length()) { i ->
            val q = arr.optJSONObject(i) ?: return@List OpeningQuizDto()
            val optArr = q.optJSONArray("options")
            val opts = if (optArr == null) emptyList() else List(optArr.length()) { j ->
                val op = optArr.optJSONObject(j) ?: return@List OpeningQuizOptionDto()
                OpeningQuizOptionDto(
                    san = op.optString("san"),
                    uci = op.optString("uci"),
                    from = op.optInt("from", -1),
                    to = op.optInt("to", -1),
                    quality = op.optString("quality", "inaccuracy"),
                    explain = op.optString("explain"),
                )
            }.filter { it.uci.isNotBlank() }
            OpeningQuizDto(
                id = q.optString("id"),
                familyId = q.optString("familyId"),
                title = q.optString("title"),
                eco = q.optString("eco"),
                side = q.optInt("side", 0),
                difficulty = q.optInt("difficulty", 0),
                setupFen = q.optString("setupFen"),
                lastFrom = q.optInt("lastFrom", -1),
                lastTo = q.optInt("lastTo", -1),
                prompt = q.optString("prompt"),
                options = opts,
            )
        }.filter { it.id.isNotBlank() && it.options.size >= 2 }
    }

    fun parseConcepts(raw: String): List<OpeningConceptDto> {
        val o = safeJsonObject(raw) ?: return emptyList()
        val arr = o.optJSONArray("concepts") ?: return emptyList()
        return List(arr.length()) { i ->
            val c = arr.optJSONObject(i) ?: return@List OpeningConceptDto()
            OpeningConceptDto(
                id = c.optString("id"),
                familyId = c.optString("familyId"),
                title = c.optString("title"),
                eco = c.optString("eco"),
                side = c.optInt("side", 0),
                difficulty = c.optInt("difficulty", 0),
                setupFen = c.optString("setupFen"),
                afterFen = c.optString("afterFen"),
                highlightSan = c.optString("highlightSan"),
                highlightUci = c.optString("highlightUci"),
                highlightFrom = c.optInt("highlightFrom", -1),
                highlightTo = c.optInt("highlightTo", -1),
                prompt = c.optString("prompt"),
                options = c.optJSONArray("options").toStringList(),
                correctIndex = c.optInt("correctIndex", 0),
                explain = c.optString("explain"),
                followupFrom = c.optInt("followupFrom", -1),
                followupTo = c.optInt("followupTo", -1),
                followupSan = c.optString("followupSan"),
            )
        }.filter { it.id.isNotBlank() && it.options.size >= 2 }
    }

    fun parsePunish(raw: String): BridgeOutcome<OpeningPunishDto> {
        val o = safeJsonObject(raw) ?: return BridgeOutcome.Err("Invalid engine response")
        if (o.optBoolean("cancelled", false)) return BridgeOutcome.Cancelled
        if (!o.optBoolean("ok", false)) return BridgeOutcome.Err(o.optString("error", "Analysis failed"))
        return BridgeOutcome.Ok(
            OpeningPunishDto(
                engineReady = o.optBoolean("engineReady", false),
                requestId = o.optInt("requestId", 0),
                evalBeforeText = o.optString("evalBeforeText"),
                evalAfterText = o.optString("evalAfterText"),
                cpSwing = o.optInt("cpSwing", 0),
                bestAltSan = o.optString("bestAltSan"),
                bestAltUci = o.optString("bestAltUci"),
                punishFrom = o.optInt("punishFrom", -1),
                punishTo = o.optInt("punishTo", -1),
                punishUcis = o.optJSONArray("punishUcis").toStringList(),
                punishSans = o.optJSONArray("punishSans").toStringList(),
                afterFen = o.optString("afterFen"),
            ),
        )
    }
}
