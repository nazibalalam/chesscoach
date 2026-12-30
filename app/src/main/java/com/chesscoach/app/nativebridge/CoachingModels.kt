package com.chesscoach.app.nativebridge

import org.json.JSONArray
import org.json.JSONObject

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


internal object CoachingParser {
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

}
