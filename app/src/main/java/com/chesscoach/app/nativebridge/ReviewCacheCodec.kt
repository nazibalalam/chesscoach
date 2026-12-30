package com.chesscoach.app.nativebridge

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lossless JSON codec for persisting typed [ReviewDto] and [GameSummaryDto] records.
 * Keeps all `org.json` usage strictly inside `nativebridge/`.
 */
object ReviewCacheCodec {
    fun encodeReview(r: ReviewDto): String = JSONObject().apply {
        put("ply", r.ply)
        put("label", r.label)
        put("san", r.san)
        put("mover", r.mover)
        put("cls", r.cls)
        put("theme", r.theme)
        put("symbol", r.symbol)
        put("badge", r.badge)
        put("color", r.color)
        put("isBest", r.isBest)
        put("confirmed", r.confirmed)
        put("drop", r.drop)
        put("wpBest", r.wpBest)
        put("wpPlayed", r.wpPlayed)
        put("bestSan", r.bestSan)
        put("bestUci", r.bestUci)
        put("beforeFen", r.beforeFen)
        put("hasBest", r.hasBest)
        put("hasAfterPv", r.hasAfterPv)
        put("hasBestPv", r.hasBestPv)
        put("summary", r.summary)
        put("special", r.special)
        put("what", r.what.toJsonArray())
        put("why", r.why.toJsonArray())
        put("fix", r.fix.toJsonArray())
        put("idea", r.idea.toJsonArray())
        put("threatsBefore", r.threatsBefore.toJsonArray())
        put("threatsAfter", r.threatsAfter.toJsonArray())
        put("lesson", r.lesson)
        put("think", r.think)
        put("evalBefore", r.evalBefore)
        put("evalAfter", r.evalAfter)
        put("evalBeforePlain", r.evalBeforePlain)
        put("evalAfterPlain", r.evalAfterPlain)
        put("openingName", r.openingName)
        put("eco", r.eco)
        put("openingIdea", r.openingIdea)
        put("book", r.book)
        put("leftBook", r.leftBook)
        put("theoryMoves", r.theoryMoves.toJsonArray())
        put("betterWalk", r.betterWalk.toJsonArray())
        put("punishWalk", r.punishWalk.toJsonArray())
        put("prevOppErrorKind", r.prevOppErrorKind)
        put("compare", JSONArray().apply {
            r.compare.forEach { row ->
                put(JSONObject().apply {
                    put("label", row.label)
                    put("played", row.played)
                    put("best", row.best)
                    put("verdict", row.verdict)
                })
            }
        })
        r.concept?.let { c ->
            put("concept", JSONObject().apply {
                put("name", c.name)
                put("idea", c.idea)
                put("spot", c.spot)
                put("habit", c.habit)
            })
        }
        put("bestSteps", r.bestSteps.toPvStepsJson())
        put("afterSteps", r.afterSteps.toPvStepsJson())
        put("terms", JSONArray().apply {
            r.terms.forEach { t ->
                put(JSONObject().apply {
                    put("title", t.title)
                    put("text", t.text)
                })
            }
        })
        put("alts", JSONArray().apply {
            r.alts.forEach { a ->
                put(JSONObject().apply {
                    put("index", a.index)
                    put("san", a.san)
                    put("eval", a.eval)
                    put("idea", a.idea)
                    put("line", a.line)
                    put("rank", a.rank)
                    put("isPlayed", a.isPlayed)
                    put("pvUcis", a.pvUcis.toJsonArray())
                })
            }
        })
    }.toString()

    fun decodeReview(json: String): ReviewDto? =
        CoachingParser.parseReview(safeJsonObject(json))

    fun encodeSummary(summary: GameSummaryDto): String {
        if (!summary.hasAnyReview) {
            return JSONObject().put("ok", true).put("hasAnyReview", false).toString()
        }
        return JSONObject().apply {
            put("ok", true)
            put("hasAnyReview", true)
            put("story", JSONObject().apply {
                put("resultText", summary.resultText)
                put("decisivePly", summary.decisivePly)
                put("decisiveLabel", summary.decisiveLabel)
                put("decisiveWinner", summary.decisiveWinner)
                put("turningPoints", summary.turningPoints.toMomentsJson())
                put("missedChances", JSONArray().apply {
                    summary.missedChances.forEach { mc ->
                        put(JSONObject().apply {
                            put("oppPly", mc.oppPly)
                            put("oppLabel", mc.oppLabel)
                            put("moverName", mc.moverName)
                            put("playedSan", mc.playedSan)
                            put("bestSan", mc.bestSan)
                        })
                    }
                })
            })
            put("sides", JSONArray().apply {
                summary.sides.forEach { sd ->
                    put(JSONObject().apply {
                        put("color", sd.color)
                        put("playerName", sd.playerName)
                        put("accuracy", sd.accuracy)
                        put("avgCpLoss", sd.avgCpLoss)
                        put("counts", JSONArray().apply { sd.counts.forEach { put(it) } })
                        put("openingAcc", sd.openingAcc)
                        put("middlegameAcc", sd.middlegameAcc)
                        put("endgameAcc", sd.endgameAcc)
                        put("critical", sd.critical.toMomentsJson())
                        put("advice", JSONArray().apply {
                            sd.advice.forEach { (text, count) ->
                                put(JSONObject().put("text", text).put("count", count))
                            }
                        })
                        put("drills", sd.drills.toJsonArray())
                    })
                }
            })
            put("recommendations", JSONArray().apply {
                summary.recommendations.forEach { rec ->
                    put(JSONObject().apply {
                        put("title", rec.title)
                        put("detail", rec.detail)
                        put("action", rec.action)
                        put("arg", rec.arg)
                    })
                }
            })
        }.toString()
    }

    fun decodeSummary(json: String): GameSummaryDto? {
        val parsed = CoachingParser.parseSummary(json)
        return if (parsed.hasAnyReview) parsed else null
    }

    private fun List<String>.toJsonArray(): JSONArray = JSONArray().apply {
        forEach { put(it) }
    }

    private fun List<PvStepDto>.toPvStepsJson(): JSONArray = JSONArray().apply {
        forEach { st ->
            put(JSONObject().apply {
                put("plyOffset", st.plyOffset)
                put("moveLabel", st.moveLabel)
                put("uci", st.uci)
                put("san", st.san)
                put("note", st.note)
            })
        }
    }

    private fun List<StoryMomentDto>.toMomentsJson(): JSONArray = JSONArray().apply {
        forEach { m ->
            put(JSONObject().apply {
                put("ply", m.ply)
                put("label", m.label)
                put("cls", m.cls)
                put("color", m.color)
                put("colorName", m.colorName)
                put("summary", m.summary)
                put("wpBest", m.wpBest)
                put("wpPlayed", m.wpPlayed)
            })
        }
    }
}
